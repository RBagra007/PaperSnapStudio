package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class IdCardLayoutEngineTest {

    @Test
    fun oneSideLayout_centersSingleCardWithNoBackSlot() {
        val layout = IdCardLayoutEngine.computeSheetLayout(
            hasBack = false,
            config = IdCardSheetConfig(sideMode = IdCardSideMode.ONE_SIDE, scale = IdCardScale.ACTUAL)
        )
        assertNull(layout.backSlot)
        val frontCenterX = layout.frontSlot.left + layout.frontSlot.width / 2f
        assertTrue(abs(frontCenterX - layout.sheetWidth / 2f) < 1f)
        // Actual ID-1 width (~85.6mm on 210mm A4 => ~674px at 1654px wide)
        val ratio = layout.frontSlot.width / layout.frontSlot.height
        assertTrue(abs(ratio - IdCardLayoutEngine.ID1_ASPECT.toFloat()) < 0.02f)
        assertTrue(layout.frontSlot.width in 660f..690f)
    }

    @Test
    fun twoSideStacked_placesFrontAboveBackWithinBounds() {
        val layout = IdCardLayoutEngine.computeSheetLayout(
            hasBack = true,
            config = IdCardSheetConfig(
                sideMode = IdCardSideMode.TWO_SIDE,
                arrangement = IdCardArrangement.STACKED,
                scale = IdCardScale.LARGE
            )
        )
        val back = layout.backSlot
        assertNotNull(back)
        assertTrue(layout.frontSlot.bottom < back!!.top)
        assertTrue(layout.frontSlot.left >= 0f && layout.frontSlot.right <= layout.sheetWidth)
        assertTrue(back.bottom <= layout.sheetHeight)
        assertTrue(layout.frontSlot.width > 950f) // Large copy is noticeably larger than actual size
    }

    @Test
    fun twoSideSideBySide_placesFrontLeftOfBackWithoutOverlap() {
        val layout = IdCardLayoutEngine.computeSheetLayout(
            hasBack = true,
            config = IdCardSheetConfig(
                sideMode = IdCardSideMode.TWO_SIDE,
                arrangement = IdCardArrangement.SIDE_BY_SIDE,
                scale = IdCardScale.LARGE
            )
        )
        val back = layout.backSlot
        assertNotNull(back)
        assertTrue(layout.frontSlot.right < back!!.left)
        assertTrue(layout.frontSlot.left >= 0f)
        assertTrue(back.right <= layout.sheetWidth)
        assertEquals(layout.frontSlot.top, back.top, 0.5f)
    }

    @Test
    fun fitInsideSlot_preservesAspectRatio() {
        val slot = CardRect(100f, 100f, 400f, 250f)
        val fitted = IdCardLayoutEngine.fitInsideSlot(1000, 500, slot)
        assertEquals(2.0f, fitted.width / fitted.height, 0.01f)
        assertTrue(fitted.left >= slot.left && fitted.right <= slot.right)
        assertTrue(fitted.top >= slot.top && fitted.bottom <= slot.bottom)
    }

    @Test
    fun defaultIdCardQuad_staysValidAndCentered() {
        val quad = IdCardLayoutEngine.defaultIdCardQuad(1200.0, 1600.0)
        assertEquals(4, quad.size)
        assertTrue(GeometryProcessor.isValidConvexQuad(quad))
        val cx = quad.sumOf { it.x } / 4.0
        val cy = quad.sumOf { it.y } / 4.0
        assertEquals(600.0, cx, 2.0)
        assertEquals(800.0, cy, 2.0)
    }
}
