package com.cal.solve.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Custom geometric mathematical emblem created for CalSolve's mode switcher button
 * (replaces generic boxed calculator icons).
 *
 * Combines:
 * - Sweeping calculus integral curve (`∫`)
 * - Crisp geometric radical mark (`√`)
 * - Precision origin node dot highlighting active mode switching
 */
@Composable
fun MathEmblemIcon(
    tint: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = w * 0.088f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        // Subtle sweeping integral curve on the left half
        val integral = Path().apply {
            moveTo(w * 0.42f, h * 0.19f)
            cubicTo(
                w * 0.31f, h * 0.14f,
                w * 0.27f, h * 0.26f,
                w * 0.28f, h * 0.50f,
            )
            cubicTo(
                w * 0.29f, h * 0.74f,
                w * 0.24f, h * 0.87f,
                w * 0.14f, h * 0.81f,
            )
        }
        drawPath(integral, color = accent, style = stroke)

        // Crisp radical roof (√) on the right side
        val radical = Path().apply {
            moveTo(w * 0.41f, h * 0.56f)
            lineTo(w * 0.48f, h * 0.56f)
            lineTo(w * 0.55f, h * 0.74f)
            lineTo(w * 0.67f, h * 0.30f)
            lineTo(w * 0.88f, h * 0.30f)
        }
        drawPath(radical, color = tint, style = stroke)

        // Precision mini plus / origin sparkle beneath the radical vinculum
        val cx = w * 0.76f
        val cy = h * 0.58f
        val arm = w * 0.085f
        val thinStroke = Stroke(width = w * 0.072f, cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.9f), Offset(cx - arm, cy), Offset(cx + arm, cy), thinStroke.width, StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.9f), Offset(cx, cy - arm), Offset(cx, cy + arm), thinStroke.width, StrokeCap.Round)

        // Tiny amber node marking the calculus differential point
        drawCircle(
            color = accent,
            radius = w * 0.055f,
            center = Offset(w * 0.45f, h * 0.21f),
        )
    }
}
