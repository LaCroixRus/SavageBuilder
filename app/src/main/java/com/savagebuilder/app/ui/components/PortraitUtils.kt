package com.savagebuilder.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.savagebuilder.app.data.LocalizationCatalog
import com.savagebuilder.app.data.PortraitBitmapCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

enum class PortraitDecodeError {
    EMPTY_OR_UNREADABLE,
    PERMISSION_DENIED,
    UNSUPPORTED_FORMAT,
    OUT_OF_MEMORY,
    IO_ERROR
}

sealed interface PortraitDecodeResult {
    data class Success(val bitmap: Bitmap) : PortraitDecodeResult
    data class Failure(
        val error: PortraitDecodeError,
        val detail: String = ""
    ) : PortraitDecodeResult
}

object PortraitImageProcessor {

    fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): Bitmap? = when (val result = decodeBitmapResultFromUri(context, uri, maxDimension)) {
        is PortraitDecodeResult.Success -> result.bitmap
        is PortraitDecodeResult.Failure -> null
    }

    fun decodeBitmapResultFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): PortraitDecodeResult {
        val baseContext = LocalizationCatalog.unwrapContext(context)
        val resolver = baseContext.contentResolver
        val safeMax = maxDimension.coerceAtLeast(1)

        // 1. Primary path on API 28+: ImageDecoder directly from ContentResolver (software allocator for Canvas/JPEG safety).
        var imageDecoderError: Throwable? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val decoded = decodeWithImageDecoder(
                    source = ImageDecoder.createSource(resolver, uri),
                    maxDimension = safeMax
                )
                return PortraitDecodeResult.Success(decoded)
            } catch (e: SecurityException) {
                return PortraitDecodeResult.Failure(
                    error = PortraitDecodeError.PERMISSION_DENIED,
                    detail = e.localizedMessage.orEmpty()
                )
            } catch (e: OutOfMemoryError) {
                return PortraitDecodeResult.Failure(
                    error = PortraitDecodeError.OUT_OF_MEMORY,
                    detail = e.localizedMessage.orEmpty()
                )
            } catch (t: Throwable) {
                imageDecoderError = t
            }
        }

        // 2. Fallback: copy the URI stream ONCE into a private temp file, then decode from the local file.
        val cacheDir = baseContext.cacheDir ?: baseContext.filesDir
        var tempFile: File? = null
        return try {
            val tmp = File.createTempFile("portrait_import_", ".tmp", cacheDir)
            tempFile = tmp
            val bytesCopied = resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output)
                }
            } ?: return PortraitDecodeResult.Failure(
                error = PortraitDecodeError.EMPTY_OR_UNREADABLE,
                detail = imageDecoderError?.localizedMessage.orEmpty()
            )

            if (bytesCopied <= 0L || tmp.length() <= 0L) {
                return PortraitDecodeResult.Failure(
                    error = PortraitDecodeError.EMPTY_OR_UNREADABLE,
                    detail = "0 bytes"
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    decodeWithImageDecoder(
                        source = ImageDecoder.createSource(tmp),
                        maxDimension = safeMax
                    )
                }.getOrNull()?.let { bmp ->
                    return PortraitDecodeResult.Success(bmp)
                }
            }

            decodeBitmapFromLocalFile(tmp, safeMax, imageDecoderError)
        } catch (e: SecurityException) {
            PortraitDecodeResult.Failure(
                error = PortraitDecodeError.PERMISSION_DENIED,
                detail = e.localizedMessage.orEmpty()
            )
        } catch (e: OutOfMemoryError) {
            PortraitDecodeResult.Failure(
                error = PortraitDecodeError.OUT_OF_MEMORY,
                detail = e.localizedMessage.orEmpty()
            )
        } catch (e: IOException) {
            PortraitDecodeResult.Failure(
                error = PortraitDecodeError.IO_ERROR,
                detail = e.localizedMessage ?: imageDecoderError?.localizedMessage.orEmpty()
            )
        } catch (t: Throwable) {
            PortraitDecodeResult.Failure(
                error = PortraitDecodeError.UNSUPPORTED_FORMAT,
                detail = t.localizedMessage ?: imageDecoderError?.localizedMessage.orEmpty()
            )
        } finally {
            tempFile?.takeIf { it.exists() }?.delete()
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(
        source: ImageDecoder.Source,
        maxDimension: Int
    ): Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        // Software bitmap is required so Canvas.drawBitmap() and JPEG compress() never throw.
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.isMutableRequired = false
        val srcW = info.size.width
        val srcH = info.size.height
        if (srcW > 0 && srcH > 0) {
            val longest = max(srcW, srcH)
            if (longest > maxDimension) {
                val factor = maxDimension.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (srcW * factor).toInt().coerceAtLeast(1),
                    (srcH * factor).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    private fun decodeBitmapFromLocalFile(
        file: File,
        maxDimension: Int,
        priorError: Throwable?
    ): PortraitDecodeResult {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            val detail = boundsOpts.outMimeType
                ?.takeIf { it.isNotBlank() }
                ?: priorError?.localizedMessage.orEmpty()
            return PortraitDecodeResult.Failure(
                error = PortraitDecodeError.UNSUPPORTED_FORMAT,
                detail = detail
            )
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(srcW, srcH, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: return PortraitDecodeResult.Failure(
                error = PortraitDecodeError.UNSUPPORTED_FORMAT,
                detail = boundsOpts.outMimeType.orEmpty()
            )

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return PortraitDecodeResult.Success(applyExifOrientation(decoded, orientation))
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
