package com.cal.solve.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.ModeEdit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.geometry.ImmutableSegment
import androidx.ink.geometry.ImmutableVec
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.cal.solve.ui.state.CanvasPaper
import com.cal.solve.ui.state.InkTool
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

/**
 * Full-screen blank Canvas mode powered by Jetpack Ink 1.0.0 (`androidx.ink`):
 * - Accepts BOTH stylus AND finger touches identically as smooth low-latency ink.
 * - All keypad buttons are removed for an uncluttered full-display math sheet.
 * - History sidebar opens strictly via the top-left menu button (no swipe-to-open gesture).
 */
@Composable
fun CanvasScreen(
    activeTool: InkTool,
    activeColor: Color,
    strokeSize: Float,
    paper: CanvasPaper,
    brushPickerVisible: Boolean,
    clearSignal: Int,
    onSelectTool: (InkTool) -> Unit,
    onSelectColor: (Color) -> Unit,
    onSelectSize: (Float) -> Unit,
    onRegisterExportBitmap: ((() -> Bitmap?) -> Unit),
    onSolveInk: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCalSolvePalette.current
    val textureStore = remember { TextureBitmapStore { null } }
    val strokeRenderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val identityComposeMatrix = remember { Matrix() }
    val identityAndroidMatrix = remember { AndroidMatrix() }

    // Snapshot-backed dry-ink list prevents 1-frame wet-to-dry flicker inside onStrokesFinished.
    val strokes = remember { mutableStateListOf<Stroke>() }
    val redoStack = remember { mutableStateListOf<Stroke>() }
    var lastClearSeen by remember { mutableStateOf(clearSignal) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }

    if (clearSignal != lastClearSeen) {
        lastClearSeen = clearSignal
        strokes.clear()
        redoStack.clear()
    }

    val renderCurrentBitmap: () -> Bitmap? = {
        if (surfaceSize.width <= 0 || surfaceSize.height <= 0 || strokes.isEmpty()) {
            null
        } else {
            // Compute tight bounding box around drawn strokes so vision/OCR sees crisp, large glyphs.
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            strokes.forEach { stroke ->
                stroke.shape.computeBoundingBox()?.let { b ->
                    if (b.xMin < minX) minX = b.xMin
                    if (b.yMin < minY) minY = b.yMin
                    if (b.xMax > maxX) maxX = b.xMax
                    if (b.yMax > maxY) maxY = b.yMax
                }
            }
            if (!minX.isFinite()) {
                minX = 0f; minY = 0f
                maxX = surfaceSize.width.toFloat(); maxY = surfaceSize.height.toFloat()
            }
            val pad = 48f
            val cropLeft = (minX - pad).coerceAtLeast(0f)
            val cropTop = (minY - pad).coerceAtLeast(0f)
            val cropRight = (maxX + pad).coerceAtMost(surfaceSize.width.toFloat())
            val cropBottom = (maxY + pad).coerceAtMost(surfaceSize.height.toFloat())
            val cropW = (cropRight - cropLeft).coerceAtLeast(64f)
            val cropH = (cropBottom - cropTop).coerceAtLeast(64f)
            val maxSide = 768f
            val scale = minOf(1.5f, maxSide / maxOf(cropW, cropH))
            val outW = (cropW * scale).toInt().coerceAtLeast(64)
            val outH = (cropH * scale).toInt().coerceAtLeast(64)

            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            // High-contrast dark ink on white paper dramatically improves vision handwriting accuracy.
            canvas.drawColor(android.graphics.Color.WHITE)
            val transform = AndroidMatrix().apply {
                postTranslate(-cropLeft, -cropTop)
                postScale(scale, scale)
            }
            strokes.forEach { stroke ->
                val darkBrush = Brush.createWithColorIntArgb(
                    family = stroke.brush.family,
                    colorIntArgb = android.graphics.Color.rgb(18, 18, 22),
                    size = maxOf(stroke.brush.size, 8f),
                    epsilon = stroke.brush.epsilon,
                )
                val darkStroke = Stroke(brush = darkBrush, inputs = stroke.inputs)
                canvas.withSave {
                    strokeRenderer.draw(canvas, darkStroke, transform)
                }
            }
            bmp
        }
    }

    SideEffect {
        onRegisterExportBitmap(renderCurrentBitmap)
    }

    val currentBrush: Brush? = remember(activeTool, activeColor, strokeSize) {
        if (activeTool == InkTool.ERASER) {
            null
        } else {
            val safeSize = strokeSize.coerceAtLeast(1.5f)
            val epsilon = (safeSize * 0.08f).coerceIn(0.05f, safeSize * 0.5f)
            val family = when (activeTool) {
                InkTool.PEN -> StockBrushes.pressurePen()
                InkTool.PENCIL -> StockBrushes.marker()
                InkTool.MARKER -> StockBrushes.marker()
                InkTool.HIGHLIGHTER -> StockBrushes.highlighter(selfOverlap = SelfOverlap.DISCARD)
                InkTool.DASHED -> StockBrushes.dashedLine()
                InkTool.ERASER -> StockBrushes.marker()
            }
            val effectiveColor = when (activeTool) {
                InkTool.PENCIL -> activeColor.copy(alpha = 0.72f)
                InkTool.HIGHLIGHTER -> activeColor.copy(alpha = 0.36f)
                else -> activeColor
            }
            Brush.createWithColorIntArgb(
                family = family,
                colorIntArgb = effectiveColor.toArgb(),
                size = safeSize,
                epsilon = epsilon,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .onSizeChanged { surfaceSize = it },
    ) {
        // Optional subtle paper guides (Blank / Dots / Grid) + dry ink strokes
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPaperPattern(paper, palette.hairline)
            val nativeCanvas = drawContext.canvas.nativeCanvas
            strokes.forEach { stroke ->
                nativeCanvas.withSave {
                    strokeRenderer.draw(nativeCanvas, stroke, identityAndroidMatrix)
                }
            }
        }

        // Wet-ink surface (removed during eraser mode so pointer gestures never collide!)
        if (activeTool != InkTool.ERASER && currentBrush != null) {
            InProgressStrokes(
                defaultBrush = currentBrush,
                nextBrush = { currentBrush },
                pointerEventToWorldTransform = identityComposeMatrix,
                strokeToWorldTransform = identityComposeMatrix,
                textureBitmapStore = textureStore,
                onStrokesFinished = { finished ->
                    strokes.addAll(finished)
                    redoStack.clear()
                },
            )
        } else {
            // Geometry-based stroke eraser responding to BOTH stylus and finger drag
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(strokeSize) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val p2 = change.position
                            val p1 = p2 - dragAmount
                            val segment = ImmutableSegment(
                                ImmutableVec(p1.x, p1.y),
                                ImmutableVec(p2.x, p2.y),
                            )
                            val radius = (strokeSize * 0.8f).coerceAtLeast(16f)
                            strokes.removeAll { stroke ->
                                strokeIntersectsSegment(stroke, segment, radius)
                            }
                        }
                    },
            )
        }

        // Floating Pencil / Stylus variation picker (opened via top-right brush button)
        AnimatedVisibility(
            visible = brushPickerVisible,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 64.dp, end = 14.dp),
        ) {
            BrushVariationPanel(
                activeTool = activeTool,
                activeColor = activeColor,
                strokeSize = strokeSize,
                canUndo = strokes.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onSelectSize = onSelectSize,
                onUndo = {
                    if (strokes.isNotEmpty()) {
                        redoStack.add(strokes.removeAt(strokes.lastIndex))
                    }
                },
                onRedo = {
                    if (redoStack.isNotEmpty()) {
                        strokes.add(redoStack.removeAt(redoStack.lastIndex))
                    }
                },
            )
        }

        // Minimal floating "Solve" pill appears only after drawing, keeping empty Canvas completely blank
        AnimatedVisibility(
            visible = strokes.isNotEmpty() && !brushPickerVisible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 22.dp),
        ) {
            TactileButton(
                tone = TactileTone.OPERATOR,
                onClick = { onSolveInk(renderCurrentBitmap()) },
                shape = RoundedCornerShape(999.dp),
                elevation = 10.dp,
                modifier = Modifier.height(48.dp),
                contentDescription = "Confirm and solve drawn problem",
            ) { tint ->
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Solve", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPaperPattern(
    paper: CanvasPaper,
    lineColor: Color,
) {
    when (paper) {
        CanvasPaper.BLANK -> Unit
        CanvasPaper.DOT -> {
            val step = 32.dp.toPx()
            var x = step
            while (x < size.width) {
                var y = step
                while (y < size.height) {
                    drawCircle(lineColor, radius = 1.6f, center = Offset(x, y))
                    y += step
                }
                x += step
            }
        }
        CanvasPaper.GRID -> {
            val step = 32.dp.toPx()
            var x = step
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8f)
                y += step
            }
        }
    }
}

