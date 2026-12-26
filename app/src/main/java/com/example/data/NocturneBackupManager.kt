package com.example.data

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class TypedPrefValue {
    data class BoolVal(val value: Boolean) : TypedPrefValue()
    data class IntVal(val value: Int) : TypedPrefValue()
    data class LongVal(val value: Long) : TypedPrefValue()
    data class FloatVal(val value: Float) : TypedPrefValue()
    data class StringVal(val value: String) : TypedPrefValue()
    data class StringSetVal(val value: Set<String>) : TypedPrefValue()
}

data class BackupExportResult(
    val json: String,
    val settingsCount: Int,
    val historyCount: Int,
    val exportedAtMs: Long
)

data class ParsedOnyxBackup(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val settingsEntries: Map<String, TypedPrefValue>,
    val historyEntries: Map<String, TypedPrefValue>
) {
    val settingsCount: Int get() = settingsEntries.size
    val historyCount: Int get() = historyEntries.size
}

data class BackupRestoreResult(
    val restoredSettingsCount: Int,
    val restoredHistoryCount: Int
)

/**
 * Secure JSON backup & restore serializer for Onyx settings and watch history.
 *
 * Privacy guarantee: Private Vault PINs, recovery phrases, Vault item metadata,
 * OpenSubtitles credentials/session tokens, and transient crash-restore pointers
 * are strictly excluded on export AND stripped defensively on import.
 */
object NocturneBackupManager {
    const val APP_IDENTIFIER = "Onyx"
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 15 * 1024 * 1024 // 15 MB safety ceiling

    private val EXPLICIT_DENYLISTED_KEYS: Set<String> = setOf(
        "stage3_vault_pin_sha256",
        "stage3_vault_recovery_sha256",
        "stage3_vault_locked_uris",
        "stage3_vault_biometric_enabled",
        "stage3_vault_biometric_prompt_dismissed",
        "vault_items_json",
        "locked_vault_uris",
        "os_api_key",
        "os_username",
        "os_password",
        "os_jwt_token",
        "os_base_url",
        "os_allowed_downloads",
        "os_remaining_downloads",
        "os_reset_time_utc",
        "os_user_level",
        "opensubtitlespassword",
        "opensubtitlesjwttoken",
        "opensubtitlesapikey",
        "opensubtitlesusername"
    )

    private val DENYLISTED_SUBSTRINGS: List<String> = listOf(
        "vault",
        "recovery",
        "password",
        "passwd",
        "passcode",
        "jwt",
        "token",
        "api_key",
        "apikey",
        "secret",
        "opensubtitles",
        "credential"
    )

    // Delimiter-bounded PIN pattern so legitimate keys like "onyx_pinned_ribbon_ids_v3"
    // and "stage2_gest_pinch_zoom_enabled" are NOT false-positived.
    private val PIN_KEY_REGEX = Regex(
        pattern = "(^|[_\\-.])pin(code|hash|sha\\d*|lock|auth)?([_\\-.]|$)",
        option = RegexOption.IGNORE_CASE
    )

    private val EXACT_HISTORY_AND_STATE_KEYS: Set<String> = setOf(
        "total_watched_ms",
        "total_plays_count",
        "last_played_uri",
        "last_public_local_video_uri",
        "last_played_title",
        "last_played_folder",
        "onyx_deleted_video_uris",
        "custom_streams_json",
        "stage3_favorite_video_uris",
        "onyx_favorite_video_uris_ordered_v1",
        "stage3_watch_later_video_uris",
        "onyx_pinned_videos_v1",
        "stage3_favorite_stream_uris",
        "stage3_custom_playlists_json",
        "onyx_ext_pos_lru_order_v1",
        NocturnePrefs.KEY_FOLDER_LAST_PLAYED_MAP,
        NocturnePrefs.KEY_PLAYLIST_LAST_PLAYED_MAP
    )

    private val HISTORY_AND_STATE_PREFIXES: List<String> = listOf(
        "video_progress_",
        "ext_pos_",
        "onyx_ext_pos_",
        "video_bookmarks_",
        "bookmarks_",
        "ab_a_",
        "ab_b_",
        "ab_loop_",
        "speed_video_",
        "audio_track_",
        "sub_enabled_",
        "sub_mode_",
        "sub_track_",
        "sub_external_uri_",
        "onyx_custom_title_"
    )

