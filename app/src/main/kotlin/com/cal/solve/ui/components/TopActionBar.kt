package com.cal.solve.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.ui.state.CanvasPaper
import com.cal.solve.ui.state.KeypadMode
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

/**
 * Persistent top chrome shared across Classic, Scientific, and full-screen Canvas:
 * - Left top: Accessibility History Sidebar button (swipe from left edge also opens drawer).
 * - Right top: Share · Pencil/Stylus picker (active in Canvas) · Three-Dot overflow menu (`⋮`).
 */
@Composable
fun TopActionBar(
    mode: KeypadMode,
    preferences: TogglePreferences,
    canvasPaper: CanvasPaper,
    onOpenHistory: () -> Unit,
    onShare: () -> Unit,
    onToggleBrushPicker: (() -> Unit)? = null,
    onToggleStepByStep: () -> Unit,
    onOpenConverter: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleExactFractions: () -> Unit,
    onOpenCameraScan: () -> Unit,
    onOpenPhotoPicker: () -> Unit,
    onOpenVoiceInput: () -> Unit,
    onOpenAiPack: () -> Unit,
    onCycleCanvasPaper: (() -> Unit)? = null,
    onClearCanvas: (() -> Unit)? = null,
    onSwitchMode: (KeypadMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCalSolvePalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left top corner — History sidebar button
        TactileButton(
            tone = TactileTone.GLASS_ICON,
            onClick = onOpenHistory,
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            elevation = 8.dp,
            contentDescription = "Open history sidebar",
        ) { tint ->
            Icon(Icons.Rounded.Menu, contentDescription = "History sidebar", tint = tint, modifier = Modifier.size(22.dp))
        }

        // Right top corner — Share, Pencil/Stylus variations, Three-Dot menu
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TactileButton(
                tone = TactileTone.GLASS_ICON,
                onClick = onShare,
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                elevation = 8.dp,
                contentDescription = "Share",
            ) { tint ->
                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = tint, modifier = Modifier.size(19.dp))
            }

            if (onToggleBrushPicker != null) {
                TactileButton(
                    tone = TactileTone.GLASS_ICON,
                    onClick = onToggleBrushPicker,
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    elevation = 8.dp,
                    contentDescription = "Pencil and stylus variations",
                ) { _ ->
                    Icon(
                        Icons.Rounded.Brush,
                        contentDescription = "Brush tools",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box {
                TactileButton(
                    tone = TactileTone.GLASS_ICON,
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    elevation = 8.dp,
                    contentDescription = "More options",
                ) { tint ->
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = tint, modifier = Modifier.size(21.dp))
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.elevatedSheet,
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (preferences.stepByStepEnabled) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (preferences.stepByStepEnabled) palette.accent else palette.textSecondary,
                            )
                        },
                        text = {
                            Text(
                                if (preferences.stepByStepEnabled) "Step-by-Step: ON" else "Step-by-Step: OFF",
                                color = palette.textPrimary,
                            )
                        },
                        onClick = {
                            onToggleStepByStep()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, tint = palette.textPrimary) },
                        text = { Text("Units & Currency Converter", color = palette.textPrimary) },
                        onClick = {
                            onOpenConverter()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = palette.textPrimary) },
                        text = { Text("Scan Problem (Camera)", color = palette.textPrimary) },
                        onClick = {
                            onOpenCameraScan()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.textPrimary) },
                        text = { Text("Pick Problem Photo", color = palette.textPrimary) },
                        onClick = {
                            onOpenPhotoPicker()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Mic, contentDescription = null, tint = palette.textPrimary) },
                        text = { Text("Speak Problem (Mic)", color = palette.textPrimary) },
                        onClick = {
                            onOpenVoiceInput()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = palette.textPrimary) },
                        text = { Text("Offline AI Pack (Gemma 4)", color = palette.textPrimary) },
                        onClick = {
                            onOpenAiPack()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Angle Mode: ${if (preferences.angleMode == AngleMode.DEG) "DEG" else "RAD"}",
                                color = palette.textPrimary,
                            )
                        },
                        onClick = {
                            onToggleAngleMode()
                            menuExpanded = false
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Exact Fractions: ${if (preferences.preferExactFractions) "ON" else "OFF"}",
                                color = palette.textPrimary,
                            )
                        },
                        onClick = {
                            onToggleExactFractions()
                            menuExpanded = false
                        },
                    )
                    if (mode == KeypadMode.CANVAS) {
                        HorizontalDivider(color = palette.hairline)
                        onCycleCanvasPaper?.let { cycle ->
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Grid4x4, contentDescription = null, tint = palette.textPrimary) },
                                text = { Text("Paper: ${canvasPaper.label}", color = palette.textPrimary) },
                                onClick = {
                                    cycle()
                                    menuExpanded = false
                                },
                            )
                        }
                        onClearCanvas?.let { clear ->
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = palette.danger) },
                                text = { Text("Clear Canvas", color = palette.danger) },
                                onClick = {
                                    clear()
                                    menuExpanded = false
                                },
                            )
                        }
                        HorizontalDivider(color = palette.hairline)
                        DropdownMenuItem(
                            text = { Text("Back to Classic Keypad", color = palette.textPrimary, fontSize = 14.sp) },
                            onClick = {
                                onSwitchMode(KeypadMode.CLASSIC)
                                menuExpanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}
