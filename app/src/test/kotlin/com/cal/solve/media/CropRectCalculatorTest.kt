package com.cal.solve.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropRectCalculatorTest {

    @Test
    fun clampEnforcesBoundsAndMinimumSpan() {
        val outOfBounds = NormalizedCropRect(left = -0.2f, top = 0.95f, right = 1.4f, bottom = 0.96f)
        val clamped = CropRectCalculator.clamp(outOfBounds)
        assertEquals(0f, clamped.left, 1e-5f)
        assertEquals(1f, clamped.right, 1e-5f)
        assertTrue(clamped.height >= CropRectCalculator.MIN_SPAN - 1e-5f)
        assertTrue(clamped.top >= 0f && clamped.bottom <= 1f)
    }

    @Test
    fun moveByKeepsSizeAndClampsInsideImage() {
        val start = NormalizedCropRect(0.2f, 0.3f, 0.6f, 0.5f)
        val moved = CropRectCalculator.moveBy(start, dxNorm = 0.8f, dyNorm = -0.9f)
        assertEquals(0.4f, moved.width, 1e-5f)
        assertEquals(0.2f, moved.height, 1e-5f)
        assertEquals(1.0f, moved.right, 1e-5f)
        assertEquals(0.0f, moved.top, 1e-5f)
    }

    @Test
    fun resizeEdgeNeverCollapsesBelowMinimumSpan() {
        val start = NormalizedCropRect(0.2f, 0.2f, 0.5f, 0.5f)
        val resized = CropRectCalculator.resizeEdge(start, leftDelta = 0.45f, bottomDelta = -0.45f)
        assertTrue(resized.width >= CropRectCalculator.MIN_SPAN - 1e-5f)
        assertTrue(resized.height >= CropRectCalculator.MIN_SPAN - 1e-5f)
    }

    @Test
    fun toPixelsProducesValidPositiveBounds() {
        val px = CropRectCalculator.toPixels(
            NormalizedCropRect(0.25f, 0.5f, 0.75f, 1.0f),
            imageWidth = 1000,
            imageHeight = 2000,
        )
        assertEquals(250, px.left)
        assertEquals(1000, px.top)
        assertEquals(500, px.width)
        assertEquals(1000, px.height)
    }
}