private fun strokeIntersectsSegment(stroke: Stroke, seg: ImmutableSegment, radius: Float): Boolean {
    val box = stroke.shape.computeBoundingBox() ?: return false
    val minX = minOf(seg.start.x, seg.end.x) - radius
    val maxX = maxOf(seg.start.x, seg.end.x) + radius
    val minY = minOf(seg.start.y, seg.end.y) - radius
    val maxY = maxOf(seg.start.y, seg.end.y) + radius
    return !(box.xMax < minX || box.xMin > maxX || box.yMax < minY || box.yMin > maxY)
}

@Composable
private fun BrushVariationPanel(
    activeTool: InkTool,
    activeColor: Color,
    strokeSize: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (InkTool) -> Unit,
    onSelectColor: (Color) -> Unit,
    onSelectSize: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val inkSwatches = remember(palette.isDark) {
        listOf(
            if (palette.isDark) Color(0xFFF5F5F7) else Color(0xFF1C1C1E),
            Color(0xFFFF9F0A),
            Color(0xFF0A84FF),
            Color(0xFF30D158),
            Color(0xFFFF453A),
            Color(0xFFFFD60A),
        )
    }

    Column(
        modifier = Modifier
            .width(276.dp)
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(palette.elevatedSheet.copy(alpha = 0.96f))
            .border(0.8.dp, palette.specularTop, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pen & Stylus", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            Row {
                IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Tool variation grid (Finger & Stylus supported on every tool)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InkTool.entries.chunked(3).forEach { rowTools ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowTools.forEach { tool ->
                        val selected = tool == activeTool
                        val icon = when (tool) {
                            InkTool.PEN -> Icons.Rounded.ModeEdit
                            InkTool.PENCIL -> Icons.Rounded.Edit
                            InkTool.MARKER -> Icons.Rounded.Create
                            InkTool.HIGHLIGHTER -> Icons.Rounded.BorderColor
                            InkTool.DASHED -> Icons.Rounded.HorizontalRule
                            InkTool.ERASER -> Icons.Rounded.AutoFixNormal
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.accentSoft else palette.cardSurface)
                                .border(
                                    0.9.dp,
                                    if (selected) palette.accent else palette.hairline,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectTool(tool) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(icon, contentDescription = tool.label, tint = if (selected) palette.accent else palette.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.height(3.dp))
                            Text(tool.label.substringBefore(' '), fontSize = 10.sp, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        // Stroke thickness slider
        Column {
            Text(
                text = if (activeTool == InkTool.ERASER) "Eraser radius: ${strokeSize.toInt()} px" else "Stroke size: ${"%.1f".format(strokeSize)} px",
                fontSize = 11.sp,
                color = palette.textSecondary,
            )
            Slider(
                value = strokeSize,
                onValueChange = onSelectSize,
                valueRange = if (activeTool == InkTool.HIGHLIGHTER) 12f..44f else 2f..32f,
                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent),
            )
        }

        // Color swatches
        if (activeTool != InkTool.ERASER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                inkSwatches.forEach { swatch ->
                    val selected = swatch == activeColor
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 0.8.dp,
                                color = if (selected) palette.accent else palette.hairline,
                                shape = CircleShape,
                            )
                            .clickable { onSelectColor(swatch) },
                    )
                }
            }
        }

        Text(
            text = "Works with both finger & stylus.",
            fontSize = 10.sp,
            color = palette.textSecondary,
        )
    }
}
