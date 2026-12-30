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
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.util.Collections

private const val TAG = "UriToBitmap"

// 갤러리 사진은 긴 변 2560px 로 줄여서 읽는다 (원본 그대로 읽으면 고해상도 사진에서 메모리 부족 위험)
internal const val GALLERY_MAX_SIDE = 2560

private const val MAX_PHOTO_PIXELS = 210_000_000L
private const val MAX_PIXELS = 50_000_000L

// Before Android 9 a picture is kept as it came while it is opened: no more of it than this
private const val MAX_PICTURE_BYTES = 64 * 1024 * 1024
private const val CHUNK_BYTES = 256 * 1024

/** The picture at this address, at most [maxSide] on its long side, or null when it cannot be opened or has too many pixels. */
fun uriToBitmap(context: Context, uri: Uri, maxSide: Int = GALLERY_MAX_SIDE): Bitmap? = pictureOrNull {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            require(!hasTooManyPixels(info.size.width, info.size.height, info.mimeType)) { "too many pixels" }
            val ratio = scaleRatioForMaxSide(info.size.width, info.size.height, maxSide)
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
        sampledBitmap(maxSide) { context.contentResolver.openInputStream(uri) }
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

/**
 * Before Android 9: reads the size first, then only as many pixels as needed, never the whole picture. The address is
 * opened once, so that what is decoded is the picture whose size was read: another app may answer differently each time.
 */
internal fun sampledBitmap(maxSide: Int = GALLERY_MAX_SIDE, open: () -> InputStream?): Bitmap? {
    val picture = readOnce(MAX_PICTURE_BYTES, open) ?: return null
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeStream(picture(), null, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    if (hasTooManyPixels(options.outWidth, options.outHeight, options.outMimeType)) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = sampleSizeForMaxSide(options.outWidth, options.outHeight, maxSide)
    val sampled = BitmapFactory.decodeStream(picture(), null, options) ?: return null
    return sampled.scaledToMaxSide(maxSide).also { if (it !== sampled) sampled.recycle() }
}

/**
 * What [open] gives, read once and kept, as something that can be read again from the start; null when there is nothing
 * or more than [limit] bytes. It is kept in pieces, because one growing array would need up to three times the memory.
 */
internal fun readOnce(limit: Int, open: () -> InputStream?): (() -> InputStream)? {
    val chunks = mutableListOf<ByteArrayInputStream>()
    open()?.use { input ->
        var total = 0
        while (true) {
            // One byte more than allowed tells a picture that is too long from one that just fits
            val chunk = ByteArray(minOf(CHUNK_BYTES, limit - total + 1))
            var filled = 0
            while (filled < chunk.size) {
                val read = input.read(chunk, filled, chunk.size - filled)
                if (read < 0) break
                filled += read
            }
            total += filled
            if (total > limit) return null
            chunks += ByteArrayInputStream(chunk, 0, filled)
            if (filled < chunk.size) break
        }
    } ?: return null
    return {
        chunks.forEach { it.reset() }
        SequenceInputStream(Collections.enumeration(chunks))
    }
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
