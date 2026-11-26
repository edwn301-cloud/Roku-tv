package com.personaltv.home.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {

    @Test
    fun boxSizesApproximateTheRequestedSigma() {
        assertArrayEquals(intArrayOf(5, 5, 7), Blur.boxSizesForGaussian(3.0, 3))
    }

    @Test
    fun uniformImageIsUnchanged() {
        val grey = ColorMath.argb(255, 120, 130, 140)
        val pixels = IntArray(40 * 30) { grey }
        val out = Blur.gaussian(pixels, 40, 30, 6f)
        assertTrue(out.all { it == grey })
    }

    @Test
    fun brightPointSpreadsSymmetricallyAndKeepsItsEnergy() {
        val w = 41
        val h = 41
        val pixels = IntArray(w * h) { ColorMath.argb(255, 0, 0, 0) }
        pixels[20 * w + 20] = ColorMath.argb(255, 255, 255, 255)
        val out = Blur.gaussian(pixels, w, h, 2f)
        val left = ColorMath.red(out[20 * w + 17])
        val right = ColorMath.red(out[20 * w + 23])
        val up = ColorMath.red(out[17 * w + 20])
        assertEquals(left, right)
        // Horizontal and vertical passes round separately, so the axes may differ by one level.
        assertEquals(left.toFloat(), up.toFloat(), 1f)
        assertTrue(ColorMath.red(out[20 * w + 20]) < 255)
        val energy = out.sumOf { ColorMath.red(it) }
        assertTrue("energy $energy", energy in 200..320)
    }

    @Test
    fun tinyImagesDoNotOverrunTheirEdges() {
        val pixels = IntArray(3 * 2) { ColorMath.argb(255, it * 40, 0, 0) }
        val out = Blur.gaussian(pixels, 3, 2, 8f)
        assertEquals(6, out.size)
    }
}

class ColorMathTest {

    @Test
    fun luminanceSpansBlackToWhite() {
        assertEquals(0f, ColorMath.luminance(ColorMath.argb(255, 0, 0, 0)), 1e-4f)
        assertEquals(1f, ColorMath.luminance(ColorMath.argb(255, 255, 255, 255)), 1e-4f)
    }

    @Test
    fun edgeColorReadsTheBorderOfABanner() {
        val w = 32
        val h = 18
        val red = ColorMath.argb(255, 200, 20, 30)
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (x in 4..27 && y in 4..13) ColorMath.argb(255, 255, 255, 255) else red
        }
        assertEquals(red, ColorMath.edgeColor(pixels, w, h))
    }

    @Test
    fun transparentEdgesHaveNoColor() {
        val pixels = IntArray(16 * 9) { 0 }
        assertNull(ColorMath.edgeColor(pixels, 16, 9))
    }

    @Test
    fun lightBrandColorsStayLight() {
        val white = ColorMath.argb(255, 250, 250, 250)
        val tile = ColorMath.tileBackgroundFor(white)
        assertTrue(ColorMath.luminance(tile) > 0.8f)
        val netflixRed = ColorMath.argb(255, 229, 9, 20)
        val tileRed = ColorMath.tileBackgroundFor(netflixRed)
        assertTrue(ColorMath.red(tileRed) > ColorMath.green(tileRed) * 3)
    }

    @Test
    fun hslRoundTrips() {
        val c = ColorMath.argb(255, 40, 120, 200)
        val hsl = ColorMath.toHsl(c)
        val back = ColorMath.fromHsl(hsl[0], hsl[1], hsl[2])
        assertEquals(ColorMath.red(c).toFloat(), ColorMath.red(back).toFloat(), 1f)
        assertEquals(ColorMath.green(c).toFloat(), ColorMath.green(back).toFloat(), 1f)
        assertEquals(ColorMath.blue(c).toFloat(), ColorMath.blue(back).toFloat(), 1f)
    }
}

class FormatsTest {