    fun defaultBackupFileName(nowMs: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        return "onyx_backup_$dateStamp.json"
    }

    internal fun isDenylistedBackupKey(rawKey: String): Boolean {
        val key = rawKey.trim()
        if (key.isEmpty() || key.length > 512) return true
        val lower = key.lowercase(Locale.US)

        if (lower in EXPLICIT_DENYLISTED_KEYS) return true
        if (lower.startsWith("stage3_vault_") ||
            lower.startsWith("vault_") ||
            lower.startsWith("active_player_") ||
            lower.startsWith("os_")
        ) {
            return true
        }
        if (DENYLISTED_SUBSTRINGS.any { lower.contains(it) }) return true
        if (PIN_KEY_REGEX.containsMatchIn(lower) || lower.contains("vaultpin") || lower.contains("pincode")) {
            return true
        }
        return false
    }

    internal fun isHistoryOrPerVideoStateKey(key: String): Boolean {
        if (key in EXACT_HISTORY_AND_STATE_KEYS) return true
        return HISTORY_AND_STATE_PREFIXES.any { key.startsWith(it) }
    }

    internal fun isVaultVideoProgressEntry(
        key: String,
        rawValue: Any?,
        lockedVaultUris: Set<String>
    ): Boolean {
        if (!key.startsWith("video_progress_")) return false
        val rawJson = rawValue as? String ?: return false
        return isVaultVideoProgressJson(rawJson, lockedVaultUris)
    }

    internal fun isVaultVideoProgressJson(
        rawJson: String,
        lockedVaultUris: Set<String>
    ): Boolean {
        if (rawJson.contains(".onyx_vault", ignoreCase = true)) return true
        return try {
            val obj = JSONObject(rawJson)
            val uriStr = obj.optString("uriString", "").trim()
            if (uriStr.isEmpty()) return false
            uriStr.contains(".onyx_vault", ignoreCase = true) ||
                OnyxVaultHeaderLock.isVaultPath(uriStr) ||
                lockedVaultUris.contains(uriStr)
        } catch (_: Exception) {
            false
        }
    }

    fun exportBackup(prefs: NocturnePrefs): BackupExportResult {
        val sp = prefs.getSharedPreferencesForBackup()
        val allEntries = sp.all
        val lockedVaultUris = prefs.lockedVaultUris
        val settingsObj = JSONObject()
        val historyObj = JSONObject()
        var settingsCount = 0
        var historyCount = 0

        val sortedKeys = allEntries.keys.sorted()
        for (key in sortedKeys) {
            if (isDenylistedBackupKey(key)) continue
            val value = allEntries[key] ?: continue
            if (isVaultVideoProgressEntry(key, value, lockedVaultUris)) continue
            val encoded = encodePrefValue(value) ?: continue

            if (isHistoryOrPerVideoStateKey(key)) {
                historyObj.put(key, encoded)
                historyCount++
            } else {
                settingsObj.put(key, encoded)
                settingsCount++
            }
        }

        val exportedAt = System.currentTimeMillis()
        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAt", exportedAt)
            put("settings", settingsObj)
            put("historyAndState", historyObj)
        }

