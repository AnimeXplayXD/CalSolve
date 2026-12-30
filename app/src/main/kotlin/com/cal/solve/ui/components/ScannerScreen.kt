package com.cal.solve.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cal.solve.media.CropRectCalculator
import com.cal.solve.media.NormalizedCropRect
import com.cal.solve.media.PrivateImageStore
import com.cal.solve.ui.theme.LocalCalSolvePalette
import com.cal.solve.ui.theme.TactileButton
import com.cal.solve.ui.theme.TactileTone
import java.io.File
import kotlin.math.hypot

/**
 * Full-screen live CameraX equation/word-problem scanner + permissionless Android Photo Picker
 * + interactive crop overlay.
 *
 * Privacy guarantee:
 * - Captures into a temporary app-private cache file and deletes it immediately after decoding.
 * - Gallery picks use `PickVisualMedia` (zero broad storage/media permissions).
 */
@Composable
fun ScannerScreen(
    startWithPicker: Boolean = false,
    onCroppedImageReady: (Bitmap, ByteArray) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalCalSolvePalette.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var cropRect by remember { mutableStateOf(NormalizedCropRect()) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val bmp = PrivateImageStore.decodeUprightBitmapFromUri(context, uri)
            if (bmp != null) {
                capturedBitmap = bmp
                cropRect = NormalizedCropRect()
                statusError = null
            } else {
                statusError = "Could not load the selected image."
            }
        } else if (startWithPicker && capturedBitmap == null) {
            // If user opened directly into picker and cancelled, close cleanly.
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        if (startWithPicker) {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val currentBmp = capturedBitmap
        if (currentBmp != null) {
            CropOverlayStage(
                bitmap = currentBmp,
                cropRect = cropRect,
                onCropRectChange = { cropRect = it },
                onRetake = {
                    capturedBitmap = null
                    statusError = null
                },
                onPickAnother = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onConfirmCrop = {
                    val cropped = PrivateImageStore.cropBitmap(currentBmp, cropRect)
                    val webp = PrivateImageStore.compressToWebpBytes(cropped)
                    onCroppedImageReady(cropped, webp)
                },
                onClose = onDismiss,
            )
        } else if (hasCameraPermission) {
            LiveCameraStage(
                errorText = statusError,
                onImageCaptured = { bmp ->
                    capturedBitmap = bmp
                    cropRect = NormalizedCropRect()
                    statusError = null
                },
                onError = { statusError = it },
                onOpenPicker = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onClose = onDismiss,
            )
        } else {
            // Permissionless fallback view (still offers Photo Picker immediately)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Camera access is off",
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "You can still pick a math photo directly with Android's Photo Picker (no storage permission needed), or enable the camera to scan live.",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TactileButton(
                        tone = TactileTone.UTILITY,
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp).padding(horizontal = 4.dp),
                    ) { tint ->
                        Text("Allow Camera", color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                    TactileButton(
                        tone = TactileTone.OPERATOR,
                        onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp),
                    ) { tint ->
                        Text("Pick Photo", color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp))
                    }
                }
            }
            TactileButton(
                tone = TactileTone.GLASS_ICON,
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp).size(42.dp),
            ) { tint ->
                Icon(Icons.Rounded.Close, contentDescription = "Close scanner", tint = tint)
            }
        }
    }
}

@Composable
private fun LiveCameraStage(
    errorText: String?,
    onImageCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalCalSolvePalette.current

    val previewView = remember { PreviewView(context) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                )
            }.onFailure {
                onError("Unable to start camera preview: ${it.message}")
            }
        }, executor)

        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Subtle viewfinder guide frame (does not block live capture)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameW = size.width * 0.84f
            val frameH = size.height * 0.28f
            val left = (size.width - frameW) / 2f
            val top = (size.height - frameH) / 2f - 40f
            val outer = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRect(Rect(left, top, left + frameW, top + frameH))
            }
            drawPath(outer, color = Color.Black.copy(alpha = 0.42f))
            drawCornerBrackets(left, top, left + frameW, top + frameH, palette.accent, strokePx = 7f, armPx = 42f)
        }

        // Top controls: Close & Torch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TactileButton(
                tone = TactileTone.GLASS_ICON,
                onClick = onClose,
                modifier = Modifier.size(42.dp),
            ) { tint ->
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tint)
            }
            Text(
                text = "Frame the math problem",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            TactileButton(
                tone = TactileTone.GLASS_ICON,
                onClick = {
                    val next = !torchOn
                    torchOn = next
                    camera?.cameraControl?.enableTorch(next)
                },
                modifier = Modifier.size(42.dp),
            ) { tint ->
                Icon(
                    if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = "Toggle flash",
                    tint = if (torchOn) palette.accent else tint,
                )
            }
        }

        // Bottom controls: Photo Picker · Shutter Button · Spacer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            errorText?.let {
                Text(
                    text = it,
                    color = palette.danger,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TactileButton(
                    tone = TactileTone.GLASS_ICON,
                    onClick = onOpenPicker,
                    modifier = Modifier.size(50.dp),
                ) { tint ->
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick photo", tint = tint)
                }

                // Apple-style concentric shutter button
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (capturing) palette.accent else Color.White)
                        .clickable(enabled = !capturing) {
                            capturing = true
                            val tmp = File(context.cacheDir, "scan_tmp_${System.currentTimeMillis()}.jpg")
                            val options = ImageCapture.OutputFileOptions.Builder(tmp).build()
                            imageCapture.takePicture(
                                options,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                        capturing = false
                                        val bmp = PrivateImageStore.decodeUprightBitmapFromFile(tmp)
                                        tmp.delete() // Never leave temp scan copies around.
                                        if (bmp != null) {
                                            onImageCaptured(bmp)
                                        } else {
                                            onError("Could not decode captured photo.")
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        capturing = false
                                        tmp.delete()
                                        onError("Capture failed: ${exception.message}")
                                    }
                                },
                            )
                        },
                )

                Spacer(Modifier.size(50.dp))
            }
        }
    }
}

