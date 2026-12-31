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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cal.solve.ai.GemmaModelSpecs
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.data.AiBackendMode
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModelPackSheet(
    modelState: ModelDownloadState,
    engineLoaded: Boolean,
    aiBackendMode: AiBackendMode,
    activeBackendLabel: String,
    lastInferenceMs: Long?,
    backendNotice: String?,
    partialBytes: Long,
    onSelectBackendMode: (AiBackendMode) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onUnloadMemory: () -> Unit,
    onDeletePack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val spec = GemmaModelSpecs.GEMMA_4_E2B_IT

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Offline AI Pack", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardSurface)
                    .border(0.8.dp, palette.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(spec.displayName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                Text(
                    text = "Source: Hugging Face (${spec.huggingFaceRepo})\nRevision: ${spec.pinnedRevision.take(7)} · License: ${spec.license}\nSize: ${formatGb(spec.expectedSizeBytes)} · SHA-256: ${spec.expectedSha256.take(12)}…",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    lineHeight = 16.sp,
                )
            }

            when (modelState) {
                ModelDownloadState.NotInstalled -> {
                    val hasPartial = partialBytes > 0L
                    if (hasPartial) {
                        Text(
                            text = "Paused at ${formatGb(partialBytes)} / ${formatGb(spec.expectedSizeBytes)}.",
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                        )
                    }
                    TactileButton(
                        tone = TactileTone.OPERATOR,
                        onClick = onStartOrResume,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { tint ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (hasPartial) "Resume Download" else "Download Pack (${formatGb(spec.expectedSizeBytes)})",
                                color = tint,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                is ModelDownloadState.Downloading -> {
                    val progress = (modelState.bytesDownloaded.toFloat() / modelState.totalBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = palette.accent,
                            trackColor = palette.cardSurface,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${formatGb(modelState.bytesDownloaded)} / ${formatGb(modelState.totalBytes)}", fontSize = 12.sp, color = palette.textSecondary)
                            Text("${(progress * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                        }
                        TactileButton(
                            tone = TactileTone.UTILITY,
                            onClick = onPause,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) { tint ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pause", color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                ModelDownloadState.VerifyingChecksum -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accentSoft)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = palette.accent)
                        Spacer(Modifier.width(12.dp))
                        Text("Verifying SHA-256 checksum…", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.accent)
                    }
                }

                is ModelDownloadState.Ready -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.success.copy(alpha = 0.14f))
                            .border(0.8.dp, palette.success.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildString {
                                append(if (engineLoaded) "Ready · $activeBackendLabel (warm)" else "Ready · Idle")
                                if (lastInferenceMs != null) {
                                    append(" · ${"%.2f".format(lastInferenceMs / 1000.0)}s last")
                                }
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.success,
                        )
                    }

                    // Acceleration backend selector (CPU safe default; GPU Text keeps vision on CPU to avoid MediaTek GPU vision crashes)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.cardSurface)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Compute Backend",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AiBackendMode.entries.forEach { option ->
                                val selected = option == aiBackendMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) palette.accentSoft else palette.elevatedSheet)
                                        .border(
                                            0.9.dp,
                                            if (selected) palette.accent else palette.hairline,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onSelectBackendMode(option) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) palette.accent else palette.textSecondary,
                                    )
                                }
                            }
                        }
                        if (backendNotice != null) {
                            Text(
                                text = backendNotice,
                                fontSize = 11.sp,
                                color = palette.danger,
                                lineHeight = 15.sp,
                            )
                        } else {
                            Text(
                                text = "GPU Text keeps vision on CPU with an auto-crash guard. NPU (e.g. MediaTek APU 780) requires a chipset-compiled NeuroPilot model pack.",
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                                lineHeight = 14.sp,
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (engineLoaded) {
                            TactileButton(
                                tone = TactileTone.UTILITY,
                                onClick = onUnloadMemory,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) { tint ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Free RAM", color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        TactileButton(
                            tone = TactileTone.UTILITY,
                            onClick = onDeletePack,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) { _ ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.danger, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete Pack", color = palette.danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                is ModelDownloadState.Failed -> {
                    Text(modelState.message, color = palette.danger, fontSize = 12.sp)
                    TactileButton(
                        tone = TactileTone.OPERATOR,
                        onClick = onStartOrResume,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { tint ->
                        Text("Retry / Resume", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Downloaded once straight from Hugging Face (no custom server). All photo, ink, and RAM-only voice parsing runs 100% offline. Final math is always solved deterministically — never by the LLM.",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

private fun formatGb(bytes: Long): String = "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
