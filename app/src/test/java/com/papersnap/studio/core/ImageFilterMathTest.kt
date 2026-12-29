package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ImageFilterMathTest {

    @Test
    fun originalAtDefaults_isIdentity() {
        val m = ImageFilterMath.buildColorMatrix(EnhancementFilter.ORIGINAL, 100, 100)
        val (r, g, b) = ImageFilterMath.applyRgb(m, 123, 45, 210)
        assertEquals(123, r)
        assertEquals(45, g)
        assertEquals(210, b)
    }

    @Test
    fun grayscale_equalizesChannels() {
        val m = ImageFilterMath.buildColorMatrix(EnhancementFilter.GRAY, 100, 100)
        val (r, g, b) = ImageFilterMath.applyRgb(m, 200, 50, 100)
        assertTrue(abs(r - g) <= 1)
        assertTrue(abs(g - b) <= 1)
    }

    @Test
    fun bw_pushesDarkDarkerAndLightLighter() {
        val m = ImageFilterMath.buildColorMatrix(EnhancementFilter.BW, 100, 100)
        val (darkR, _, _) = ImageFilterMath.applyRgb(m, 40, 40, 40)
        val (lightR, _, _) = ImageFilterMath.applyRgb(m, 220, 220, 220)
        assertEquals(0, darkR)
        assertEquals(255, lightR)
    }

    @Test
    fun whitepaperFilter_brightensShadedBackgroundToNearWhite() {
        val w = 64
        val h = 64
        // Shaded gray paper (160,160,160) with dark ink stroke in center
        val src = IntArray(w * h) { 0xFFA0A0A0.toInt() }
        src[32 * w + 32] = 0xFF151515.toInt()
        val out = ImageFilterMath.applyWhitepaperPixels(src, w, h, 100, 100)
        val bgR = (out[5 * w + 5] ushr 16) and 0xFF
        val inkR = (out[32 * w + 32] ushr 16) and 0xFF
        assertTrue(bgR >= 235)
        assertTrue(inkR < 60)
    }

    @Test
    fun thresholdBw_respectsAdjustableThreshold() {
        val src = IntArray(16) { 0xFF8C8C8C.toInt() } // lum = 140
        val lowThr = ImageFilterMath.applyThresholdBwPixels(src, 4, 4, threshold = 90)
        val highThr = ImageFilterMath.applyThresholdBwPixels(src, 4, 4, threshold = 190)
        assertEquals(255, lowThr[0] and 0xFF)
        assertEquals(0, highThr[0] and 0xFF)
    }

    @Test
    fun colorBoost_increasesChromaSpread() {
        val m = ImageFilterMath.buildColorMatrix(EnhancementFilter.COLOR, 100, 100)
        val (r, g, b) = ImageFilterMath.applyRgb(m, 180, 100, 100)
        assertTrue((r - g) > 80)
        assertEquals(g, b)
    }

    @Test
    fun brightness_scalesLinearly() {
        val m = ImageFilterMath.buildColorMatrix(EnhancementFilter.ORIGINAL, 100, 120)
        val (r, g, b) = ImageFilterMath.applyRgb(m, 100, 100, 100)
        assertEquals(120, r)
        assertEquals(120, g)
        assertEquals(120, b)
    }
}
