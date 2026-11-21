package com.example.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.NocturnePrefs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class CrashLogSnapshot(
    val content: String,
    val lastModifiedFormatted: String
)

object OnyxCrashLogger {
    private const val CRASH_LOG_FILE_NAME = "last_crash_log.txt"
    private val isInstalled = AtomicBoolean(false)

    fun install(context: Context) {
        if (!isInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = buildCrashReport(appContext, thread.name, throwable)
                writeCrashReportSync(appContext, report)
            } catch (_: Throwable) {
                // Never block or throw inside uncaught exception handler
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun getCrashLogFile(context: Context): File {
        return File(context.applicationContext.filesDir, CRASH_LOG_FILE_NAME)
    }

    fun readCrashLog(context: Context): CrashLogSnapshot? {
        val file = getCrashLogFile(context)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return try {
            val content = file.readText(Charsets.UTF_8).trim()
            if (content.isEmpty()) return null
            val formattedDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(Date(file.lastModified()))
            CrashLogSnapshot(
                content = content,
                lastModifiedFormatted = formattedDate
            )
        } catch (_: Exception) {
            null
        }
    }

    fun clearCrashLog(context: Context): Boolean {
        return try {
            val file = getCrashLogFile(context)
            if (file.exists()) file.delete() else true
        } catch (_: Exception) {
            false
        }
    }

    internal fun writeCrashReportSync(context: Context, report: String) {
        val file = getCrashLogFile(context)
        file.parentFile?.mkdirs()
        file.writeText(report, Charsets.UTF_8)
    }

    internal fun buildCrashReport(
        context: Context,
        threadName: String,
        throwable: Throwable
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val themeSummary = try {
            val settings = NocturnePrefs(context).globalSettings
            "${settings.appUiTheme.label} (${settings.baseThemeMode.label})"
        } catch (_: Throwable) {
            "Unavailable"
        }
        val stackTrace = Log.getStackTraceString(throwable).ifBlank {
            throwable.stackTraceToString()
        }
        return formatCrashReport(
            timestamp = timestamp,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            activeThemeAndMode = themeSummary,
            threadName = threadName,
            stackTrace = stackTrace
        )
    }

    internal fun formatCrashReport(
        timestamp: String,
        versionName: String,
        versionCode: Int,
        manufacturer: String,
        model: String,
        androidRelease: String,
        sdkInt: Int,
        activeThemeAndMode: String,
        threadName: String,
        stackTrace: String
    ): String {
        val deviceLine = listOf(manufacturer.trim(), model.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { "Unknown Device" }
        return buildString {
            appendLine("=== ONYX CRASH REPORT ===")
            appendLine("Timestamp: $timestamp")
            appendLine("App Version: $versionName (code $versionCode)")
            appendLine("Device: $deviceLine")
            appendLine("Android: $androidRelease (API $sdkInt)")
            appendLine("Active Theme: $activeThemeAndMode")
            appendLine("Thread: $threadName")
            appendLine()
            appendLine("--- Stack Trace ---")
            append(stackTrace.trimEnd())
            appendLine()
        }
    }
}