private enum class DragHandle { NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE }

@Composable
private fun CropOverlayStage(
    bitmap: Bitmap,
    cropRect: NormalizedCropRect,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onRetake: () -> Unit,
    onPickAnother: () -> Unit,
    onConfirmCrop: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalCalSolvePalette.current
    val density = LocalDensity.current
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TactileButton(tone = TactileTone.GLASS_ICON, onClick = onClose, modifier = Modifier.size(42.dp)) { tint ->
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tint)
            }
            Text("Crop to the problem", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            TactileButton(tone = TactileTone.GLASS_ICON, onClick = onPickAnother, modifier = Modifier.size(42.dp)) { tint ->
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick another photo", tint = tint)
            }
        }

        // Interactive Crop Frame matching the fitted image bounds precisely
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val containerW = with(density) { maxWidth.toPx() }
            val containerH = with(density) { maxHeight.toPx() }
            val imgAspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
            val boxAspect = containerW / containerH.coerceAtLeast(1f)
            val fittedW = if (imgAspect > boxAspect) containerW else containerH * imgAspect
            val fittedH = if (imgAspect > boxAspect) containerW / imgAspect else containerH

            Box(
                modifier = Modifier
                    .width(with(density) { fittedW.toDp() })
                    .height(with(density) { fittedH.toDp() }),
            ) {
                Image(
                    bitmap = imgBitmap,
                    contentDescription = "Captured math problem",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )

                var activeHandle by remember { mutableStateOf(DragHandle.NONE) }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(fittedW, fittedH, cropRect) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val l = cropRect.left * fittedW
                                    val t = cropRect.top * fittedH
                                    val r = cropRect.right * fittedW
                                    val b = cropRect.bottom * fittedH
                                    val touchSlop = 56f
                                    activeHandle = when {
                                        hypot(start.x - l, start.y - t) <= touchSlop -> DragHandle.TOP_LEFT
                                        hypot(start.x - r, start.y - t) <= touchSlop -> DragHandle.TOP_RIGHT
                                        hypot(start.x - l, start.y - b) <= touchSlop -> DragHandle.BOTTOM_LEFT
                                        hypot(start.x - r, start.y - b) <= touchSlop -> DragHandle.BOTTOM_RIGHT
                                        start.x in l..r && start.y in t..b -> DragHandle.MOVE
                                        else -> DragHandle.NONE
                                    }
                                },
                                onDragEnd = { activeHandle = DragHandle.NONE },
                                onDragCancel = { activeHandle = DragHandle.NONE },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val dx = drag.x / fittedW
                                    val dy = drag.y / fittedH
                                    val updated = when (activeHandle) {
                                        DragHandle.TOP_LEFT -> CropRectCalculator.resizeEdge(cropRect, leftDelta = dx, topDelta = dy)
                                        DragHandle.TOP_RIGHT -> CropRectCalculator.resizeEdge(cropRect, rightDelta = dx, topDelta = dy)
                                        DragHandle.BOTTOM_LEFT -> CropRectCalculator.resizeEdge(cropRect, leftDelta = dx, bottomDelta = dy)
                                        DragHandle.BOTTOM_RIGHT -> CropRectCalculator.resizeEdge(cropRect, rightDelta = dx, bottomDelta = dy)
                                        DragHandle.MOVE -> CropRectCalculator.moveBy(cropRect, dx, dy)
                                        DragHandle.NONE -> cropRect
                                    }
                                    onCropRectChange(updated)
                                },
                            )
                        },
                ) {
                    val l = cropRect.left * size.width
                    val t = cropRect.top * size.height
                    val r = cropRect.right * size.width
                    val b = cropRect.bottom * size.height
                    val scrim = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(0f, 0f, size.width, size.height))
                        addRect(Rect(l, t, r, b))
                    }
                    drawPath(scrim, color = Color.Black.copy(alpha = 0.56f))
                    drawRect(
                        color = Color.White.copy(alpha = 0.55f),
                        topLeft = Offset(l, t),
                        size = Size(r - l, b - t),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                    )
                    drawCornerBrackets(l, t, r, b, palette.accent, strokePx = 8f, armPx = 34f)
                }
            }
        }

        // Bottom Crop Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TactileButton(
                tone = TactileTone.UTILITY,
                onClick = onRetake,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { tint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retake", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            TactileButton(
                tone = TactileTone.OPERATOR,
                onClick = onConfirmCrop,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1.3f).height(52.dp),
            ) { tint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Crop", color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerBrackets(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    strokePx: Float,
    armPx: Float,
) {
    val arm = armPx.coerceAtMost(minOf(right - left, bottom - top) / 2.2f)
    // Top-left
    drawLine(color, Offset(left, top), Offset(left + arm, top), strokePx, StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left, top + arm), strokePx, StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(right - arm, top), Offset(right, top), strokePx, StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + arm), strokePx, StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(left, bottom), Offset(left + arm, bottom), strokePx, StrokeCap.Round)
    drawLine(color, Offset(left, bottom - arm), Offset(left, bottom), strokePx, StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(right - arm, bottom), Offset(right, bottom), strokePx, StrokeCap.Round)
    drawLine(color, Offset(right, bottom - arm), Offset(right, bottom), strokePx, StrokeCap.Round)
}
