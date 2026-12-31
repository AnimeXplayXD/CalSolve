package com.cal.solve.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.contracts.AngleMode
import com.cal.solve.contracts.TogglePreferences
import com.cal.solve.ui.icons.MathEmblemIcon
import com.cal.solve.ui.state.CalSolveUiState
import com.cal.solve.ui.state.KeypadMode
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

@Composable
fun KeypadCalculatorContent(
    state: CalSolveUiState,
    preferences: TogglePreferences,
    onToken: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleSign: () -> Unit,
    onEvaluate: () -> Unit,
    onOpenModeSwitcher: () -> Unit,
    onModeSwitcherBoundsChanged: (Rect) -> Unit,
    onToggleStepByStep: () -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleSecondFn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showSteps = preferences.stepByStepEnabled && state.lastResult != null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        val isWideAdaptive = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 580.dp
        val sciKeyHeightWide = if (maxHeight < 620.dp) 42.dp else 52.dp
        val classicKeyHeight: Dp? = when {
            isWideAdaptive -> if (state.keypadMode == KeypadMode.SCIENTIFIC) 52.dp else 64.dp
            isCompactHeight -> 48.dp
            else -> null
        }

        if (isWideAdaptive) {
            // Android 17 (API 37) large-screen adaptive two-pane layout (tablets, foldables, desktop windowing)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (showSteps) {
                        state.lastResult?.let { result ->
                            StepSheetRenderer(
                                result = result,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    ReadoutPanel(
                        state = state,
                        preferences = preferences,
                        showingInlineSteps = showSteps,
                        onToggleStepByStep = onToggleStepByStep,
                    )
                }

                Box(
                    modifier = Modifier
                        .widthIn(min = 320.dp, max = 460.dp)
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    KeypadSwitchContainer(
                        state = state,
                        preferences = preferences,
                        classicKeyHeight = classicKeyHeight,
                        sciKeyHeight = sciKeyHeightWide,
                        onToken = onToken,
                        onBackspace = onBackspace,
                        onClear = onClear,
                        onToggleSign = onToggleSign,
                        onEvaluate = onEvaluate,
                        onOpenModeSwitcher = onOpenModeSwitcher,
                        onModeSwitcherBoundsChanged = onModeSwitcherBoundsChanged,
                        onToggleAngleMode = onToggleAngleMode,
                        onToggleSecondFn = onToggleSecondFn,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Bottom,
            ) {
                // Inline expanding bare math steps directly inside the readout area (no card box)
                AnimatedVisibility(
                    visible = showSteps,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                    modifier = Modifier.weight(1f, fill = showSteps),
                ) {
                    state.lastResult?.let { result ->
                        StepSheetRenderer(
                            result = result,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                        )
                    }
                }

                if (!showSteps) {
                    Spacer(Modifier.weight(1f))
                }

                ReadoutPanel(
                    state = state,
                    preferences = preferences,
                    showingInlineSteps = showSteps,
                    onToggleStepByStep = onToggleStepByStep,
                )

                Spacer(Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                KeypadSwitchContainer(
                    state = state,
                    preferences = preferences,
                    classicKeyHeight = classicKeyHeight,
                    sciKeyHeight = if (isCompactHeight) 38.dp else 48.dp,
                    onToken = onToken,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    onToggleSign = onToggleSign,
                    onEvaluate = onEvaluate,
                    onOpenModeSwitcher = onOpenModeSwitcher,
                    onModeSwitcherBoundsChanged = onModeSwitcherBoundsChanged,
                    onToggleAngleMode = onToggleAngleMode,
                    onToggleSecondFn = onToggleSecondFn,
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ReadoutPanel(
    state: CalSolveUiState,
    preferences: TogglePreferences,
    showingInlineSteps: Boolean,
    onToggleStepByStep: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.End,
    ) {
        if (!showingInlineSteps) {
            val exprScroll = rememberScrollState()
            Text(
                text = state.expression.ifEmpty { "0" },
                color = if (state.expression.isEmpty()) palette.textSecondary.copy(alpha = 0.45f) else palette.textPrimary,
                fontSize = when {
                    state.expression.length > 22 -> 28.sp
                    state.expression.length > 14 -> 38.sp
                    else -> 54.sp
                },
                fontWeight = FontWeight.Light,
                maxLines = 1,
                modifier = Modifier.horizontalScroll(exprScroll),
            )
            Spacer(Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Dedicated compact Step-by-Step pill toggle (default OFF — Apple Math Notes feel!)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (preferences.stepByStepEnabled) palette.accentSoft else palette.cardSurface)
                    .border(
                        0.8.dp,
                        if (preferences.stepByStepEnabled) palette.accent.copy(alpha = 0.7f) else palette.hairline,
                        RoundedCornerShape(999.dp),
                    )
                    .clickable { onToggleStepByStep() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (preferences.stepByStepEnabled) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (preferences.stepByStepEnabled) "Steps ON" else "Steps OFF",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (preferences.stepByStepEnabled) palette.accent else palette.textSecondary,
                )
            }

            // Live preview answer or concise error (answer hidden when already displayed as last bare step line)
            when {
                state.errorMessage != null -> Text(
                    text = state.errorMessage,
                    color = palette.danger,
                    fontSize = 13.sp,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                !showingInlineSteps && state.previewResult != null -> Text(
                    text = "= ${state.previewResult}",
                    color = palette.textSecondary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun KeypadSwitchContainer(
    state: CalSolveUiState,
    preferences: TogglePreferences,
    classicKeyHeight: Dp?,
    sciKeyHeight: Dp,
    onToken: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleSign: () -> Unit,
    onEvaluate: () -> Unit,
    onOpenModeSwitcher: () -> Unit,
    onModeSwitcherBoundsChanged: (Rect) -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleSecondFn: () -> Unit,
) {
    // Animated shift between Classic keypad and expanded Scientific keypad
    AnimatedContent(
        targetState = state.keypadMode == KeypadMode.SCIENTIFIC,
        transitionSpec = { (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically()) },
        label = "keypadTransition",
    ) { isScientific ->
        if (isScientific) {
            ScientificPad(
                secondFn = state.secondFnActive,
                angleMode = preferences.angleMode,
                keyHeight = sciKeyHeight,
                modeSwitcherExpanded = state.modeSwitcherOpen,
                onToken = onToken,
                onBackspace = onBackspace,
                onClear = onClear,
                onToggleSign = onToggleSign,
                onEvaluate = onEvaluate,
                onOpenModeSwitcher = onOpenModeSwitcher,
                onModeSwitcherBoundsChanged = onModeSwitcherBoundsChanged,
                onToggleAngleMode = onToggleAngleMode,
                onToggleSecondFn = onToggleSecondFn,
            )
        } else {
            ClassicPad(
                keyHeight = classicKeyHeight,
                modeSwitcherExpanded = state.modeSwitcherOpen,
                onToken = onToken,
                onBackspace = onBackspace,
                onClear = onClear,
                onToggleSign = onToggleSign,
                onEvaluate = onEvaluate,
                onOpenModeSwitcher = onOpenModeSwitcher,
                onModeSwitcherBoundsChanged = onModeSwitcherBoundsChanged,
            )
        }
    }
}

@Composable
private fun ClassicPad(
    keyHeight: Dp?,
    modeSwitcherExpanded: Boolean,
    onToken: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleSign: () -> Unit,
    onEvaluate: () -> Unit,
    onOpenModeSwitcher: () -> Unit,
    onModeSwitcherBoundsChanged: (Rect) -> Unit,
) {
    val gap = if (keyHeight != null && keyHeight < 56.dp) 8.dp else 12.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        // Row 1: AC, Backspace, %, ÷
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CalcKey("AC", TactileTone.UTILITY, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 22.sp, onClick = onClear)
            TactileButton(
                tone = TactileTone.UTILITY,
                onClick = onBackspace,
                modifier = if (keyHeight != null) Modifier.weight(1f).height(keyHeight) else Modifier.weight(1f).aspectRatio(1f),
                contentDescription = "Backspace",
            ) { tint ->
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = tint, modifier = Modifier.size(24.dp))
            }
            CalcKey("%", TactileTone.UTILITY, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 26.sp) { onToken("%") }
            CalcKey("÷", TactileTone.OPERATOR, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 32.sp) { onToken("/") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CalcKey("7", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("7") }
            CalcKey("8", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("8") }
            CalcKey("9", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("9") }
            CalcKey("×", TactileTone.OPERATOR, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 30.sp) { onToken("*") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CalcKey("4", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("4") }
            CalcKey("5", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("5") }
            CalcKey("6", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("6") }
            CalcKey("−", TactileTone.OPERATOR, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 32.sp) { onToken("-") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CalcKey("1", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("1") }
            CalcKey("2", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("2") }
            CalcKey("3", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("3") }
            CalcKey("+", TactileTone.OPERATOR, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 32.sp) { onToken("+") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            ModeSwitcherKey(
                modifier = Modifier.weight(1f),
                aspect = if (keyHeight == null) 1f else null,
                height = keyHeight,
                hiddenDuringMorph = modeSwitcherExpanded,
                onBoundsChanged = onModeSwitcherBoundsChanged,
                onClick = onOpenModeSwitcher,
            )
            CalcKey("0", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight) { onToken("0") }
            CalcKey(".", TactileTone.DIGIT, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 30.sp) { onToken(".") }
            CalcKey("=", TactileTone.OPERATOR, Modifier.weight(1f), keyHeight = keyHeight, fontSize = 32.sp, onClick = onEvaluate)
        }
    }
}

@Composable
private fun ScientificPad(
    secondFn: Boolean,
    angleMode: AngleMode,
    keyHeight: Dp,
    modeSwitcherExpanded: Boolean,
    onToken: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleSign: () -> Unit,
    onEvaluate: () -> Unit,
    onOpenModeSwitcher: () -> Unit,
    onModeSwitcherBoundsChanged: (Rect) -> Unit,
    onToggleAngleMode: () -> Unit,
    onToggleSecondFn: () -> Unit,
) {
    val gap = if (keyHeight < 44.dp) 6.dp else 8.dp
    val h = keyHeight
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        // Scientific expansion rows shifted cleanly above the classic keys
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            SciKey(if (secondFn) "2nd*" else "2nd", Modifier.weight(1f), h, active = secondFn, onClick = onToggleSecondFn)
            SciKey(angleMode.name, Modifier.weight(1f), h, onClick = onToggleAngleMode)
            SciKey("(", Modifier.weight(1f), h) { onToken("(") }
            SciKey(")", Modifier.weight(1f), h) { onToken(")") }
            SciKey("x", Modifier.weight(1f), h) { onToken("x") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            SciKey(if (secondFn) "asin" else "sin", Modifier.weight(1f), h) { onToken(if (secondFn) "asin(" else "sin(") }
            SciKey(if (secondFn) "acos" else "cos", Modifier.weight(1f), h) { onToken(if (secondFn) "acos(" else "cos(") }
            SciKey(if (secondFn) "atan" else "tan", Modifier.weight(1f), h) { onToken(if (secondFn) "atan(" else "tan(") }
            SciKey(if (secondFn) "e^x" else "ln", Modifier.weight(1f), h) { onToken(if (secondFn) "exp(" else "ln(") }
            SciKey(if (secondFn) "10^x" else "log", Modifier.weight(1f), h) { onToken(if (secondFn) "10^(" else "log(") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            SciKey(if (secondFn) "x²" else "√", Modifier.weight(1f), h) { onToken(if (secondFn) "^2" else "sqrt(") }
            SciKey("xʸ", Modifier.weight(1f), h) { onToken("^") }
            SciKey("π", Modifier.weight(1f), h) { onToken("pi") }
            SciKey("d/dx", Modifier.weight(1f), h) { onToken("d/dx(") }
            SciKey("∫", Modifier.weight(1f), h) { onToken("int(") }
        }
        // Compact classic rows below (5 columns for comfortable ergonomic reach)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CompactKey("AC", TactileTone.UTILITY, Modifier.weight(1f), h, 16.sp, onClear)
            TactileButton(
                tone = TactileTone.UTILITY,
                onClick = onBackspace,
                modifier = Modifier.weight(1f).height(h),
                contentDescription = "Backspace",
            ) { tint ->
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = tint, modifier = Modifier.size(19.dp))
            }
            CompactKey("±", TactileTone.UTILITY, Modifier.weight(1f), h, 19.sp, onToggleSign)
            CompactKey("%", TactileTone.UTILITY, Modifier.weight(1f), h, 19.sp) { onToken("%") }
            CompactKey("÷", TactileTone.OPERATOR, Modifier.weight(1f), h, 24.sp) { onToken("/") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CompactKey("x!", TactileTone.SCIENTIFIC, Modifier.weight(1f), h, 15.sp) { onToken("!") }
            CompactKey("7", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("7") }
            CompactKey("8", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("8") }
            CompactKey("9", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("9") }
            CompactKey("×", TactileTone.OPERATOR, Modifier.weight(1f), h, 23.sp) { onToken("*") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CompactKey("e", TactileTone.SCIENTIFIC, Modifier.weight(1f), h, 16.sp) { onToken("e") }
            CompactKey("4", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("4") }
            CompactKey("5", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("5") }
            CompactKey("6", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("6") }
            CompactKey("−", TactileTone.OPERATOR, Modifier.weight(1f), h, 24.sp) { onToken("-") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CompactKey("=", TactileTone.SCIENTIFIC, Modifier.weight(1f), h, 18.sp) { onToken("=") }
            CompactKey("1", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("1") }
            CompactKey("2", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("2") }
            CompactKey("3", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("3") }
            CompactKey("+", TactileTone.OPERATOR, Modifier.weight(1f), h, 24.sp) { onToken("+") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            ModeSwitcherKey(
                Modifier.weight(1f),
                height = h,
                hiddenDuringMorph = modeSwitcherExpanded,
                onBoundsChanged = onModeSwitcherBoundsChanged,
                onClick = onOpenModeSwitcher,
            )
            CompactKey(",", TactileTone.SCIENTIFIC, Modifier.weight(1f), h, 20.sp) { onToken(", ") }
            CompactKey("0", TactileTone.DIGIT, Modifier.weight(1f), h) { onToken("0") }
            CompactKey(".", TactileTone.DIGIT, Modifier.weight(1f), h, 22.sp) { onToken(".") }
            CompactKey("=", TactileTone.OPERATOR, Modifier.weight(1f), h, 24.sp, onEvaluate)
        }
    }
}

@Composable
private fun ModeSwitcherKey(
    modifier: Modifier,
    aspect: Float? = null,
    height: Dp? = null,
    hiddenDuringMorph: Boolean = false,
    onBoundsChanged: (Rect) -> Unit,
    onClick: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val sized = when {
        aspect != null -> modifier.aspectRatio(aspect)
        height != null -> modifier.height(height)
        else -> modifier
    }
    TactileButton(
        tone = TactileTone.MODE_SWITCHER,
        onClick = onClick,
        modifier = sized
            .alpha(if (hiddenDuringMorph) 0f else 1f)
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInWindow())
            },
        contentDescription = "Switch mode: Classic, Scientific, or Canvas",
    ) { _ ->
        MathEmblemIcon(
            tint = palette.textPrimary,
            accent = palette.accent,
            modifier = Modifier.size(if (height != null && height < 56.dp) 24.dp else 32.dp),
        )
    }
}

@Composable
private fun CalcKey(
    label: String,
    tone: TactileTone,
    modifier: Modifier,
    keyHeight: Dp? = null,
    fontSize: TextUnit = 28.sp,
    onClick: () -> Unit,
) {
    val sized = if (keyHeight != null) modifier.height(keyHeight) else modifier.aspectRatio(1f)
    TactileButton(
        tone = tone,
        onClick = onClick,
        modifier = sized,
    ) { tint ->
        Text(
            text = label,
            color = tint,
            fontSize = if (keyHeight != null && keyHeight < 56.dp) (fontSize.value * 0.8f).sp else fontSize,
            fontWeight = if (tone == TactileTone.OPERATOR) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun CompactKey(
    label: String,
    tone: TactileTone,
    modifier: Modifier,
    height: Dp,
    fontSize: TextUnit = 20.sp,
    onClick: () -> Unit,
) {
    TactileButton(
        tone = tone,
        onClick = onClick,
        modifier = modifier.height(height),
    ) { tint ->
        Text(text = label, color = tint, fontSize = fontSize, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SciKey(
    label: String,
    modifier: Modifier,
    height: Dp,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    TactileButton(
        tone = if (active) TactileTone.OPERATOR_ACTIVE else TactileTone.SCIENTIFIC,
        onClick = onClick,
        modifier = modifier.height(height),
        elevation = 4.dp,
    ) { tint ->
        Text(text = label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