        return BackupExportResult(
            json = root.toString(2),
            settingsCount = settingsCount,
            historyCount = historyCount,
            exportedAtMs = exportedAt
        )
    }

    fun parseAndValidateBackup(rawJson: String): Result<ParsedOnyxBackup> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("The selected backup file is empty."))
        }
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("Backup file exceeds maximum supported size."))
        }

        return try {
            val root = JSONObject(rawJson)
            val appName = root.optString("app", "")
            if (appName != APP_IDENTIFIER) {
                return Result.failure(
                    IllegalArgumentException("Not a valid Onyx backup file (missing or unrecognized app header).")
                )
            }
            if (!root.has("schemaVersion") || root.isNull("schemaVersion")) {
                return Result.failure(
                    IllegalArgumentException("Backup file is missing a schemaVersion header.")
                )
            }
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
                return Result.failure(
                    IllegalArgumentException(
                        "Unsupported backup schema version ($schemaVersion). Please update Onyx."
                    )
                )
            }

            val settingsJson = root.optJSONObject("settings")
            val historyJson = root.optJSONObject("historyAndState")
            if (settingsJson == null && historyJson == null) {
                return Result.failure(
                    IllegalArgumentException("Backup file does not contain any settings or watch history sections.")
                )
            }

            val exportedAtMs = root.optLong("exportedAt", 0L).coerceAtLeast(0L)
            val settingsMap = LinkedHashMap<String, TypedPrefValue>()
            val historyMap = LinkedHashMap<String, TypedPrefValue>()

            if (settingsJson != null) {
                parseTypedSection(settingsJson, settingsMap)
            }
            if (historyJson != null) {
                parseTypedSection(historyJson, historyMap)
            }

            Result.success(
                ParsedOnyxBackup(
                    schemaVersion = schemaVersion,
                    exportedAtMs = exportedAtMs,
                    settingsEntries = settingsMap,
                    historyEntries = historyMap
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException("Corrupted or invalid JSON backup file.")
            )
        }
    }

    fun applyBackup(
        prefs: NocturnePrefs,
        backup: ParsedOnyxBackup,
        includeHistory: Boolean
    ): BackupRestoreResult {
        val sp = prefs.getSharedPreferencesForBackup()
        val editor = sp.edit()
        var restoredSettings = 0
        var restoredHistory = 0

        if ("stage2_disp_picture_preset" !in backup.settingsEntries) {
            editor.remove("stage2_disp_picture_preset")
        }
        if ("stage2_disp_shadow_lift" !in backup.settingsEntries) {
            editor.remove("stage2_disp_shadow_lift")
        }
        if ("onyx_pinned_folders_v1" !in backup.settingsEntries) {
            editor.remove("onyx_pinned_folders_v1")
        }
        if ("onyx_rem_state_speed_per_folder" !in backup.settingsEntries) {
            editor.remove("onyx_rem_state_speed_per_folder")
        }
        if ("onyx_folder_playback_speeds_v1" !in backup.settingsEntries) {
            editor.remove("onyx_folder_playback_speeds_v1")
        }
        if (NocturnePrefs.KEY_PERF_ENABLE_BACKDROP_BLUR !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_PERF_ENABLE_BACKDROP_BLUR)
        }
        if (NocturnePrefs.KEY_PERF_ENABLE_NAV_BAR_ANIMATIONS !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_PERF_ENABLE_NAV_BAR_ANIMATIONS)
        }
        if (NocturnePrefs.KEY_PERF_ENABLE_FOLDER_EFFECTS !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_PERF_ENABLE_FOLDER_EFFECTS)
        }
        if ("edge_aligned_landscape_hud" !in backup.settingsEntries) {
            editor.remove("edge_aligned_landscape_hud")
        }
        if (NocturnePrefs.KEY_REM_MANUAL_ZOOM_ALL_VIDEOS !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_REM_MANUAL_ZOOM_ALL_VIDEOS)
        }
        if (NocturnePrefs.KEY_REM_MANUAL_ZOOM_PER_VIDEO !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_REM_MANUAL_ZOOM_PER_VIDEO)
        }
        if (NocturnePrefs.KEY_MANUAL_ZOOM_GLOBAL_SCALE !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_MANUAL_ZOOM_GLOBAL_SCALE)
        }
        if (NocturnePrefs.KEY_MANUAL_ZOOM_VIDEO_SCALES !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_MANUAL_ZOOM_VIDEO_SCALES)
        }
        if (NocturnePrefs.KEY_SMART_CONTEXT_RESUME !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_SMART_CONTEXT_RESUME)
        }
        if (NocturnePrefs.KEY_HIDDEN_PLAYER_TOOL_IDS !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_HIDDEN_PLAYER_TOOL_IDS)
        }
        if (NocturnePrefs.KEY_APP_LANGUAGE_TAG !in backup.settingsEntries) {
            editor.remove(NocturnePrefs.KEY_APP_LANGUAGE_TAG)
        }
        backup.settingsEntries.forEach { (key, typedVal) ->
            if (!isDenylistedBackupKey(key)) {
                writeTypedValue(editor, key, typedVal)
                restoredSettings++
            }
        }

        if (includeHistory) {
            val lockedVaultUris = prefs.lockedVaultUris
            if ("stage3_favorite_video_uris" in backup.historyEntries &&
                "onyx_favorite_video_uris_ordered_v1" !in backup.historyEntries
            ) {
                editor.remove("onyx_favorite_video_uris_ordered_v1")
            }
            if ("onyx_pinned_videos_v1" !in backup.historyEntries) {
                editor.remove("onyx_pinned_videos_v1")
            }
            backup.historyEntries.forEach { (key, typedVal) ->
                if (isDenylistedBackupKey(key)) return@forEach
                if (key.startsWith("video_progress_") &&
                    typedVal is TypedPrefValue.StringVal &&
                    isVaultVideoProgressJson(typedVal.value, lockedVaultUris)
                ) {
                    return@forEach
                }
                writeTypedValue(editor, key, typedVal)
                restoredHistory++
            }
        }

        editor.commit()
        prefs.onBackupRestored()

        return BackupRestoreResult(
            restoredSettingsCount = restoredSettings,
            restoredHistoryCount = restoredHistory
        )
    }

    private fun encodePrefValue(value: Any): JSONObject? {
        return when (value) {
            is Boolean -> JSONObject().apply {
                put("type", "boolean")
                put("value", value)
            }
            is Int -> JSONObject().apply {
                put("type", "int")
                put("value", value)
            }
            is Long -> JSONObject().apply {
                put("type", "long")
                put("value", value)
            }
            is Float -> {
                if (!value.isFinite()) return null
                JSONObject().apply {
                    put("type", "float")
                    put("value", value.toDouble())
                }
            }
            is String -> JSONObject().apply {
                put("type", "string")
                put("value", value)
            }
            is Set<*> -> {
                val arr = JSONArray()
                value.forEach { item ->
                    if (item is String) arr.put(item)
                }
                JSONObject().apply {
                    put("type", "string_set")
                    put("value", arr)
                }
            }
            else -> null
        }
    }

    private fun parseTypedSection(
        section: JSONObject,
        target: MutableMap<String, TypedPrefValue>
    ) {
        val keys = section.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            // Defense-in-depth: strip any denylisted privacy key even if hand-crafted in JSON
            if (isDenylistedBackupKey(key)) continue
            val entryObj = section.optJSONObject(key) ?: continue
            val decoded = decodePrefValue(entryObj) ?: continue
            target[key] = decoded
        }
    }

    private fun decodePrefValue(obj: JSONObject): TypedPrefValue? {
        if (!obj.has("value") || obj.isNull("value")) return null
        return when (obj.optString("type", "").lowercase(Locale.US)) {
            "boolean" -> {
                val raw = obj.opt("value")
                if (raw is Boolean) TypedPrefValue.BoolVal(raw) else null
            }
            "int" -> {
                val raw = obj.opt("value")
                if (raw is Number) TypedPrefValue.IntVal(raw.toInt()) else null
            }
            "long" -> {
                val raw = obj.opt("value")
                if (raw is Number) TypedPrefValue.LongVal(raw.toLong()) else null
            }
            "float" -> {
                val raw = obj.opt("value")
                if (raw is Number) {
                    val f = raw.toFloat()
                    if (f.isFinite()) TypedPrefValue.FloatVal(f) else null
                } else null
            }
            "string" -> {
                val raw = obj.opt("value")
                if (raw is String) TypedPrefValue.StringVal(raw) else null
            }
            "string_set" -> {
                val arr = obj.optJSONArray("value") ?: return null
                val set = LinkedHashSet<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    if (item is String) set.add(item)
                }
                TypedPrefValue.StringSetVal(set)
            }
            else -> null
        }
    }

    private fun writeTypedValue(
        editor: SharedPreferences.Editor,
        key: String,
        value: TypedPrefValue
    ) {
        when (value) {
            is TypedPrefValue.BoolVal -> editor.putBoolean(key, value.value)
            is TypedPrefValue.IntVal -> editor.putInt(key, value.value)
            is TypedPrefValue.LongVal -> editor.putLong(key, value.value)
            is TypedPrefValue.FloatVal -> editor.putFloat(key, value.value)
            is TypedPrefValue.StringVal -> editor.putString(key, value.value)
            is TypedPrefValue.StringSetVal -> editor.putStringSet(key, HashSet(value.value))
        }
    }
}