    @Test
    fun clockIsQuietIn12HourForm() {
        assertEquals("12:05", ClockFormat.format(0, 5, use24Hour = false))
        assertEquals("1:07", ClockFormat.format(13, 7, use24Hour = false))
        assertEquals("12:30", ClockFormat.format(12, 30, use24Hour = false))
        assertEquals("09:41", ClockFormat.format(9, 41, use24Hour = true))
        assertEquals(1_000L, ClockFormat.millisToNextMinute(59_000L))
    }

    @Test
    fun trackTimes() {
        assertEquals("0:07", Durations.format(7_000))
        assertEquals("3:42", Durations.format(222_000))
        assertEquals("1:02:09", Durations.format(3_729_000))
        assertEquals("0:00", Durations.format(-5))
    }

    @Test
    fun weatherCodes() {
        assertEquals(WeatherKind.PartlyCloudy, WeatherCodes.kind(2))
        assertEquals(WeatherKind.Thunder, WeatherCodes.kind(96))
        assertEquals("Mostly clear", WeatherCodes.describe(1))
        assertEquals(68, Temperature.fromCelsius(20.0, fahrenheit = true))
        assertEquals(-3, Temperature.fromCelsius(-3.4, fahrenheit = false))
        assertTrue(Temperature.prefersFahrenheit("us"))
    }

    @Test
    fun timeZoneCities() {
        assertEquals("Los Angeles", TimeZoneCity.cityFor("America/Los_Angeles"))
        assertEquals("Buenos Aires", TimeZoneCity.cityFor("America/Argentina/Buenos_Aires"))
        assertNull(TimeZoneCity.cityFor("UTC"))
        assertNull(TimeZoneCity.cityFor("Etc/GMT+5"))
    }

    @Test
    fun searchRanksNaturalMatchesFirst() {
        assertEquals(100, SearchMatcher.score("Café", "cafe"))
        assertTrue(SearchMatcher.score("prime", "Prime Video") > SearchMatcher.score("prime", "Amazon Prime"))
        assertTrue(SearchMatcher.score("you tube", "YouTube") > 0)
        assertTrue(SearchMatcher.score("pv", "Prime Video") > 0)
        assertTrue(SearchMatcher.score("yt", "YouTube") > 0)
        assertEquals(0, SearchMatcher.score("zz", "Netflix"))
        assertEquals(0, SearchMatcher.score("  ", "Netflix"))
    }
}

class DockOrderTest {

    private val installed = listOf(
        AppRef("com.zeta", "com.zeta", "Zeta"),
        AppRef("com.netflix.ninja", "com.netflix.ninja", "Netflix"),
        AppRef("com.alpha", "com.alpha", "Alpha"),
        AppRef("com.google.android.youtube.tv", "com.google.android.youtube.tv", "YouTube"),
    )

    @Test
    fun suggestionsLeadWithKnownAppsThenAlphabetical() {
        assertEquals(
            listOf("com.google.android.youtube.tv", "com.netflix.ninja", "com.alpha", "com.zeta"),
            DockOrder.suggested(installed),
        )
        assertEquals(2, DockOrder.suggested(installed, limit = 2).size)
    }

    @Test
    fun moveClampsAtTheEnds() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), DockOrder.move(list, "a", 1))
        assertEquals(listOf("a", "b", "c"), DockOrder.move(list, "a", -1))
        assertEquals(listOf("b", "c", "a"), DockOrder.move(list, "a", 5))
        assertEquals(list, DockOrder.move(list, "missing", 1))
    }

    @Test
    fun resolveDropsUninstalledApps() {
        assertEquals(listOf("b", "a"), DockOrder.resolve(listOf("b", "x", "a", "b"), setOf("a", "b")))
    }

    @Test
    fun recentLaunchesStayDistinct() {
        assertEquals(listOf("b", "a", "c"), DockOrder.recordLaunch(listOf("a", "b", "c"), "b"))
        assertEquals(2, DockOrder.recordLaunch(listOf("a", "b", "c"), "d", max = 2).size)
    }
}
