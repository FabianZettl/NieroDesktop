package dev.neiro.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import java.awt.image.BufferedImage
import java.net.URL
import javax.imageio.ImageIO
import kotlin.math.sqrt

/** Extracts a NeiroPalette from a cover art URL using AWT. */
suspend fun extractPalette(imageUrl: String?): NeiroPalette {
    if (imageUrl.isNullOrBlank()) return NeiroPalette()
    return try {
        val img = kotlinx.coroutines.Dispatchers.IO.run {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val conn = URL(imageUrl).openConnection()
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                ImageIO.read(conn.getInputStream())
            }
        }
        img?.let { buildPalette(it) } ?: NeiroPalette()
    } catch (e: Exception) {
        NeiroPalette()
    }
}

private fun buildPalette(img: BufferedImage): NeiroPalette {
    // Downsample to 64x64 for speed
    val w = 64; val h = 64
    val scaled = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
    val g = scaled.createGraphics()
    g.drawImage(img, 0, 0, w, h, null)
    g.dispose()

    val pixels = (0 until h).flatMap { y -> (0 until w).map { x -> scaled.getRGB(x, y) } }
    val hsv = pixels.map { rgb -> rgbToHsv(rgb) }

    // Dominant: most common darkened color (for background)
    val dominant = hsv.maxByOrNull { (_, s, _) -> s.toDouble() * 0.3 }
        ?.let { (h, _, v) -> hsvToColor(h, 0.45f, (v * 0.25f).coerceIn(0.05f, 0.22f)) }
        ?: NieroBackground

    // Vibrant: highest saturation * value score
    val vibrant = hsv.maxByOrNull { (_, s, v) -> s * v }
        ?.let { (h, s, v) ->
            if (s < 0.15f) {
                // Desaturated image — neutral gray from dominant hue
                hsvToColor(h, (s * 0.25f).coerceAtMost(0.15f), if (v > 0.5f) 0.70f else 0.42f)
            } else {
                hsvToColor(h, (s * 0.9f).coerceIn(0.5f, 1f), 0.8f)
            }
        }
        ?: NieroAccent

    // Surface: slightly lighter than background
    val surface = hsv.maxByOrNull { (_, s, _) -> s.toDouble() * 0.3 }
        ?.let { (h, _, v) -> hsvToColor(h, 0.3f, (v * 0.4f).coerceIn(0.1f, 0.28f)) }
        ?: NieroSurface

    return NeiroPalette(
        background   = dominant,
        accent       = vibrant,
        textPrimary  = NieroTextPrimary,
        textSecondary = NieroTextSecondary,
        surface      = surface
    )
}

private fun rgbToHsv(rgb: Int): Triple<Float, Float, Float> {
    val r = ((rgb shr 16) and 0xFF) / 255f
    val g = ((rgb shr 8) and 0xFF) / 255f
    val b = (rgb and 0xFF) / 255f
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val delta = max - min
    val v = max
    val s = if (max == 0f) 0f else delta / max
    val h = when {
        delta == 0f -> 0f
        max == r    -> 60f * (((g - b) / delta) % 6f)
        max == g    -> 60f * (((b - r) / delta) + 2f)
        else        -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return Triple(h, s, v)
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val c = v * s; val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f)); val m = v - c
    val (r1, g1, b1) = when ((h / 60).toInt() % 6) {
        0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m, 1f)
}
