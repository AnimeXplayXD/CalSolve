package com.cal.solve.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.ui.icons.MathEmblemIcon
import com.cal.solve.ui.state.KeypadMode
import com.cal.solve.ui.theme.LocalCalSolvePalette
import kotlin.math.roundToInt

/**
 * Compact morphing mode switcher emerging directly out of the circular mode button
 * into a tight rounded rectangle showing only Classic, Scientific, and Canvas (no header,
 * no descriptions, no full-width bottom sheet).
 */
@Composable
fun MorphingModeSwitcherOverlay(
    expanded: Boolean,
    anchorBoundsInRoot: Rect?,
    currentMode: KeypadMode,
    onSelect: (KeypadMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val anchor = anchorBoundsInRoot ?: return
    val density = LocalDensity.current
    val palette = LocalCalSolvePalette.current

    val transition = updateTransition(targetState = expanded, label = "modeMorph")

    // Keep overlay mounted until collapse animation finishes.
    if (!expanded && !transition.currentState && !transition.isRunning) return

    val anchorWidthDp = with(density) { anchor.width.toDp() }
    val anchorHeightDp = with(density) { anchor.height.toDp() }
    val collapsedCornerDp = anchorHeightDp / 2

    val containerWidth by transition.animateDp(
        transitionSpec = {
            spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
        },
        label = "morphWidth",
    ) { isOpen -> if (isOpen) 152.dp else anchorWidthDp }

    val containerHeight by transition.animateDp(
        transitionSpec = {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
        },
        label = "morphHeight",
    ) { isOpen -> if (isOpen) 138.dp else anchorHeightDp }

    val cornerRadius by transition.animateDp(
        transitionSpec = {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        },
        label = "morphCorner",
    ) { isOpen -> if (isOpen) 20.dp else collapsedCornerDp }

    val elevationAlpha by transition.animateFloat(
        transitionSpec = { spring(stiffness = Spring.StiffnessMedium) },
        label = "morphAlpha",
    ) { isOpen -> if (isOpen) 1f else 0.85f }

    val widthPx = with(density) { containerWidth.toPx() }
    val heightPx = with(density) { containerHeight.toPx() }

    // Anchor bottom-left edge strictly to the circular button's bottom-left corner so it emerges upward & right.
    val offsetX = anchor.left.roundToInt()
    val offsetY = (anchor.bottom - heightPx).roundToInt().coerceAtLeast(0)
    val shape = RoundedCornerShape(cornerRadius)

    Box(modifier = Modifier.fillMaxSize()) {
        // Lightweight invisible dismiss backdrop (no dark modal scrim covering the workspace).
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        val bgBrush = if (expanded || transition.isRunning) {
            Brush.verticalGradient(
                listOf(
                    palette.elevatedSheet.copy(alpha = 0.98f),
                    palette.cardSurface.copy(alpha = 0.98f),
                ),
            )
        } else {
            Brush.verticalGradient(listOf(palette.utilityTop.copy(alpha = 0.92f), palette.digitBottom))
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(width = containerWidth, height = containerHeight)
                .alpha(elevationAlpha)
                .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.6f))
                .clip(shape)
                .background(bgBrush)
                .border(
                    width = 0.9.dp,
                    brush = Brush.verticalGradient(listOf(palette.specularTop, palette.hairline, palette.specularBottom)),
                    shape = shape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "morphContent",
            ) { isOpen ->
                if (isOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        CompactModeItem(
                            icon = Icons.Rounded.GridView,
                            label = "Classic",
                            selected = currentMode == KeypadMode.CLASSIC,
                            onClick = { onSelect(KeypadMode.CLASSIC) },
                        )
                        CompactModeItem(
                            icon = Icons.Rounded.Functions,
                            label = "Scientific",
                            selected = currentMode == KeypadMode.SCIENTIFIC,
                            onClick = { onSelect(KeypadMode.SCIENTIFIC) },
                        )
                        CompactModeItem(
                            icon = Icons.Rounded.Draw,
                            label = "Canvas",
                            selected = currentMode == KeypadMode.CANVAS,
                            onClick = { onSelect(KeypadMode.CANVAS) },
                        )
                    }
                } else {
                    MathEmblemIcon(
                        tint = palette.textPrimary,
                        accent = palette.accent,
                        modifier = Modifier.size((anchorWidthDp * 0.44f).coerceIn(20.dp, 30.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactModeItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(39.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) palette.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) palette.accent else palette.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.accent else palette.textPrimary,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
            )
        }
    }
}
