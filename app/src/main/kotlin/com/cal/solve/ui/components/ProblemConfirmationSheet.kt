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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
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
import com.cal.solve.contracts.ProblemIR
import com.cal.solve.contracts.ProblemKind
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

data class PendingProblemCapture(
    val source: InputSource,
    val previewBitmap: Bitmap?,
    val webpBytes: ByteArray?,
    val suggestedExpression: String = "",
    val suggestedKind: ProblemKind = ProblemKind.UNKNOWN,
)

/**
 * Shared editable confirmation preview bar/sheet funneling ALL probabilistic inputs
 * (Canvas ink, Camera scan, Photo Picker, and Milestone 4 Voice Mic) into a verified
 * [ProblemIR] before `:core:math-engine` runs deterministically.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProblemConfirmationSheet(
    pending: PendingProblemCapture,
    errorText: String?,
    onConfirmSolve: (ProblemIR, ByteArray?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    var expressionText by remember(pending) { mutableStateOf(pending.suggestedExpression) }
    var selectedKind by remember(pending) { mutableStateOf(pending.suggestedKind) }
    val previewImage = remember(pending.previewBitmap) { pending.previewBitmap?.asImageBitmap() }

    val quickSymbols = remember { listOf("x", "^", "sqrt(", "pi", "d/dx(", "int(", "=", "+", "-", "*", "/") }
    val kindChoices = remember {
        listOf(
            ProblemKind.UNKNOWN to "Auto",
            ProblemKind.ARITHMETIC to "Arithmetic",
            ProblemKind.PERCENTAGE to "Percent",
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
                    Text("App-Private", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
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

            // Honest M3 bridge notice until M4 offline Gemma 4 E2B parser is wired
            if (pending.suggestedExpression.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurface)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Image is saved privately inside History. Offline AI auto-read arrives in Milestone 4 — enter or tweak the expression below to solve with full steps now.",
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        lineHeight = 15.sp,
                    )
                }
            }

            OutlinedTextField(
                value = expressionText,
                onValueChange = { expressionText = it },
                label = { Text("Expression / Equation", color = palette.textSecondary) },
                placeholder = { Text("e.g. int(x^2 + 3x, x) or 2x + 5 = 15", color = palette.textSecondary.copy(alpha = 0.6f), fontSize = 13.sp) },
                singleLine = true,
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
                        onConfirmSolve(
                            ProblemIR(
                                source = pending.source,
                                problemType = selectedKind,
                                normalizedExpression = expressionText.trim(),
                                rawTranscriptOrText = expressionText.trim(),
                            ),
                            pending.webpBytes,
                        )
                    },
                    enabled = expressionText.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.6f).height(50.dp),
                ) { tint ->
                    Text("Save & Solve", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
