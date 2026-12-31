package com.cal.solve.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ModeEdit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import androidx.ink.strokes.StrokeInput
import com.cal.solve.math.model.StepCategory
import com.cal.solve.math.model.VerificationStatus
import com.cal.solve.ui.icons.MathEmblemIcon
import com.cal.solve.ui.state.CanvasEntryStatus
import com.cal.solve.ui.state.CanvasPaper
import com.cal.solve.ui.state.CanvasSolutionEntry
import com.cal.solve.ui.state.InkTool
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone
import java.util.UUID
import kotlin.math.roundToInt

private data class InkRenderPayload(
    val bitmap: Bitmap,
    val leftPx: Float,
    val topPx: Float,
    val rightPx: Float,
    val bottomPx: Float,
)

/**
 * Full-screen blank Canvas mode powered by Jetpack Ink 1.0.0 (`androidx.ink`):
 * - Accepts BOTH stylus AND finger touches identically as smooth low-latency ink.
 * - Detects and renders answers + verification + optional steps directly inline on the sheet
 *   (no Confirm modal sheet and no switching back to Classic mode).
 * - Voice problems generated while on Canvas also render directly on the Canvas sheet with
 *   a writing-style reveal and verification status.
 */
@Composable
fun CanvasScreen(
    activeTool: InkTool,
    activeColor: Color,
    strokeSize: Float,
    paper: CanvasPaper,
    brushPickerVisible: Boolean,
    clearSignal: Int,
    canvasEntries: List<CanvasSolutionEntry>,
    globalStepByStepEnabled: Boolean,
    modeSwitcherExpanded: Boolean,
    onModeSwitcherBoundsChanged: (Rect) -> Unit,
    onOpenModeSwitcher: () -> Unit,
    onSelectTool: (InkTool) -> Unit,
    onSelectColor: (Color) -> Unit,
    onSelectSize: (Float) -> Unit,
    onDismissBrushPicker: () -> Unit,
    onRegisterExportBitmap: ((() -> Bitmap?) -> Unit),
    onSolveInkGroup: (
        entryId: String,
        bitmap: Bitmap?,
        leftPx: Float,
        topPx: Float,
        rightPx: Float,
        bottomPx: Float,
    ) -> Unit,
    onEditEntry: (String) -> Unit,
    onRetryEntry: (String) -> Unit,
    onToggleEntrySteps: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onRemoveEntriesByIds: (Set<String>) -> Unit,
    onClearEntries: () -> Unit,
    onOpenAiPack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCalSolvePalette.current
    val density = LocalDensity.current
    val textureStore = remember { TextureBitmapStore { null } }
    val strokeRenderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }
    val identityComposeMatrix = remember { Matrix() }
    val identityAndroidMatrix = remember { AndroidMatrix() }

    val strokes = remember { mutableStateListOf<Stroke>() }
    val redoStack = remember { mutableStateListOf<Stroke>() }
    val strokeEntryIds = remember { mutableStateMapOf<Stroke, String>() }
    var lastClearSeen by remember { mutableStateOf(clearSignal) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }

    if (clearSignal != lastClearSeen) {
        lastClearSeen = clearSignal
        strokes.clear()
        redoStack.clear()
        strokeEntryIds.clear()
        onClearEntries()
    }

    val renderCurrentBitmap: () -> Bitmap? = {
        renderStrokesToBitmap(strokes, maxSide = 768f)?.bitmap
    }

    SideEffect {
        onRegisterExportBitmap(renderCurrentBitmap)
    }

    val unsolvedStrokes = strokes.filter { it !in strokeEntryIds }
    val inkEntries = canvasEntries.filter { !it.isVoiceGenerated }
    val voiceEntries = canvasEntries.filter { it.isVoiceGenerated }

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
                            val removed = strokes.filter { strokeIntersectsSegment(it, segment, radius) }
                            if (removed.isNotEmpty()) {
                                strokes.removeAll(removed)
                                val affectedIds = removed.mapNotNull { strokeEntryIds.remove(it) }.toSet()
                                val orphanedIds = affectedIds.filter { id -> strokeEntryIds.values.none { it == id } }.toSet()
                                if (orphanedIds.isNotEmpty()) onRemoveEntriesByIds(orphanedIds)
                            }
                        }
                    },
            )
        }

        // Inline ink-anchored solutions directly on the Canvas sheet (right below or beside the written equation)
        val topSafePx = with(density) { 68.dp.toPx() }
        val bottomSafePx = with(density) { 104.dp.toPx() }
        val edgePadPx = with(density) { 16.dp.toPx() }
        val maxInkBlockWidthPx = with(density) { 336.dp.toPx() }

        inkEntries.forEach { entry ->
            val maxW = (surfaceSize.width - edgePadPx * 2f).coerceAtLeast(160f)
            val blockW = minOf(maxInkBlockWidthPx, maxW)
            val showSteps = entry.showStepsOverride ?: globalStepByStepEnabled
            val availableRight = surfaceSize.width - entry.anchorRightPx - edgePadPx
            val placeRight = !showSteps &&
                entry.status == CanvasEntryStatus.SOLVED &&
                availableRight >= with(density) { 168.dp.toPx() }

            val xPx = if (surfaceSize.width > 0) {
                val targetX = if (placeRight) entry.anchorRightPx + with(density) { 12.dp.toPx() } else entry.anchorLeftPx
                targetX.coerceIn(edgePadPx, (surfaceSize.width - minOf(blockW, with(density) { 210.dp.toPx() }) - edgePadPx).coerceAtLeast(edgePadPx))
            } else {
                edgePadPx
            }
            val yPx = if (surfaceSize.height > 0) {
                val targetY = if (placeRight) {
                    (entry.anchorTopPx + entry.anchorBottomPx) / 2f - with(density) { 28.dp.toPx() }
                } else {
                    entry.anchorBottomPx + with(density) { 10.dp.toPx() }
                }
                targetY.coerceIn(topSafePx, (surfaceSize.height - bottomSafePx).coerceAtLeast(topSafePx))
            } else {
                topSafePx
            }

            InlineCanvasSolutionBlock(
                entry = entry,
                globalStepByStepEnabled = globalStepByStepEnabled,
                onEdit = { onEditEntry(entry.id) },
                onRetry = { onRetryEntry(entry.id) },
                onToggleSteps = { onToggleEntrySteps(entry.id) },
                onRemove = {
                    val linked = strokeEntryIds.entries.filter { it.value == entry.id }.map { it.key }
                    linked.forEach { strokeEntryIds.remove(it) }
                    onRemoveEntry(entry.id)
                },
                onOpenAiPack = onOpenAiPack,
                modifier = Modifier
                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                    .widthIn(max = if (placeRight) with(density) { availableRight.toDp() } else 336.dp),
            )
        }

        // Voice-generated math entries written straight onto the Canvas sheet (never switches back to Classic!)
        if (voiceEntries.isNotEmpty()) {
            val lowestInkBottom = inkEntries.maxOfOrNull { it.anchorBottomPx } ?: 0f
            val voiceStartTopDp = if (lowestInkBottom > 0f && lowestInkBottom < surfaceSize.height * 0.55f) {
                with(density) { (lowestInkBottom + 108.dp.toPx()).toDp() }
            } else {
                76.dp
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, end = 18.dp, top = voiceStartTopDp, bottom = 86.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                voiceEntries.forEach { entry ->
                    InlineCanvasSolutionBlock(
                        entry = entry,
                        globalStepByStepEnabled = globalStepByStepEnabled,
                        onEdit = { onEditEntry(entry.id) },
                        onRetry = { onRetryEntry(entry.id) },
                        onToggleSteps = { onToggleEntrySteps(entry.id) },
                        onRemove = { onRemoveEntry(entry.id) },
                        onOpenAiPack = onOpenAiPack,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Tap anywhere outside the Pen & Stylus panel to close it without drawing a stray mark
        if (brushPickerVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { onDismissBrushPicker() }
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
                        val removed = strokes.removeAt(strokes.lastIndex)
                        redoStack.add(removed)
                        val affectedId = strokeEntryIds.remove(removed)
                        if (affectedId != null && strokeEntryIds.values.none { it == affectedId }) {
                            onRemoveEntriesByIds(setOf(affectedId))
                        }
                    }
                },
                onRedo = {
                    if (redoStack.isNotEmpty()) {
                        strokes.add(redoStack.removeAt(redoStack.lastIndex))
                    }
                },
            )
        }

        // Compact floating circular mode switcher at bottom-left (morphs into tight Classic / Scientific / Canvas rectangle)
        if (!brushPickerVisible) {
            TactileButton(
                tone = TactileTone.GLASS_ICON,
                onClick = onOpenModeSwitcher,
                shape = CircleShape,
                elevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 22.dp)
                    .size(48.dp)
                    .alpha(if (modeSwitcherExpanded) 0f else 1f)
                    .onGloballyPositioned { coords ->
                        onModeSwitcherBoundsChanged(coords.boundsInWindow())
                    },
                contentDescription = "Switch mode: Classic, Scientific, or Canvas",
            ) { _ ->
                MathEmblemIcon(
                    tint = palette.textPrimary,
                    accent = palette.accent,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Minimal floating "Solve" pill appears only when there are unsolved strokes
        AnimatedVisibility(
            visible = unsolvedStrokes.isNotEmpty() && !brushPickerVisible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 22.dp),
        ) {
            TactileButton(
                tone = TactileTone.OPERATOR,
                onClick = {
                    val toSolve = strokes.filter { it !in strokeEntryIds }
                    val payload = renderStrokesToBitmap(toSolve, maxSide = 512f)
                    if (payload != null) {
                        val entryId = UUID.randomUUID().toString()
                        toSolve.forEach { strokeEntryIds[it] = entryId }
                        onSolveInkGroup(
                            entryId,
                            payload.bitmap,
                            payload.leftPx,
                            payload.topPx,
                            payload.rightPx,
                            payload.bottomPx,
                        )
                    }
                },
                shape = RoundedCornerShape(999.dp),
                elevation = 10.dp,
                modifier = Modifier.height(48.dp),
                contentDescription = "Detect and solve handwritten equation inline",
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

@Composable
private fun InlineCanvasSolutionBlock(
    entry: CanvasSolutionEntry,
    globalStepByStepEnabled: Boolean,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onToggleSteps: () -> Unit,
    onRemove: () -> Unit,
    onOpenAiPack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCalSolvePalette.current
    val showSteps = entry.showStepsOverride ?: globalStepByStepEnabled

    // Writing-style reveal animation (left-to-right clip wipe) when a solution appears on Canvas.
    val revealProgress = remember(entry.id, entry.status) {
        Animatable(if (entry.status == CanvasEntryStatus.SOLVED) 0f else 1f)
    }
    LaunchedEffect(entry.id, entry.status) {
        if (entry.status == CanvasEntryStatus.SOLVED) {
            revealProgress.snapTo(0f)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = if (entry.isVoiceGenerated) 620 else 380, easing = FastOutSlowInEasing),
            )
        }
    }

    when (entry.status) {
        CanvasEntryStatus.PARSING -> {
            Row(
                modifier = modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.elevatedSheet.copy(alpha = 0.88f))
                    .border(0.8.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Reading offline…",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accent,
                )
            }
        }

        CanvasEntryStatus.ERROR -> {
            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.elevatedSheet.copy(alpha = 0.90f))
                    .border(0.8.dp, palette.danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(14.dp))
                    Text(
                        text = entry.errorMessage ?: "Could not solve",
                        fontSize = 12.sp,
                        color = palette.danger,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (!entry.rawTranscriptOrText.isNullOrBlank()) {
                    Text(
                        text = "Heard/read: ${entry.rawTranscriptOrText}",
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (entry.needsAiPack) {
                        InlineTinyAction("Get AI Pack", palette.accent, onOpenAiPack)
                    } else {
                        InlineTinyAction("Retry", palette.accent, onRetry)
                    }
                    InlineTinyAction("Edit", palette.textPrimary, onEdit)
                    InlineTinyAction("Dismiss", palette.textSecondary, onRemove)
                }
            }
        }

        CanvasEntryStatus.SOLVED -> {
            val result = entry.result ?: return
            val verification = result.verification
            val (badgeColor, badgeLabel) = when (verification.status) {
                VerificationStatus.VERIFIED -> palette.success to "Verified"
                VerificationStatus.APPROXIMATE_CHECK_PASSED -> palette.accent to "Approx"
                VerificationStatus.MISMATCH -> palette.danger to "Check"
                VerificationStatus.SKIPPED -> palette.textSecondary to ""
            }
            val mathSteps = remember(result) {
                result.steps.filter { it.category != StepCategory.VERIFY }.ifEmpty { result.steps }
            }

            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.background.copy(alpha = 0.82f))
                    .border(
                        width = 0.75.dp,
                        color = palette.hairline,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Subtle transcript provenance for voice-generated problems so accuracy is transparent
                if (entry.isVoiceGenerated) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                        Text(
                            text = entry.rawTranscriptOrText?.takeIf { it.isNotBlank() }?.let { "\"$it\"" } ?: "Spoken problem",
                            fontSize = 11.sp,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                // Written-style equation + answer reveal directly on the Canvas sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .drawWithContent {
                            clipRect(right = size.width * revealProgress.value) {
                                this@drawWithContent.drawContent()
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (showSteps && mathSteps.isNotEmpty()) {
                        mathSteps.forEachIndexed { idx, step ->
                            val isLast = idx == mathSteps.lastIndex
                            val stepText = formatMathForCanvas(step.expressionPlain)
                            Text(
                                text = if (isLast && !stepText.contains("=")) "= $stepText" else stepText,
                                fontFamily = FontFamily.Serif,
                                fontStyle = if (!isLast && step.expressionPlain.any { it.isLetter() }) FontStyle.Italic else FontStyle.Normal,
                                fontSize = if (isLast) 28.sp else 17.sp,
                                fontWeight = if (isLast) FontWeight.Medium else FontWeight.Light,
                                color = if (isLast) palette.accent else palette.textSecondary,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Text(
                            text = formatMathForCanvas(result.inputText),
                            color = if (entry.isVoiceGenerated) palette.textPrimary else palette.textSecondary,
                            fontFamily = FontFamily.Serif,
                            fontStyle = if (result.inputText.any { it.isLetter() }) FontStyle.Italic else FontStyle.Normal,
                            fontSize = if (entry.isVoiceGenerated) 23.sp else 16.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                        )
                        Text(
                            text = "= ${formatMathForCanvas(result.finalAnswerPlain)}",
                            color = palette.accent,
                            fontFamily = FontFamily.Serif,
                            fontSize = if (entry.isVoiceGenerated) 30.sp else 26.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }

                // Honest verification status + subtle compact inline controls (Steps / Edit / Dismiss)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (badgeLabel.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (verification.status == VerificationStatus.MISMATCH) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(badgeLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = badgeColor)
                        }
                    }
                    if (mathSteps.isNotEmpty()) {
                        InlineTinyAction(
                            label = if (showSteps) "Hide steps" else "Steps",
                            color = if (showSteps) palette.accent else palette.textSecondary,
                            onClick = onToggleSteps,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit expression",
                        tint = palette.textSecondary.copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onEdit),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove solution",
                        tint = palette.textSecondary.copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onRemove),
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineTinyAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

private fun formatMathForCanvas(plain: String): String = plain
    .replace('*', '×')
    .replace(" / ", " ÷ ")
    .replace(" - ", " − ")
    .replace("pi", "π")
    .replace("sqrt(", "√(")

private fun renderStrokesToBitmap(
    strokes: List<Stroke>,
    maxSide: Float,
): InkRenderPayload? {
    if (strokes.isEmpty()) return null
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var maxBrush = 8f
    val reusable = StrokeInput()
    strokes.forEach { stroke ->
        val batch = stroke.inputs
        if (stroke.brush.size > maxBrush) maxBrush = stroke.brush.size
        for (i in 0 until batch.size) {
            batch.populate(i, reusable)
            val x = reusable.x
            val y = reusable.y
            if (x.isFinite() && y.isFinite()) {
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
            }
        }
    }
    if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
        return null
    }

    val pad = maxOf(36f, maxBrush * 2.5f)
    val cropW = (maxX - minX + pad * 2f).coerceAtLeast(1f)
    val cropH = (maxY - minY + pad * 2f).coerceAtLeast(1f)
    val scale = minOf(2.0f, maxSide / maxOf(cropW, cropH))
    val outW = (cropW * scale).toInt().coerceAtLeast(128)
    val outH = (cropH * scale).toInt().coerceAtLeast(128)
    val offsetX = (outW - (maxX - minX) * scale) / 2f
    val offsetY = (outH - (maxY - minY) * scale) / 2f

    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)

    val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(17, 17, 20)
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    val dotPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(17, 17, 20)
        style = AndroidPaint.Style.FILL
    }

    strokes.forEach { stroke ->
        val batch = stroke.inputs
        if (batch.isEmpty()) return@forEach
        val widthPx = (stroke.brush.size * scale).coerceIn(8f, 20f)
        strokePaint.strokeWidth = widthPx

        batch.populate(0, reusable)
        val firstX = (reusable.x - minX) * scale + offsetX
        val firstY = (reusable.y - minY) * scale + offsetY
        if (batch.size == 1) {
            canvas.drawCircle(firstX, firstY, widthPx / 2f, dotPaint)
        } else {
            val path = AndroidPath()
            path.moveTo(firstX, firstY)
            var prevX = firstX
            var prevY = firstY
            for (i in 1 until batch.size) {
                batch.populate(i, reusable)
                val cx = (reusable.x - minX) * scale + offsetX
                val cy = (reusable.y - minY) * scale + offsetY
                if (!cx.isFinite() || !cy.isFinite()) continue
                val midX = (prevX + cx) * 0.5f
                val midY = (prevY + cy) * 0.5f
                path.quadTo(prevX, prevY, midX, midY)
                prevX = cx
                prevY = cy
            }
            path.lineTo(prevX, prevY)
            canvas.drawPath(path, strokePaint)
        }
    }
    return InkRenderPayload(
        bitmap = bmp,
        leftPx = minX,
        topPx = minY,
        rightPx = maxX,
        bottomPx = maxY,
    )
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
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
