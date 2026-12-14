package dev.caraalink.diagnostics

import android.content.Context
import android.os.PowerManager
import androidx.preference.PreferenceManager

/**
 * Cool mode toggle + adaptive bitrate computation.
 *
 * Cool mode caps the encoder bitrate to 3.5 Mbps and reduces thermal load.
 * computeAdaptiveBitRate() mirrors the APK's CarSession.Companion logic exactly.
 */
object CarOptimizer {

    private const val KEY_COOL_MODE = "carbit_cool_anti_lag_mode"

    fun isCoolMode(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_COOL_MODE, false)

    fun setCoolMode(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(KEY_COOL_MODE, enabled)
            .putString("video_bitrate_kbps", if (enabled) "3500" else "6000")
            .apply()
    }

    /**
     * Returns the effective bitrate cap in bps.
     *
     * Priority (highest wins):
     *  thermal ≥ 3  → 2.5 Mbps
     *  thermal ≥ 2  → 3.5 Mbps
     *  coolMode     → 3.5 Mbps
     *  webSplit     → 4.5 Mbps
     *  else         → baseBitRate (no cap)
     */
    fun computeAdaptiveBitRate(
        baseBitRate: Int,
        coolMode: Boolean,
        webSplitActive: Boolean,
        thermalStatus: Int,
    ): Int = when {
        thermalStatus >= 3 -> minOf(baseBitRate, 2_500_000)
        thermalStatus >= 2 -> minOf(baseBitRate, 3_500_000)
        coolMode           -> minOf(baseBitRate, 3_500_000)
        webSplitActive     -> minOf(baseBitRate, 4_500_000)
        else               -> baseBitRate
    }

    /** Current thermal status from PowerManager (0 = none, higher = hotter). */
    fun thermalStatus(context: Context): Int {
        val pm = context.getSystemService(PowerManager::class.java) ?: return 0
        return if (android.os.Build.VERSION.SDK_INT >= 29) pm.currentThermalStatus else 0
    }

    fun clearCacheAndOptimize(context: Context): OptimizeReport {
        val dirs = listOfNotNull(context.cacheDir, context.codeCacheDir)
        var bytes = 0L
        var files = 0
        for (dir in dirs) {
            val (b, f) = deleteDirContents(dir)
            bytes += b; files += f
        }
        val cutoff = System.currentTimeMillis() - 86_400_000L
        context.filesDir?.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".log") || file.name.endsWith(".txt"))
                && file.lastModified() < cutoff) {
                val len = file.length()
                if (file.delete()) { bytes += len; files++ }
            }
        }
        System.gc()
        return OptimizeReport(bytes, files)
    }

    private fun deleteDirContents(dir: java.io.File): Pair<Long, Int> {
        if (!dir.exists() || !dir.isDirectory) return 0L to 0
        var bytes = 0L; var count = 0
        dir.listFiles()?.forEach { f ->
            if (f.isDirectory) {
                val (b, c) = deleteDirContents(f); bytes += b; count += c; f.delete()
            } else {
                val len = f.length(); if (f.delete()) { bytes += len; count++ }
            }
        }
        return bytes to count
    }
}

data class OptimizeReport(val freedBytes: Long, val deletedFiles: Int)
