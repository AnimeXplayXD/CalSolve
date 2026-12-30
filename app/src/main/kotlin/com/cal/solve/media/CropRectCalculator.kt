package com.cal.solve.media

import kotlin.math.roundToInt

/**
 * Pure-Kotlin crop rectangle expressed in normalized `[0f..1f]` coordinates relative to
 * an upright image. Keeping crop math independent of Android lets us unit-test edge clamping
 * and resize invariants directly on the JVM.
 */
data class NormalizedCropRect(
    val left: Float = 0.08f,
    val top: Float = 0.25f,
    val right: Float = 0.92f,
    val bottom: Float = 0.72f,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

data class PixelCropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

object CropRectCalculator {

    const val MIN_SPAN = 0.10f

    fun clamp(rect: NormalizedCropRect): NormalizedCropRect {
        val l = rect.left.coerceIn(0f, 1f - MIN_SPAN)
        val t = rect.top.coerceIn(0f, 1f - MIN_SPAN)
        val r = rect.right.coerceIn(l + MIN_SPAN, 1f)
        val b = rect.bottom.coerceIn(t + MIN_SPAN, 1f)
        return NormalizedCropRect(l, t, r, b)
    }

    fun moveBy(rect: NormalizedCropRect, dxNorm: Float, dyNorm: Float): NormalizedCropRect {
        val w = rect.width.coerceIn(MIN_SPAN, 1f)
        val h = rect.height.coerceIn(MIN_SPAN, 1f)
        val newLeft = (rect.left + dxNorm).coerceIn(0f, 1f - w)
        val newTop = (rect.top + dyNorm).coerceIn(0f, 1f - h)
        return NormalizedCropRect(newLeft, newTop, newLeft + w, newTop + h)
    }

    fun resizeEdge(
        rect: NormalizedCropRect,
        leftDelta: Float = 0f,
        topDelta: Float = 0f,
        rightDelta: Float = 0f,
        bottomDelta: Float = 0f,
    ): NormalizedCropRect {
        val l = (rect.left + leftDelta).coerceIn(0f, rect.right - MIN_SPAN)
        val t = (rect.top + topDelta).coerceIn(0f, rect.bottom - MIN_SPAN)
        val r = (rect.right + rightDelta).coerceIn(l + MIN_SPAN, 1f)
        val b = (rect.bottom + bottomDelta).coerceIn(t + MIN_SPAN, 1f)
        return clamp(NormalizedCropRect(l, t, r, b))
    }

    fun toPixels(rect: NormalizedCropRect, imageWidth: Int, imageHeight: Int): PixelCropRect {
        require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive." }
        val safe = clamp(rect)
        val pxLeft = (safe.left * imageWidth).roundToInt().coerceIn(0, imageWidth - 1)
        val pxTop = (safe.top * imageHeight).roundToInt().coerceIn(0, imageHeight - 1)
        val pxRight = (safe.right * imageWidth).roundToInt().coerceIn(pxLeft + 1, imageWidth)
        val pxBottom = (safe.bottom * imageHeight).roundToInt().coerceIn(pxTop + 1, imageHeight)
        return PixelCropRect(
            left = pxLeft,
            top = pxTop,
            width = pxRight - pxLeft,
            height = pxBottom - pxTop,
        )
    }
}
