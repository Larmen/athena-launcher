package se.anders.athenalauncher.data.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * FR-029: sets a solid colour as the home-screen wallpaper so the system's go-home animation
 * does not flash a different picture behind the launcher. Only ever called from an explicit tap.
 */
class WallpaperController(private val context: Context) {
    /** Returns true if the wallpaper was set. Uses the install-time SET_WALLPAPER permission. */
    suspend fun setSolid(argb: Int): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val metrics = context.resources.displayMetrics
            val bitmap = Bitmap.createBitmap(metrics.widthPixels, metrics.heightPixels, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(argb)
                // Home screen only: the lock screen keeps whatever the user chose.
                context.getSystemService(WallpaperManager::class.java)
                    .setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
            } finally {
                bitmap.recycle()
            }
        }.isSuccess
    }
}
