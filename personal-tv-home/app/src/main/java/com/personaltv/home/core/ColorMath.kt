package com.personaltv.home.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Small colour helpers over packed ARGB ints, kept free of Android types so they can be tested. */
object ColorMath {

    fun alpha(c: Int) = c ushr 24
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** Relative luminance (0..1) of an sRGB colour, per WCAG. */
    fun luminance(c: Int): Float {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return (0.2126 * channel(red(c)) + 0.7152 * channel(green(c)) + 0.0722 * channel(blue(c))).toFloat()
    }

    /** Mean luminance of a horizontal band of the image, from [top] to [bottom] as fractions of its height. */
    fun bandLuminance(pixels: IntArray, width: Int, height: Int, top: Float, bottom: Float): Float {
        val y0 = (height * top).toInt().coerceIn(0, height - 1)
        val y1 = (height * bottom).toInt().coerceIn(y0 + 1, height)
        var sum = 0.0
        var n = 0
        val step = max(1, width / 64)
        for (y in y0 until y1) {
            var x = 0
            while (x < width) {
                sum += luminance(pixels[y * width + x])
                n++
                x += step
            }
        }
        return if (n == 0) 0f else (sum / n).toFloat()
    }

    /**
     * Average colour of the outermost ring of pixels, weighted by alpha. This is the colour a
     * banner "bleeds" into, used to fill any space around artwork without inventing a colour.
     * Returns null when the edge is mostly transparent.
     */
    fun edgeColor(pixels: IntArray, width: Int, height: Int, ring: Int = 2): Int? {
        var a = 0L
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0
        fun take(p: Int) {
            val al = alpha(p)
            a += al
            r += red(p).toLong() * al
            g += green(p).toLong() * al
            b += blue(p).toLong() * al
            count++
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                val onEdge = x < ring || y < ring || x >= width - ring || y >= height - ring
                if (onEdge) take(pixels[y * width + x])
            }
        }
        if (count == 0 || a < count * 128L) return null
        return argb(255, (r / a).toInt(), (g / a).toInt(), (b / a).toInt())
    }

    /** Alpha-weighted mean colour of every reasonably opaque pixel, or null if there are none. */
    fun averageColor(pixels: IntArray): Int? {
        var a = 0L
        var r = 0L
        var g = 0L
        var b = 0L
        for (p in pixels) {
            val al = alpha(p)
            if (al < 32) continue
            a += al
            r += red(p).toLong() * al
            g += green(p).toLong() * al
            b += blue(p).toLong() * al
        }
        if (a == 0L) return null
        return argb(255, (r / a).toInt(), (g / a).toInt(), (b / a).toInt())
    }

    /** Scales saturation around each pixel's own grey value; 1 leaves the image untouched. */
    fun saturate(pixels: IntArray, amount: Float): IntArray {
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = red(p)
            val g = green(p)
            val b = blue(p)
            val grey = 0.299f * r + 0.587f * g + 0.114f * b
            out[i] = argb(
                alpha(p),
                (grey + (r - grey) * amount).roundToInt(),
                (grey + (g - grey) * amount).roundToInt(),
                (grey + (b - grey) * amount).roundToInt(),
            )
        }
        return out
    }

    /** Multiplies RGB by [factor] (below 1 darkens). */
    fun scale(pixels: IntArray, factor: Float): IntArray =
        IntArray(pixels.size) {
            val p = pixels[it]
            argb(alpha(p), (red(p) * factor).roundToInt(), (green(p) * factor).roundToInt(), (blue(p) * factor).roundToInt())
        }

    /**
     * Turns an icon's dominant colour into a tile background: keeps the hue, keeps light brand
     * colours light, and pulls very bright or very dull colours into a range that holds a logo well.
     */
    fun tileBackgroundFor(dominant: Int): Int {
        val hsl = toHsl(dominant)
        val s = hsl[1]
        val l = hsl[2]
        val newL = when {
            l > 0.86f -> 0.93f
            l < 0.12f -> 0.14f
            else -> min(l, 0.62f)
        }
        val newS = if (s < 0.08f) s else max(s * 0.92f, 0.3f)
        return fromHsl(hsl[0], newS, newL)
    }

    fun toHsl(c: Int): FloatArray {
        val r = red(c) / 255f
        val g = green(c) / 255f
        val b = blue(c) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        if (mx == mn) return floatArrayOf(0f, 0f, l)
        val d = mx - mn
        val s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
        val h = when (mx) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f))
            g -> ((b - r) / d + 2f)
            else -> ((r - g) / d + 4f)
        } * 60f
        return floatArrayOf(h, s, l)
    }

    fun fromHsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val hp = (h / 60f) % 6f
        val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
        val (r1, g1, b1) = when {
            hp < 1f -> Triple(c, x, 0f)
            hp < 2f -> Triple(x, c, 0f)
            hp < 3f -> Triple(0f, c, x)
            hp < 4f -> Triple(0f, x, c)
            hp < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = l - c / 2f
        return argb(255, ((r1 + m) * 255).roundToInt(), ((g1 + m) * 255).roundToInt(), ((b1 + m) * 255).roundToInt())
    }
}
