package com.cal.solve.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.ui.state.KeypadMode
import com.cal.solve.ui.theme.LocalCalSolvePalette

/**
 * Apple-style translucent mode picker opened by the custom mathematical emblem key.
 * Strictly presents the 3 requested modes: Classic, Scientific, and Canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeSwitcherSheet(
    currentMode: KeypadMode,
    onSelect: (KeypadMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.elevatedSheet,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Workspace Mode",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier.padding(bottom = 4.dp),
            )

            ModeRow(
                icon = Icons.Rounded.GridView,
                title = "Classic",
                subtitle = "Clean everyday keypad with exact arithmetic & %",
                selected = currentMode == KeypadMode.CLASSIC,
                onClick = { onSelect(KeypadMode.CLASSIC) },
            )
            ModeRow(
                icon = Icons.Rounded.Functions,
                title = "Scientific",
                subtitle = "Expanded pad for trig, logs, algebra, d/dx & ∫",
                selected = currentMode == KeypadMode.SCIENTIFIC,
                onClick = { onSelect(KeypadMode.SCIENTIFIC) },
            )
            ModeRow(
                icon = Icons.Rounded.Draw,
                title = "Canvas",
                subtitle = "Full-screen blank pad for finger & stylus input",
                selected = currentMode == KeypadMode.CANVAS,
                onClick = { onSelect(KeypadMode.CANVAS) },
            )
        }
    }
}

@Composable
private fun ModeRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val bgBrush = if (selected) {
        Brush.horizontalGradient(listOf(palette.accentSoft, palette.cardSurface))
    } else {
        Brush.horizontalGradient(listOf(palette.cardSurface, palette.cardSurface))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .border(
                width = if (selected) 1.2.dp else 0.7.dp,
                color = if (selected) palette.accent.copy(alpha = 0.65f) else palette.hairline,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (selected) palette.accent else palette.digitTop.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) palette.operatorText else palette.textPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 12.sp, color = palette.textSecondary, lineHeight = 16.sp)
        }
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = palette.accent, modifier = Modifier.size(22.dp))
        }
    }
}
