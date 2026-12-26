package com.dt.linksanitizer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

object QrCodeDecoder {

    private const val MAX_DECODE_DIMENSION = 1600

    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun decodeFromImageProxy(imageProxy: ImageProxy, reader: QRCodeReader): String? {
        if (imageProxy.planes.isEmpty()) return null
        val plane = imageProxy.planes[0]
        val buffer = plane.buffer
        buffer.rewind()

        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        if (width <= 0 || height <= 0) return null

        val yBytes = if (rowStride == width && buffer.remaining() >= width * height) {
            ByteArray(width * height).also { buffer.get(it, 0, width * height) }
        } else {
            val out = ByteArray(width * height)
            val rowData = ByteArray(rowStride)
            val maxRows = height
            for (row in 0 until maxRows) {
                val pos = row * rowStride
                if (pos >= buffer.limit()) break
                buffer.position(pos)
                val toRead = minOf(rowStride, buffer.remaining())
                buffer.get(rowData, 0, toRead)
                val toCopy = minOf(width, toRead)
                System.arraycopy(rowData, 0, out, row * width, toCopy)
            }
            out
        }

        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return decodeSource(source, reader)
    }

    fun decodeFromUri(context: Context, uri: Uri): String? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return null
        } catch (_: Exception) {
            return null
        }

        val sampleSize = calculateInSampleSize(
            boundsOptions.outWidth,
            boundsOptions.outHeight,
            MAX_DECODE_DIMENSION
        )

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val bitmap = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        } ?: return null

        return try {
            decodeFromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        return decodeSource(source, QRCodeReader())
    }

    private fun decodeSource(source: LuminanceSource, reader: QRCodeReader): String? {
        val hybrid = BinaryBitmap(HybridBinarizer(source))
        try {
            val result = reader.decode(hybrid, decodeHints)
            return result?.text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            // Try fallback binarizer for low-contrast / screenshot QR codes
        } finally {
            reader.reset()
        }

        val global = BinaryBitmap(GlobalHistogramBinarizer(source))
        return try {
            val result = reader.decode(global, decodeHints)
            result?.text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = maxOf(width, height)
        while (largest / sample > maxDim) {
            sample *= 2
        }
        return sample
    }
}
