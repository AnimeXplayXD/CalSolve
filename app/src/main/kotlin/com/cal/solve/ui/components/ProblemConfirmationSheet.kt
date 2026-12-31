package com.cal.solve.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.contracts.InputSource
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.contracts.QuantitySpec
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

data class PendingProblemCapture(
    val source: InputSource,
    val previewBitmap: Bitmap?,
    val webpBytes: ByteArray?,
    val suggestedExpression: String = "",
    val suggestedKind: ProblemKind = ProblemKind.UNKNOWN,
    val rawTranscriptOrText: String? = null,
    val targetVariable: String? = null,
    val givenQuantities: List<QuantitySpec> = emptyList(),
    val assumptions: List<String> = emptyList(),
    val confidence: Double? = null,
)

/**
 * Shared editable confirmation preview bar/sheet funneling ALL probabilistic inputs
 * (Canvas ink, Camera scan, Photo Picker, and RAM-only Voice Mic) into a verified
 * [ProblemIR] before `:core:math-engine` runs deterministically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemConfirmationSheet(
    pending: PendingProblemCapture,
    modelState: ModelDownloadState,
    isAiParsing: Boolean,
    errorText: String?,
    onAutoReadWithAi: (() -> Unit)? = null,
    onOpenAiPack: () -> Unit,
    onConfirmSolve: (ProblemIR, ByteArray?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    var expressionText by remember(pending) { mutableStateOf(pending.suggestedExpression) }
    var selectedKind by remember(pending) { mutableStateOf(pending.suggestedKind) }
    val previewImage = remember(pending.previewBitmap) { pending.previewBitmap?.asImageBitmap() }
    val modelReady = modelState is ModelDownloadState.Ready
    val isFinanceKind = selectedKind == ProblemKind.FINANCE_EMI || selectedKind == ProblemKind.FINANCE_INTEREST
    val canConfirm = expressionText.isNotBlank() || (isFinanceKind && pending.givenQuantities.isNotEmpty())

    val quickSymbols = remember { listOf("x", "^", "sqrt(", "pi", "d/dx(", "int(", "=", "+", "-", "*", "/") }
    val kindChoices = remember {
        listOf(
            ProblemKind.UNKNOWN to "Auto",
            ProblemKind.ARITHMETIC to "Arithmetic",
            ProblemKind.PERCENTAGE to "Percent",
            ProblemKind.FINANCE_INTEREST to "Interest",
            ProblemKind.FINANCE_EMI to "EMI",
            ProblemKind.LINEAR_EQUATION to "Linear",
            ProblemKind.QUADRATIC_EQUATION to "Quadratic",
            ProblemKind.DERIVATIVE to "Derivative",
            ProblemKind.INDEFINITE_INTEGRAL to "Integral",
            ProblemKind.DEFINITE_INTEGRAL to "Def. ∫",
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.elevatedSheet,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (pending.source) {
                        InputSource.HANDWRITING_INK -> "Confirm Ink Problem"
                        InputSource.CAMERA_IMAGE -> "Confirm Scanned Problem"
                        InputSource.VOICE_WORD_PROBLEM -> "Confirm Spoken Problem"
                        else -> "Confirm Problem"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (pending.source == InputSource.VOICE_WORD_PROBLEM) "Audio Cleared" else "App-Private",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                    )
                }
            }

            if (previewImage != null) {
                Image(
                    bitmap = previewImage,
                    contentDescription = "Captured problem preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp, max = 148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardSurface)
                        .border(0.8.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .padding(6.dp),
                )
            }

            if (isAiParsing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Reading offline with Gemma 4 E2B…",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                    )
                }
            } else if (pending.webpBytes != null && onAutoReadWithAi != null) {
                if (modelReady) {
                    TactileButton(
                        tone = TactileTone.UTILITY,
                        onClick = onAutoReadWithAi,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                    ) { tint ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (pending.suggestedExpression.isBlank()) "Auto-Read with Offline AI" else "Re-read with Offline AI",
                                color = tint,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurface)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Download the Offline AI Pack for automatic ink/photo reading, or edit below.",
                                fontSize = 11.sp,
                                color = palette.textSecondary,
                                lineHeight = 15.sp,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Get Pack",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.accentSoft)
                                .clickable(onClick = onOpenAiPack)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            if (!pending.rawTranscriptOrText.isNullOrBlank() && pending.rawTranscriptOrText != pending.suggestedExpression) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurface)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (pending.source == InputSource.VOICE_WORD_PROBLEM) "Heard (audio wiped)" else "Extracted text",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = pending.rawTranscriptOrText,
                        fontSize = 12.sp,
                        color = palette.textPrimary,
                        lineHeight = 16.sp,
                    )
                }
            }

            if (pending.givenQuantities.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pending.givenQuantities.forEach { q ->
                        val unitSuffix = q.unit?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentSoft)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${q.label}: ${q.value}$unitSuffix",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.accent,
                            )
                        }
                    }
                }
            }

            if (pending.assumptions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardSurface)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    pending.assumptions.forEach { note ->
                        Text("• $note", fontSize = 11.sp, color = palette.textSecondary, lineHeight = 15.sp)
                    }
                }
            }

            OutlinedTextField(
                value = expressionText,
                onValueChange = { expressionText = it },
                label = { Text("Expression / Equation", color = palette.textSecondary) },
                placeholder = { Text("e.g. int(x^2 + 3x, x) or 2x + 5 = 15", color = palette.textSecondary.copy(alpha = 0.6f), fontSize = 13.sp) },
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.hairline,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedContainerColor = palette.cardSurface,
                    unfocusedContainerColor = palette.cardSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Quick math token bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickSymbols.forEach { sym ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardSurface)
                            .border(0.7.dp, palette.hairline, RoundedCornerShape(10.dp))
                            .clickable { expressionText += sym }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(sym, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Problem kind pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                kindChoices.forEach { (kind, label) ->
                    val active = kind == selectedKind
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) palette.accentSoft else palette.cardSurface)
                            .border(0.8.dp, if (active) palette.accent else palette.hairline, RoundedCornerShape(999.dp))
                            .clickable { selectedKind = kind }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (active) palette.accent else palette.textSecondary,
                        )
                    }
                }
            }

            errorText?.let {
                Text(it, color = palette.danger, fontSize = 12.sp)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TactileButton(
                    tone = TactileTone.UTILITY,
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                ) { tint ->
                    Text("Cancel", color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                TactileButton(
                    tone = TactileTone.OPERATOR,
                    onClick = {
                        val trimmed = expressionText.trim()
                        val normalized = trimmed.ifBlank {
                            if (selectedKind == ProblemKind.FINANCE_EMI) "EMI" else "Compound Interest"
                        }
                        onConfirmSolve(
                            ProblemIR(
                                source = pending.source,
                                problemType = selectedKind,
                                normalizedExpression = normalized,
                                rawTranscriptOrText = pending.rawTranscriptOrText ?: normalized,
                                targetVariable = pending.targetVariable,
                                givenQuantities = pending.givenQuantities,
                                assumptions = pending.assumptions,
                                confidence = pending.confidence,
                            ),
                            pending.webpBytes,
                        )
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.6f).height(50.dp),
                ) { tint ->
                    Text("Save & Solve", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
