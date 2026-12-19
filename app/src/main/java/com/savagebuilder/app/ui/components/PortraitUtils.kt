package com.savagebuilder.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.savagebuilder.app.data.PortraitBitmapCache
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

object PortraitImageProcessor {

    fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var inSampleSize = 1
        while (srcW / inSampleSize > maxDimension * 2 || srcH / inSampleSize > maxDimension * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            this.inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        return applyExifOrientation(decoded, orientation)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) {
            bitmap.recycle()
        }
        return transformed
    }

    fun encodeFullPortraitJpegBytes(
        bitmap: Bitmap,
        maxDimension: Int = 960,
        quality: Int = 82
    ): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        val scaled = if (longest > maxDimension) {
            val factor = maxDimension.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (w * factor).toInt().coerceAtLeast(1),
                (h * factor).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return bytes
    }

    fun cropToJpegBytes(
        bitmap: Bitmap,
        panFractionX: Float,
        panFractionY: Float,
        zoom: Float,
        outputSizePx: Int = 360,
        quality: Int = 86
    ): ByteArray {
        val outSize = outputSizePx.toFloat()
        val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
        val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(outSize / bmpW, outSize / bmpH)
        val totalScale = baseScale * zoom.coerceIn(1f, 5f)
        val dispW = bmpW * totalScale
        val dispH = bmpH * totalScale
        val maxPanX = ((dispW - outSize) / 2f).coerceAtLeast(0f)
        val maxPanY = ((dispH - outSize) / 2f).coerceAtLeast(0f)
        val offsetX = panFractionX.coerceIn(-1f, 1f) * maxPanX
        val offsetY = panFractionY.coerceIn(-1f, 1f) * maxPanY

        val target = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(target)
        val matrix = Matrix().apply {
            postTranslate(-bmpW / 2f, -bmpH / 2f)
            postScale(totalScale, totalScale)
            postTranslate(outSize / 2f + offsetX, outSize / 2f + offsetY)
        }
        canvas.drawBitmap(bitmap, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        val bytes = ByteArrayOutputStream().use { out ->
            target.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
        target.recycle()
        return bytes
    }

    fun encodeFullPortraitBase64(
        bitmap: Bitmap,
        maxDimension: Int = 960,
        quality: Int = 82
    ): String {
        val bytes = encodeFullPortraitJpegBytes(bitmap, maxDimension, quality)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun cropAndEncodePortraitBase64(
        bitmap: Bitmap,
        panFractionX: Float,
        panFractionY: Float,
        zoom: Float,
        outputSizePx: Int = 360,
        quality: Int = 86
    ): String {
        val bytes = cropToJpegBytes(bitmap, panFractionX, panFractionY, zoom, outputSizePx, quality)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun computeInSampleSize(srcW: Int, srcH: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val target = maxDimension.coerceAtLeast(1)
        while (srcW / inSampleSize > target * 2 || srcH / inSampleSize > target * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    fun decodeFileBitmap(path: String?, maxDimension: Int = 512): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val cacheKey = "${file.absolutePath}#$maxDimension"
        PortraitBitmapCache.get(cacheKey)?.let { return it }
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(srcW, srcH, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.also { bmp ->
                PortraitBitmapCache.put(cacheKey, bmp)
            }
        }.getOrNull()
    }

    fun decodeBase64Bitmap(base64: String?, maxDimension: Int = 512): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(srcW, srcH, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }.getOrNull()
    }
}
