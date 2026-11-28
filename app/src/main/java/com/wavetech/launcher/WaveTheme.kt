package com.wavetech.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import java.io.File
import kotlin.math.max

/** Density helper: dp -> px. */
fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

/** All colours used by the UI for one theme + wallpaper preset combination. */
class Palette(
    val light: Boolean,
    val text: Int,
    val textSecondary: Int,
    val glassTop: Int,
    val glassBottom: Int,
    val glassStroke: Int,
    val accent: Int,
    val accent2: Int,
    val bg: IntArray,
    val imageScrim: Int,
    val drawerScrim: Int
)

object WaveTheme {

    const val PRESET_COUNT = 4
    val presetNames = arrayOf("Deep Wave", "Aurora", "Nebula", "Abyss")

    private fun c(hex: String): Int = Color.parseColor(hex)

    private val darkBg = arrayOf(
        intArrayOf(c("#050B1F"), c("#0A1F4D"), c("#0B3A6B")),
        intArrayOf(c("#04101C"), c("#0B3B4A"), c("#0E6B6B")),
        intArrayOf(c("#0B0720"), c("#2A1160"), c("#1B3A8C")),
        intArrayOf(c("#02040A"), c("#061633"), c("#0A2A5E"))
    )

    private val lightBg = arrayOf(
        intArrayOf(c("#F2F8FF"), c("#D6EAFF"), c("#B5D8FF")),
        intArrayOf(c("#EFFBFB"), c("#C9F0EE"), c("#9EE3E6")),
        intArrayOf(c("#F5F1FF"), c("#DCD3FF"), c("#B9C8FF")),
        intArrayOf(c("#F4F7FB"), c("#D9E3F2"), c("#BCCCE6"))
    )

    fun palette(light: Boolean, preset: Int): Palette {
        val i = preset.coerceIn(0, PRESET_COUNT - 1)
        return if (light) {
            Palette(
                light = true,
                text = c("#0B1B3A"),
                textSecondary = c("#3D5273"),
                glassTop = c("#B8FFFFFF"),
                glassBottom = c("#7AFFFFFF"),
                glassStroke = c("#552563EB"),
                accent = c("#0891B2"),
                accent2 = c("#2563EB"),
                bg = lightBg[i],
                imageScrim = c("#4DFFFFFF"),
                drawerScrim = c("#D9F2F8FF")
            )
        } else {
            Palette(
                light = false,
                text = c("#FFFFFF"),
                textSecondary = c("#B3C4E6"),
                glassTop = c("#2EFFFFFF"),
                glassBottom = c("#12FFFFFF"),
                glassStroke = c("#3380D8FF"),
                accent = c("#22D3EE"),
                accent2 = c("#3B82F6"),
                bg = darkBg[i],
                imageScrim = c("#66040A1E"),
                drawerScrim = c("#D9050B1F")
            )
        }
    }

    /** Frosted-glass style panel. */
    fun glass(ctx: Context, p: Palette, radiusDp: Int, oval: Boolean = false): GradientDrawable {
        val d = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(p.glassTop, p.glassBottom))
        d.shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        if (!oval) d.cornerRadius = ctx.dp(radiusDp).toFloat()
        d.setStroke(ctx.dp(1), p.glassStroke)
        return d
    }

    /** Cyan -> blue gradient pill/circle used for primary actions. */
    fun accentFill(ctx: Context, p: Palette, radiusDp: Int, oval: Boolean = false): GradientDrawable {
        val d = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(p.accent, p.accent2))
        d.shape = if (oval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        if (!oval) d.cornerRadius = ctx.dp(radiusDp).toFloat()
        return d
    }

    fun wallpaperFile(ctx: Context): File = File(ctx.filesDir, "wallpaper.jpg")

    /** Decodes an image from disk, down-sampled so its longest side is not far above [maxDim]. */
    fun decodeSampled(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, opts)
    }
}
