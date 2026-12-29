package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeometryProcessorTest {

    @Test
    fun defaultQuad_isFourPercentInsetClockwise() {
        val quad = GeometryProcessor.defaultQuad(1000.0, 500.0)
        assertEquals(4, quad.size)
        assertEquals(PointD(40.0, 20.0), quad[0])
        assertEquals(PointD(960.0, 20.0), quad[1])
        assertEquals(PointD(960.0, 480.0), quad[2])
        assertEquals(PointD(40.0, 480.0), quad[3])
        assertTrue(GeometryProcessor.isValidConvexQuad(quad))
    }

    @Test
    fun isValidConvexQuad_rejectsBowtieAndCollinear() {
        val bowtie = listOf(
            PointD(0.0, 0.0),
            PointD(100.0, 100.0),
            PointD(100.0, 0.0),
            PointD(0.0, 100.0)
        )
        assertFalse(GeometryProcessor.isValidConvexQuad(bowtie))

        val tiny = listOf(
            PointD(0.0, 0.0),
            PointD(5.0, 0.0),
            PointD(5.0, 5.0),
            PointD(0.0, 5.0)
        )
        assertFalse(GeometryProcessor.isValidConvexQuad(tiny))
    }

    @Test
    fun solveHomography_identityForMatchingRectangles() {
        val rect = listOf(
            PointD(0.0, 0.0),
            PointD(99.0, 0.0),
            PointD(99.0, 199.0),
            PointD(0.0, 199.0)
        )
        val h = GeometryProcessor.solveHomography(rect, rect)
        assertEquals(1.0, h[0], 1e-6)
        assertEquals(0.0, h[1], 1e-6)
        assertEquals(0.0, h[2], 1e-6)
        assertEquals(0.0, h[3], 1e-6)
        assertEquals(1.0, h[4], 1e-6)
        assertEquals(0.0, h[5], 1e-6)
        assertEquals(0.0, h[6], 1e-6)
        assertEquals(0.0, h[7], 1e-6)
    }

    @Test
    fun perspectiveWarp_rectifiesHighContrastBoxCleanly() {
        val w = 120
        val h = 100
        val pixels = IntArray(w * h) { 0xFF000000.toInt() }
        for (y in 15..84) {
            for (x in 20..99) {
                pixels[y * w + x] = 0xFFFFFFFF.toInt()
            }
        }
        val quad = listOf(
            PointD(20.0, 15.0),
            PointD(99.0, 15.0),
            PointD(99.0, 84.0),
            PointD(20.0, 84.0)
        )
        val warped = GeometryProcessor.perspectiveWarpPixels(pixels, w, h, quad)
        assertEquals(79, warped.width)
        assertEquals(69, warped.height)
        assertEquals(0xFFFFFFFF.toInt(), warped.pixels[(warped.height / 2) * warped.width + (warped.width / 2)])
    }

    @Test
    fun detectDocumentQuad_detectsTiltedTrapezoidPaper() {
        val w = 220
        val h = 220
        val pixels = IntArray(w * h) { 0xFF1A1A1A.toInt() }
        // Fill a tilted trapezoid sheet inside dark desk background
        val tl = PointD(52.0, 28.0)
        val tr = PointD(168.0, 38.0)
        val br = PointD(188.0, 188.0)
        val bl = PointD(34.0, 178.0)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (pointInConvexQuad(x.toDouble(), y.toDouble(), listOf(tl, tr, br, bl))) {
                    pixels[y * w + x] = 0xFFF7F7F7.toInt()
                }
            }
        }
        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertTrue(res.foundDocument)
        assertTrue(res.confidence >= 0.3f)
        assertEquals(4, res.quad.size)
        // Verify detected corners stay reasonably close to tilted sheet corners
        assertTrue(abs(res.quad[0].x - tl.x) <= 14.0 && abs(res.quad[0].y - tl.y) <= 14.0)
        assertTrue(abs(res.quad[2].x - br.x) <= 14.0 && abs(res.quad[2].y - br.y) <= 14.0)
    }

    @Test
    fun suggestDocumentQuad_fallsBackOnFlatImage() {
        val w = 100
        val h = 100
        val pixels = IntArray(w * h) { 0xFFCCCCCC.toInt() }
        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertFalse(res.foundDocument)
        assertEquals(GeometryProcessor.defaultQuad(100.0, 100.0), res.quad)
    }

    @Test
    fun moveEdge_shiftsBothEndpointsAndClamps() {
        val quad = GeometryProcessor.defaultQuad(100.0, 100.0)
        val shifted = GeometryProcessor.moveEdge(quad, edgeIndex = 0, dx = 0.0, dy = 10.0, maxW = 100.0, maxH = 100.0)
        assertEquals(14.0, shifted[0].y, 1e-6)
        assertEquals(14.0, shifted[1].y, 1e-6)
        assertEquals(96.0, shifted[2].y, 1e-6)
    }

    @Test
    fun rotateQuad90Clockwise_rotatesCoordinatesAndOrdersClockwise() {
        val quad = listOf(
            PointD(10.0, 20.0),
            PointD(90.0, 20.0),
            PointD(90.0, 180.0),
            PointD(10.0, 180.0)
        )
        val rotated = GeometryProcessor.rotateQuad90Clockwise(quad, srcW = 100.0, srcH = 200.0)
        assertEquals(4, rotated.size)
        assertTrue(GeometryProcessor.isValidConvexQuad(rotated))
        assertEquals(20.0, rotated[0].x, 1e-6)
        assertEquals(10.0, rotated[0].y, 1e-6)
    }

    @Test
    fun computeRectifiedDimensions_capsMaxSide() {
        val quad = listOf(
            PointD(0.0, 0.0),
            PointD(4000.0, 0.0),
            PointD(4000.0, 2000.0),
            PointD(0.0, 2000.0)
        )
        val (outW, outH) = GeometryProcessor.computeRectifiedDimensions(quad, maxSide = 2200)
        assertEquals(2200, outW)
        assertEquals(1100, outH)
    }

    @Test
    fun detectDocumentQuad_ignoresStraySpecksAndDistractorLineOutsideSheet() {
        val w = 220
        val h = 220
        val pixels = IntArray(w * h) { 0xFF202020.toInt() }
        val tl = PointD(48.0, 36.0)
        val tr = PointD(172.0, 32.0)
        val br = PointD(178.0, 184.0)
        val bl = PointD(44.0, 186.0)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (pointInConvexQuad(x.toDouble(), y.toDouble(), listOf(tl, tr, br, bl))) {
                    pixels[y * w + x] = 0xFFF2F2F2.toInt()
                }
            }
        }
        // Add isolated bright specks near frame corners + thin distractor cable/line
        val specks = listOf(10 to 12, 206 to 14, 14 to 204, 205 to 205, 18 to 100, 200 to 110)
        for ((sx, sy) in specks) {
            pixels[sy * w + sx] = 0xFFFFFFFF.toInt()
            pixels[sy * w + sx + 1] = 0xFFFFFFFF.toInt()
        }
        for (x in 8..34) {
            pixels[18 * w + x] = 0xFFDCDCDC.toInt()
            pixels[19 * w + x] = 0xFFDCDCDC.toInt()
        }
        // Add dense interior dark text bars so detector must ignore interior clutter
        for (barY in listOf(70, 92, 114, 136, 158)) {
            for (y in barY..barY + 5) {
                for (x in 64..156) {
                    pixels[y * w + x] = 0xFF2A2A2A.toInt()
                }
            }
        }

        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertTrue(res.foundDocument)
        assertTrue(abs(res.quad[0].x - tl.x) <= 10.0 && abs(res.quad[0].y - tl.y) <= 10.0)
        assertTrue(abs(res.quad[2].x - br.x) <= 10.0 && abs(res.quad[2].y - br.y) <= 10.0)
    }

    @Test
    fun detectDocumentQuad_detectsDarkCardOnLightBackground() {
        val w = 220
        val h = 180
        val pixels = IntArray(w * h) { 0xFFEDEDED.toInt() }
        val tl = PointD(42.0, 34.0)
        val tr = PointD(180.0, 38.0)
        val br = PointD(176.0, 132.0)
        val bl = PointD(38.0, 128.0)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (pointInConvexQuad(x.toDouble(), y.toDouble(), listOf(tl, tr, br, bl))) {
                    pixels[y * w + x] = 0xFF283440.toInt()
                }
            }
        }
        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertTrue(res.foundDocument)
        assertTrue(abs(res.quad[0].x - tl.x) <= 10.0 && abs(res.quad[0].y - tl.y) <= 10.0)
        assertTrue(abs(res.quad[2].x - br.x) <= 10.0 && abs(res.quad[2].y - br.y) <= 10.0)
    }

    @Test
    fun detectDocumentQuad_handlesShadowGradientAcrossSheet() {
        val w = 220
        val h = 220
        val pixels = IntArray(w * h)
        val tl = PointD(45.0, 30.0)
        val tr = PointD(175.0, 30.0)
        val br = PointD(175.0, 190.0)
        val bl = PointD(45.0, 190.0)
        for (y in 0 until h) {
            for (x in 0 until w) {
                // Smooth diagonal lighting gradient (~55% darker at bottom-right)
                val shade = 1.0 - 0.50 * ((x + y).toDouble() / (w + h))
                val base = if (pointInConvexQuad(x.toDouble(), y.toDouble(), listOf(tl, tr, br, bl))) 245.0 else 55.0
                val c = (base * shade).toInt().coerceIn(0, 255)
                pixels[y * w + x] = (0xFF shl 24) or (c shl 16) or (c shl 8) or c
            }
        }
        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertTrue(res.foundDocument)
        assertTrue(abs(res.quad[0].x - tl.x) <= 12.0 && abs(res.quad[0].y - tl.y) <= 12.0)
        assertTrue(abs(res.quad[2].x - br.x) <= 12.0 && abs(res.quad[2].y - br.y) <= 12.0)
    }

    @Test
    fun detectDocumentQuad_refinesOccludedCornerUsingEdgeLines() {
        val w = 220
        val h = 220
        val pixels = IntArray(w * h) { 0xFF181818.toInt() }
        val tl = PointD(44.0, 34.0)
        val tr = PointD(176.0, 34.0)
        val br = PointD(176.0, 184.0)
        val bl = PointD(44.0, 184.0)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val inside = pointInConvexQuad(x.toDouble(), y.toDouble(), listOf(tl, tr, br, bl))
                // Cut a small notch out of the bottom-right corner (simulating a finger/rounded corner)
                val clippedBr = (x - br.x) + (y - br.y) > -20.0
                if (inside && !clippedBr) {
                    pixels[y * w + x] = 0xFFF5F5F5.toInt()
                }
            }
        }
        val res = GeometryProcessor.detectDocumentQuad(pixels, w, h)
        assertTrue(res.foundDocument)
        // Line-intersection refinement should pull BR close to the true geometric corner (176, 184)
        assertTrue(abs(res.quad[2].x - br.x) <= 8.0 && abs(res.quad[2].y - br.y) <= 8.0)
    }

    @Test
    fun smoothQuad_dampsTinyJitterAndSnapsOnLargeJump() {
        val base = listOf(
            PointD(0.10, 0.10),
            PointD(0.90, 0.10),
            PointD(0.90, 0.90),
            PointD(0.10, 0.90)
        )
        val jitter = base.map { PointD(it.x + 0.002, it.y - 0.001) }
        val damped = GeometryProcessor.smoothQuad(base, jitter, deltaSeconds = 1.0 / 60.0)
        // Deadzone damping should keep movement significantly smaller than raw jitter
        assertTrue(abs(damped[0].x - base[0].x) < 0.0008)

        val farJump = listOf(
            PointD(0.45, 0.45),
            PointD(0.95, 0.45),
            PointD(0.95, 0.95),
            PointD(0.45, 0.95)
        )
        val snapped = GeometryProcessor.smoothQuad(base, farJump, deltaSeconds = 1.0 / 60.0, snapThreshold = 0.22)
        assertEquals(farJump, snapped)
    }

    @Test
    fun mapNormalizedFillCenter_accountsForAspectCropAndMirroring() {
        // 3:4 portrait analysis buffer (480x640) displayed on a tall 9:20 phone canvas (1080x2400)
        val (cx, cy) = GeometryProcessor.mapNormalizedFillCenter(
            pt = PointD(0.5, 0.5),
            srcW = 480,
            srcH = 640,
            viewW = 1080f,
            viewH = 2400f
        )
        assertEquals(540f, cx, 0.5f)
        assertEquals(1200f, cy, 0.5f)

        // Scaled width = 2400 * (480/640) = 1800, crop offset = (1800 - 1080)/2 = 360
        // So normalized x=0.2 sits at 0.2*1800 - 360 = 0
        val (lx, ly) = GeometryProcessor.mapNormalizedFillCenter(
            pt = PointD(0.2, 0.25),
            srcW = 480,
            srcH = 640,
            viewW = 1080f,
            viewH = 2400f
        )
        assertEquals(0f, lx, 0.5f)
        assertEquals(600f, ly, 0.5f)

        // Mirroring flips x=0.2 -> 0.8 => 0.8*1800 - 360 = 1080
        val (mx, my) = GeometryProcessor.mapNormalizedFillCenter(
            pt = PointD(0.2, 0.25),
            srcW = 480,
            srcH = 640,
            viewW = 1080f,
            viewH = 2400f,
            mirrorX = true
        )
        assertEquals(1080f, mx, 0.5f)
        assertEquals(600f, my, 0.5f)
    }

    private fun pointInConvexQuad(px: Double, py: Double, quad: List<PointD>): Boolean {
        var sign = 0.0
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            val c = (b.x - a.x) * (py - a.y) - (b.y - a.y) * (px - a.x)
            if (sign == 0.0) sign = c else if (sign * c < 0) return false
        }
        return true
    }
}
