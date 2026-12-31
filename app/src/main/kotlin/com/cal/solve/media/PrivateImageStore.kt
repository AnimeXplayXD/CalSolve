package com.cal.solve.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Handles decoding, EXIF upright rotation, memory-safe downscaling, cropping, and
 * strictly app-private persistence (`context.filesDir/notebooks/...`).
 *
 * Privacy guarantee: never writes to MediaStore, DCIM, Pictures, or shared storage.
 */
object PrivateImageStore {

    private const val MAX_LONG_EDGE_PX = 2048
    private const val WEBP_QUALITY = 88

    fun decodeUprightBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return decodeUprightBitmapFromBytes(rawBytes)
    }

    fun decodeUprightBitmapFromFile(file: File): Bitmap? {
        if (!file.exists()) return null
        val rawBytes = file.readBytes()
        return decodeUprightBitmapFromBytes(rawBytes)
    }

    fun decodeUprightBitmapFromBytes(rawBytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_LONG_EDGE_PX)
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null

        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(rawBytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
            }
        }
        return if (matrix.isIdentity) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        }
    }

    fun cropBitmap(source: Bitmap, cropRect: NormalizedCropRect): Bitmap {
        val px = CropRectCalculator.toPixels(cropRect, source.width, source.height)
        return Bitmap.createBitmap(source, px.left, px.top, px.width, px.height)
    }

    fun compressToWebpBytes(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, out)
        return out.toByteArray()
    }

    fun encodeBitmapToAiPng(bitmap: Bitmap, maxLongEdgePx: Int = 512): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val longEdge = maxOf(w, h)
        val scale = if (longEdge > maxLongEdgePx) maxLongEdgePx.toFloat() / longEdge else 1f
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)

        val flattened = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(flattened)
        canvas.drawColor(android.graphics.Color.WHITE)
        val srcRect = android.graphics.Rect(0, 0, w, h)
        val dstRect = android.graphics.Rect(0, 0, targetW, targetH)
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)

        val out = ByteArrayOutputStream()
        flattened.compress(Bitmap.CompressFormat.PNG, 100, out)
        flattened.recycle()
        return out.toByteArray()
    }

    /**
     * LiteRT-LM's native image decoder rejects WebP and only accepts PNG/JPEG; Gemma 4 also has a
     * 2,520-patch ceiling. Convert any saved/captured image bytes into an upright PNG capped at
     * [maxLongEdgePx] on the longest side (flattened onto white if transparent).
     */
    fun encodeForAiPng(rawBytes: ByteArray, maxLongEdgePx: Int = 832): ByteArray {
        val decoded = decodeUprightBitmapFromBytes(rawBytes) ?: return rawBytes
        return try {
            encodeBitmapToAiPng(decoded, maxLongEdgePx = maxLongEdgePx)
        } finally {
            decoded.recycle()
        }
    }

    fun savePrivateImageBytes(
        context: Context,
        notebookId: String,
        entryId: String,
        webpBytes: ByteArray,
    ): String {
        val rootDir = File(context.filesDir, "notebooks").apply { mkdirs() }
        // Belt-and-suspenders .nomedia marker (filesDir is already private to the app).
        val nomedia = File(rootDir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }

        val dir = File(rootDir, notebookId).apply { mkdirs() }
        val file = File(dir, "$entryId.webp")
        file.writeBytes(webpBytes)
        return "notebooks/$notebookId/$entryId.webp"
    }

    fun loadThumbnail(context: Context, relativePath: String, maxDimPx: Int = 220): Bitmap? {
        val file = File(context.filesDir, relativePath)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val longEdge = maxOf(width, height)
        while (longEdge / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }
}
