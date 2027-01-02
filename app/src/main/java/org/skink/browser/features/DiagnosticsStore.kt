package org.skink.browser.features

import android.content.Context
import android.os.Build
import org.skink.browser.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticComponent(
    val name: String,
    val version: String,
    val license: String = ""
)

object DiagnosticsStore {
    private const val DIR_NAME = "diagnostics"
    private const val MAX_FILES = 20
    private val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    /** Exact versions of external libraries bundled in this build (mirrors gradle/libs.versions.toml & app/build.gradle.kts). */
    val components: List<DiagnosticComponent> = listOf(
        DiagnosticComponent("GeckoView", "162.0.20261218144139", "MPL-2.0"),
        DiagnosticComponent("libtorrent4j", "2.1.0-39", "MIT"),
        DiagnosticComponent("FFmpeg (ffmpeg-ssl)", "8.1.3-r1", "LGPL-2.1"),
        DiagnosticComponent("OkHttp", "5.5.1", "Apache-2.0"),
        DiagnosticComponent("Jetpack Compose BOM", "2026.12.00", "Apache-2.0"),
        DiagnosticComponent("Kotlin", "2.5.0", "Apache-2.0"),
        DiagnosticComponent("kotlinx.coroutines", "1.11.0", "Apache-2.0"),
        DiagnosticComponent("kotlinx.serialization", "1.13.0", "Apache-2.0"),
        DiagnosticComponent("AndroidX Core KTX", "1.20.0", "Apache-2.0"),
        DiagnosticComponent("AndroidX Activity Compose", "1.13.1", "Apache-2.0"),
        DiagnosticComponent("AndroidX Lifecycle", "2.11.1", "Apache-2.0"),
        DiagnosticComponent("AndroidX WorkManager", "2.12.0", "Apache-2.0"),
        DiagnosticComponent("AndroidX Biometric", "1.4.0", "Apache-2.0"),
        DiagnosticComponent("AndroidX ProfileInstaller", "1.4.1", "Apache-2.0"),
        DiagnosticComponent("HotSwan (debug)", "2.4.3", "Apache-2.0")
    )

    fun diagnosticsDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    /**
     * Installs a local-only uncaught exception handler that writes crash reports to
     * `filesDir/diagnostics/` and then delegates to the previous handler.
     */
    fun installCrashHandler(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val content = buildCrashReport(thread.name, throwable)
                saveReport(diagnosticsDir(appContext), prefix = "crash", content = content)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    internal fun buildCrashReport(threadName: String, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            appendLine(buildHeader("Crash Report"))
            appendLine("Thread: $threadName")
            appendLine()
            append(sw.toString())
        }
    }

    private fun buildHeader(kind: String): String = buildString {
        appendLine("=== Skink Browser $kind ===")
        appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Package: ${BuildConfig.APPLICATION_ID}")
        appendLine("Timestamp: ${Date()}")
        appendLine("Android: ${Build.VERSION.RELEASE ?: "?"} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER ?: "?"} ${Build.MODEL ?: "?"}")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty()}")
    }

    /**
     * Saves a local report file in [dir] and trims older files beyond [MAX_FILES].
     */
    internal fun saveReport(dir: File, prefix: String, content: String): File {
        dir.mkdirs()
        val stamp = synchronized(fileStamp) { fileStamp.format(Date()) }
        var target = File(dir, "${prefix}_${stamp}.log")
        var suffix = 1
        while (target.exists()) {
            target = File(dir, "${prefix}_${stamp}_${suffix++}.log")
        }
        target.writeText(content)
        pruneOldFiles(dir)
        return target
    }

    internal fun pruneOldFiles(dir: File, maxFiles: Int = MAX_FILES) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(maxFiles).forEach { runCatching { it.delete() } }
    }

    /**
     * Captures the current app's recent logcat buffer to a local file in `filesDir/diagnostics/`.
     */
    fun captureLogSnapshot(context: Context): Result<File> = runCatching {
        val pid = android.os.Process.myPid()
        val proc = ProcessBuilder("logcat", "-d", "-v", "threadtime", "--pid=$pid", "-t", "600")
            .redirectErrorStream(true)
            .start()
        val logOutput = proc.inputStream.bufferedReader().use { it.readText() }
        proc.waitFor()
        val content = buildString {
            appendLine(buildHeader("Log Snapshot"))
            appendLine()
            append(logOutput.ifBlank { "(No log entries captured for PID $pid.)\n" })
        }
        saveReport(diagnosticsDir(context), prefix = "log", content = content)
    }

    fun listReports(context: Context): List<File> =
        listReportsIn(diagnosticsDir(context))

    internal fun listReportsIn(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun deleteReport(file: File): Boolean = runCatching { file.delete() }.getOrDefault(false)

    fun clearAll(context: Context) {
        listReports(context).forEach { runCatching { it.delete() } }
    }
}
