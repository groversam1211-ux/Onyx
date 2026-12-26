package com.example.locale

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.example.data.NocturnePrefs
import java.util.Locale

enum class OnyxAppLanguage(
    val bcp47Tag: String,
    val nativeName: String,
    val englishName: String,
    val androidResourceDir: String
) {
    SYSTEM("", "System Default", "Follow device language", "values"),
    ENGLISH("en", "English", "English", "values"),
    HINDI("hi", "हिन्दी", "Hindi", "values-hi"),
    SPANISH("es", "Español", "Spanish", "values-es"),
    PORTUGUESE_BR("pt-BR", "Português (Brasil)", "Portuguese (Brazil)", "values-pt-rBR"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian", "values-in"),
    RUSSIAN("ru", "Русский", "Russian", "values-ru"),
    FRENCH("fr", "Français", "French", "values-fr"),
    GERMAN("de", "Deutsch", "German", "values-de"),
    TURKISH("tr", "Türkçe", "Turkish", "values-tr"),
    VIETNAMESE("vi", "Tiếng Việt", "Vietnamese", "values-vi"),
    ITALIAN("it", "Italiano", "Italian", "values-it"),
    POLISH("pl", "Polski", "Polish", "values-pl"),
    CHINESE_SIMPLIFIED("zh-CN", "简体中文", "Chinese (Simplified)", "values-zh-rCN"),
    JAPANESE("ja", "日本語", "Japanese", "values-ja"),
    KOREAN("ko", "한국어", "Korean", "values-ko");

    companion object {
        fun fromTag(rawTag: String?): OnyxAppLanguage {
            val cleaned = rawTag?.trim().orEmpty().replace('_', '-')
            if (cleaned.isEmpty()) return SYSTEM

            val normalized = when {
                cleaned.equals("in", ignoreCase = true) || cleaned.startsWith("in-", ignoreCase = true) ->
                    "id" + cleaned.drop(2)
                cleaned.equals("zh-Hans", ignoreCase = true) || cleaned.startsWith("zh-Hans-", ignoreCase = true) ->
                    "zh-CN"
                else -> cleaned
            }

            entries.firstOrNull {
                it != SYSTEM && it.bcp47Tag.equals(normalized, ignoreCase = true)
            }?.let { return it }

            val baseLang = normalized.substringBefore('-').lowercase(Locale.ROOT)
            return when (baseLang) {
                "pt" -> PORTUGUESE_BR
                "zh" -> CHINESE_SIMPLIFIED
                "id" -> INDONESIAN
                else -> entries.firstOrNull {
                    it != SYSTEM && it.bcp47Tag.substringBefore('-').equals(baseLang, ignoreCase = true)
                } ?: SYSTEM
            }
        }
    }
}

enum class ScriptProfile {
    LATIN,
    EXTENDED_DIACRITIC_LATIN,
    CYRILLIC,
    DEVANAGARI,
    CJK_HANGUL
}

fun resolveActiveScriptProfile(locale: Locale?): ScriptProfile {
    val lang = locale?.language?.lowercase(Locale.ROOT).orEmpty()
    return when (lang) {
        "vi" -> ScriptProfile.EXTENDED_DIACRITIC_LATIN
        "ru", "uk", "bg", "sr", "be", "mk" -> ScriptProfile.CYRILLIC
        "hi", "mr", "ne", "sa" -> ScriptProfile.DEVANAGARI
        "zh", "ja", "ko" -> ScriptProfile.CJK_HANGUL
        else -> ScriptProfile.LATIN
    }
}

object OnyxLocaleManager {
    private fun prefs(context: Context) =
        context.getSharedPreferences(NocturnePrefs.PREFS_NAME, Context.MODE_PRIVATE)

    fun getSelectedLanguageTag(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val appLocales = localeManager.applicationLocales
                val tag = if (appLocales.isEmpty) {
                    ""
                } else {
                    OnyxAppLanguage.fromTag(appLocales[0]?.toLanguageTag()).bcp47Tag
                }
                val saved = prefs(context).getString(NocturnePrefs.KEY_APP_LANGUAGE_TAG, "").orEmpty()
                if (saved != tag) {
                    prefs(context).edit().putString(NocturnePrefs.KEY_APP_LANGUAGE_TAG, tag).apply()
                }
                return tag
            }
        }
        return prefs(context).getString(NocturnePrefs.KEY_APP_LANGUAGE_TAG, "").orEmpty()
    }

    fun getSelectedLanguage(context: Context): OnyxAppLanguage {
        return OnyxAppLanguage.fromTag(getSelectedLanguageTag(context))
    }

    fun applyLanguage(
        context: Context,
        language: OnyxAppLanguage,
        activity: Activity? = null
    ) {
        val currentTag = getSelectedLanguageTag(context)
        prefs(context).edit()
            .putString(NocturnePrefs.KEY_APP_LANGUAGE_TAG, language.bcp47Tag)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null) {
                val nextLocales = if (language == OnyxAppLanguage.SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.bcp47Tag)
                }
                if (localeManager.applicationLocales != nextLocales) {
                    localeManager.applicationLocales = nextLocales
                }
                return
            }
        }

        if (currentTag != language.bcp47Tag) {
            (activity ?: context.findActivity())?.recreate()
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = prefs(base).getString(NocturnePrefs.KEY_APP_LANGUAGE_TAG, "").orEmpty()
        if (tag.isBlank()) return base
        return createLocalizedContext(base, tag)
    }

    fun getLocalizedContext(context: Context): Context {
        val tag = getSelectedLanguageTag(context)
        if (tag.isBlank()) return context
        return createLocalizedContext(context, tag)
    }

    private fun createLocalizedContext(base: Context, bcp47Tag: String): Context {
        val locale = Locale.forLanguageTag(bcp47Tag)
        if (locale.language.isNullOrBlank()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
