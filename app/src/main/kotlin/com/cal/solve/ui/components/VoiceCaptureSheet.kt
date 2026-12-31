package com.cal.solve.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cal.solve.contracts.ModelDownloadState
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone

/**
 * RAM-only Voice Word Problem capture sheet (zero QWERTY keyboard, zero disk audio files).
 * Cancelling or dismissing deterministically zeroes the audio buffer in memory.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCaptureSheet(
    modelState: ModelDownloadState,
    isRecording: Boolean,
    isParsing: Boolean,
    amplitude: Float,
    elapsedSeconds: Int,
    errorMessage: String?,
    onStartRecording: () -> Unit,
    onStopAndParse: () -> Unit,
    onCancelAndWipe: () -> Unit,
    onOpenAiPack: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalCalSolvePalette.current
    val latestIsRecording by rememberUpdatedState(isRecording)
    val latestCancel by rememberUpdatedState(onCancelAndWipe)
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartRecording()
    }

    DisposableEffect(Unit) {
        onDispose {
            // Ensure abandoned sheet never keeps mic active or PCM bytes lingering.
            if (latestIsRecording) latestCancel()
        }
    }

    val pulseScale by animateFloatAsState(
        targetValue = if (isRecording) 1f + (amplitude * 0.42f) else 1f,
        label = "micPulse",
    )

    val modelReady = modelState is ModelDownloadState.Ready

    ModalBottomSheet(
        onDismissRequest = onCancelAndWipe,
        containerColor = palette.elevatedSheet,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Speak Math Problem", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("RAM-Only", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                }
            }

            if (!modelReady) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.cardSurface)
                        .border(0.8.dp, palette.hairline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Offline AI Pack Required", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                    }
                    Text(
                        text = "Download the Gemma 4 E2B pack once from Hugging Face to transcribe spoken word problems offline without sending audio anywhere.",
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        lineHeight = 17.sp,
                    )
                    TactileButton(
                        tone = TactileTone.OPERATOR,
                        onClick = onOpenAiPack,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) { tint ->
                        Text("Open Offline AI Pack", color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else if (isParsing) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                Text("Parsing offline & clearing audio…", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                Spacer(Modifier.height(8.dp))
            } else {
                // Live pulsing orb
                Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(if (isRecording) palette.accent.copy(alpha = 0.26f) else palette.cardSurface),
                    )
                    TactileButton(
                        tone = if (isRecording) TactileTone.OPERATOR else TactileTone.UTILITY,
                        onClick = {
                            if (isRecording) {
                                onStopAndParse()
                            } else if (hasMicPermission) {
                                onStartRecording()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        contentDescription = if (isRecording) "Stop and parse" else "Start recording",
                    ) { tint ->
                        Icon(
                            if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                Text(
                    text = if (isRecording) "Listening… 0:${"%02d".format(elapsedSeconds)} / 0:45" else "Tap the mic and speak your problem",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Example: \"Integrate x squared plus 3x with respect to x\" or \"EMI for 50000 at 9% for 24 months\".",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
            }

            errorMessage?.let {
                Text(it, color = palette.danger, fontSize = 12.sp, textAlign = TextAlign.Center)
            }

            Text(
                text = "Audio stays strictly in memory and is zeroed immediately after recognition. Nothing is ever saved to storage.",
                fontSize = 10.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )

            TactileButton(
                tone = TactileTone.UTILITY,
                onClick = onCancelAndWipe,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) { tint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cancel & Clear", color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
