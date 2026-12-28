package app.bloodify.android.core.data

import android.content.Context
import java.io.File

/**
 * Tracks and clears cover/audio cache with Bloodify's 500 MB ceiling.
 */
class CacheManager(private val context: Context) {
    val maxCacheMb = 500

    fun currentCacheBytes(): Long {
        return folderSize(context.cacheDir)
    }

    fun formatCacheUsage(): String {
        val mb = currentCacheBytes() / (1024.0 * 1024.0)
        return "%.1f MB / %d MB".format(mb, maxCacheMb)
    }

    fun clearCache(): Boolean {
        return runCatching {
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            true
        }.getOrDefault(false)
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { f ->
            total += if (f.isDirectory) folderSize(f) else f.length()
        }
        return total
    }
}
