package com.cal.solve.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class TactileTone {
    DIGIT,
    UTILITY,
    OPERATOR,
    OPERATOR_ACTIVE,
    SCIENTIFIC,
    MODE_SWITCHER,
    GLASS_ICON,
}

/**
 * Tactile, shaded Apple-inspired key with:
 * - Layered vertical illumination gradient
 * - Specular top-edge rim highlight & grounded bottom shadow
 * - Spring compression (`0.93f`) + subtle pressed brightness flash + haptic tick
 */
@Composable
fun TactileButton(
    tone: TactileTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    elevation: Dp = 6.dp,
    enabled: Boolean = true,
    contentDescription: String? = null,
    content: @Composable BoxScope.(contentColor: Color) -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "keyScale",
    )

    val (rawTop, rawBottom, rawContent) = when (tone) {
        TactileTone.DIGIT -> Triple(palette.digitTop, palette.digitBottom, palette.digitText)
        TactileTone.UTILITY -> Triple(palette.utilityTop, palette.utilityBottom, palette.utilityText)
        TactileTone.OPERATOR -> Triple(palette.operatorTop, palette.operatorBottom, palette.operatorText)
        TactileTone.OPERATOR_ACTIVE -> Triple(Color(0xFFFFFFFF), Color(0xFFEBEBF0), palette.accent)
        TactileTone.SCIENTIFIC -> Triple(palette.sciTop, palette.sciBottom, palette.sciText)
        TactileTone.MODE_SWITCHER -> Triple(palette.utilityTop.copy(alpha = 0.92f), palette.digitBottom, palette.accent)
        TactileTone.GLASS_ICON -> Triple(palette.glassTop, palette.glassBottom, palette.textPrimary)
    }

    val topColor by animateColorAsState(
        targetValue = if (pressed) rawTop.lighten(0.14f) else rawTop,
        label = "keyTop",
    )
    val bottomColor by animateColorAsState(
        targetValue = if (pressed) rawBottom.lighten(0.16f) else rawBottom,
        label = "keyBottom",
    )
    val contentColor by animateColorAsState(targetValue = rawContent, label = "keyFg")

    val borderBrush = Brush.verticalGradient(
        colors = listOf(palette.specularTop, Color.Transparent, palette.specularBottom),
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (pressed) elevation / 3 else elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(width = 0.8.dp, brush = borderBrush, shape = shape)
            .drawWithContent {
                drawContent()
                // Soft upper inner sheen reminiscent of physical matte-glass keycaps.
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.25f), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.85f,
                    ),
                )
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(contentColor)
    }
}

val TactilePillShape = RoundedCornerShape(percent = 50)

private fun Color.lighten(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = alpha,
)
