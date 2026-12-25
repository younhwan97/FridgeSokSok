package com.yh.fridgesoksok.presentation.common.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.presentation.common.extension.sampleSizeForMaxSide
import com.yh.fridgesoksok.presentation.common.extension.scaleRatioForMaxSide
import com.yh.fridgesoksok.presentation.common.extension.scaledToMaxSide
import java.io.InputStream

private const val TAG = "UriToBitmap"

// 갤러리 사진은 긴 변 2560px 로 줄여서 읽는다 (원본 그대로 읽으면 고해상도 사진에서 메모리 부족 위험)
private const val GALLERY_MAX_SIDE = 2560

private const val MAX_PHOTO_PIXELS = 210_000_000L
private const val MAX_PIXELS = 50_000_000L

/** The picture at this address, at most 2560px on its long side, or null when it cannot be opened or has too many pixels. */
fun uriToBitmap(context: Context, uri: Uri): Bitmap? = pictureOrNull {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            require(!hasTooManyPixels(info.size.width, info.size.height, info.mimeType)) { "too many pixels" }
            val ratio = scaleRatioForMaxSide(info.size.width, info.size.height, GALLERY_MAX_SIDE)
            if (ratio < 1f) {
                decoder.setTargetSize(
                    (info.size.width * ratio).toInt().coerceAtLeast(1),
                    (info.size.height * ratio).toInt().coerceAtLeast(1)
                )
            }
            // HARDWARE Bitmap 은 픽셀 접근(JPEG 압축·축소)이 제한되므로 SOFTWARE 로 디코딩
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        sampledBitmap { context.contentResolver.openInputStream(uri) }
    }
}

/**
 * Whether the original has more pixels than the app opens, known before anything is decoded: 210 million for a JPEG or
 * HEIF (phones take photos of 200 megapixels), 50 million for any other kind.
 */
internal fun hasTooManyPixels(width: Int, height: Int, mimeType: String?): Boolean {
    val limit = if (mimeType == "image/jpeg" || mimeType == "image/heif") MAX_PHOTO_PIXELS else MAX_PIXELS
    return width.toLong() * height > limit
}

/** Before Android 9: reads the size first, then only as many pixels as needed, never the whole picture. */
internal fun sampledBitmap(open: () -> InputStream?): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    if (hasTooManyPixels(options.outWidth, options.outHeight, options.outMimeType)) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = sampleSizeForMaxSide(options.outWidth, options.outHeight, GALLERY_MAX_SIDE)
    val sampled = open()?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    return sampled.scaledToMaxSide(GALLERY_MAX_SIDE).also { if (it !== sampled) sampled.recycle() }
}

/** The picture may come from any app: whatever goes wrong while it is opened, too large for the memory included, is null. */
internal fun pictureOrNull(read: () -> Bitmap?): Bitmap? = try {
    read()
} catch (e: Exception) {
    Logger.e(TAG, "이미지 읽기 실패", e)
    null
} catch (e: OutOfMemoryError) {
    Logger.e(TAG, "이미지가 너무 큼", e)
    null
}
