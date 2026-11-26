package com.personaltv.home.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * CPU blur for small images (wallpaper and album-art backdrops are blurred once, at a fraction
 * of screen size, then scaled up with bilinear filtering). Three box-blur passes approximate a
 * gaussian closely and run in linear time regardless of radius.
 *
 * Pixels are packed ARGB_8888 ints, as returned by `Bitmap.getPixels`.
 */
object Blur {

    fun gaussian(pixels: IntArray, width: Int, height: Int, sigma: Float): IntArray {
        require(pixels.size == width * height) { "pixels must be width * height" }
        if (sigma < 0.5f || width == 0 || height == 0) return pixels.copyOf()
        var source = pixels.copyOf()
        var scratch = IntArray(pixels.size)
        for (box in boxSizesForGaussian(sigma.toDouble(), passes = 3)) {
            val radius = (box - 1) / 2
            boxHorizontal(source, scratch, width, height, radius)
            boxVertical(scratch, source, width, height, radius)
        }
        return source
    }

    /** Box widths whose repeated application approximates a gaussian of [sigma]. */
    internal fun boxSizesForGaussian(sigma: Double, passes: Int): IntArray {
        val ideal = sqrt(12 * sigma * sigma / passes + 1)
        var lower = floor(ideal).toInt()
        if (lower % 2 == 0) lower--
        val upper = lower + 2
        val idealCount = (12 * sigma * sigma - passes * lower * lower - 4 * passes * lower - 3 * passes) /
            (-4 * lower - 4)
        val count = idealCount.roundToInt()
        return IntArray(passes) { if (it < count) lower else upper }
    }

    private fun boxHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        if (r <= 0) {
            src.copyInto(dst)
            return
        }
        val div = 2 * r + 1
        val half = div / 2
        for (y in 0 until h) {
            val row = y * w
            var a = 0
            var red = 0
            var green = 0
            var blue = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, w - 1)]
                a += p ushr 24
                red += (p shr 16) and 0xFF
                green += (p shr 8) and 0xFF
                blue += p and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = pack((a + half) / div, (red + half) / div, (green + half) / div, (blue + half) / div)
                val out = src[row + (x - r).coerceIn(0, w - 1)]
                val inn = src[row + (x + r + 1).coerceIn(0, w - 1)]
                a += (inn ushr 24) - (out ushr 24)
                red += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                green += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                blue += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }

    private fun boxVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        if (r <= 0) {
            src.copyInto(dst)
            return
        }
        val div = 2 * r + 1
        val half = div / 2
        for (x in 0 until w) {
            var a = 0
            var red = 0
            var green = 0
            var blue = 0
            for (i in -r..r) {
                val p = src[i.coerceIn(0, h - 1) * w + x]
                a += p ushr 24
                red += (p shr 16) and 0xFF
                green += (p shr 8) and 0xFF
                blue += p and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = pack((a + half) / div, (red + half) / div, (green + half) / div, (blue + half) / div)
                val out = src[(y - r).coerceIn(0, h - 1) * w + x]
                val inn = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
                a += (inn ushr 24) - (out ushr 24)
                red += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                green += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                blue += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }

    private fun pack(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b
}
