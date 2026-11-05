package se.anders.athenalauncher.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import se.anders.athenalauncher.data.settings.IconStyleMode

/** How an app's icon is drawn (FR-026). [id] is part of the cache key, so each style caches separately. */
interface IconStyle {
    val id: String
    fun render(info: LauncherActivityInfo, sizePx: Int): Bitmap
}

object OriginalIconStyle : IconStyle {
    override val id = "original"
    override fun render(info: LauncherActivityInfo, sizePx: Int): Bitmap =
        info.getBadgedIcon(0).toBitmap(sizePx, sizePx)
}

/** The app's own icon with colour removed and contrast reduced. */
object GrayscaleIconStyle : IconStyle {
    override val id = "grayscale"

    private val filter = ColorMatrixColorFilter(
        ColorMatrix().apply {
            setSaturation(0f)
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        CONTRAST, 0f, 0f, 0f, OFFSET,
                        0f, CONTRAST, 0f, 0f, OFFSET,
                        0f, 0f, CONTRAST, 0f, OFFSET,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        },
    )

    override fun render(info: LauncherActivityInfo, sizePx: Int): Bitmap {
        val source = info.getBadgedIcon(0).toBitmap(sizePx, sizePx)
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(source, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = filter })
        return out
    }

    // Scale 0.75 around mid-grey: black becomes 32, white becomes 223.
    private const val CONTRAST = 0.75f
    private const val OFFSET = 128f * (1f - CONTRAST)
}

/**
 * The app's monochrome layer (Android themed icons) in a single [tint] colour with no background.
 * Apps without one fall back to [GrayscaleIconStyle].
 */
class ThemedIconStyle(private val tint: Int, override val id: String) : IconStyle {
    override fun render(info: LauncherActivityInfo, sizePx: Int): Bitmap {
        val mono = (info.getIcon(0) as? AdaptiveIconDrawable)?.monochrome
            ?: return GrayscaleIconStyle.render(info, sizePx)
        val drawable = mono.constantState?.newDrawable()?.mutate() ?: mono.mutate()
        drawable.setTint(tint)
        // An adaptive layer is 108 dp with 72 dp visible: draw it 1.5x larger so the visible part fills the icon.
        val inset = sizePx / 4
        drawable.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.draw(Canvas(out))
        return out
    }
}

/** The style for a setting value; Themed is drawn black on light and white on dark. */
fun iconStyleFor(mode: IconStyleMode, dark: Boolean): IconStyle = when (mode) {
    IconStyleMode.Original -> OriginalIconStyle
    IconStyleMode.Grayscale -> GrayscaleIconStyle
    IconStyleMode.Themed ->
        if (dark) ThemedIconStyle(Color.WHITE, "themed-dark") else ThemedIconStyle(Color.BLACK, "themed-light")
}

/** Memory cache of rendered icons keyed by app, size and style (plan §3.2, FR-025). */
class IconCache(
    context: Context,
    initialStyle: IconStyle = OriginalIconStyle,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    @Volatile
    private var style: IconStyle = initialStyle

    /** Observable by Compose so icons redraw when the style changes. */
    var styleId: String by mutableStateOf(initialStyle.id)
        private set

    fun setStyle(new: IconStyle) {
        if (new.id == style.id) return
        style = new
        styleId = new.id
    }

    private val cache = object : LruCache<String, ImageBitmap>(CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4 / 1024
    }

    private fun cacheKey(app: AppInfo, sizePx: Int, styleId: String) = "${app.key}@$sizePx#$styleId"

    fun peek(app: AppInfo, sizePx: Int): ImageBitmap? = cache.get(cacheKey(app, sizePx, style.id))

    /** Blocking; call off the main thread. */
    fun load(app: AppInfo, sizePx: Int): ImageBitmap? {
        val current = style
        cache.get(cacheKey(app, sizePx, current.id))?.let { return it }
        val info = launcherApps.resolveActivity(Intent().setComponent(app.componentName), app.user) ?: return null
        val bitmap = current.render(info, sizePx).asImageBitmap()
        cache.put(cacheKey(app, sizePx, current.id), bitmap)
        return bitmap
    }

    fun clear() = cache.evictAll()

    private companion object {
        const val CACHE_KB = 16 * 1024
    }
}
