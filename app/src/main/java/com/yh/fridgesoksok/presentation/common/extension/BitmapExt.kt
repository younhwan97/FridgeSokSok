package com.yh.fridgesoksok.presentation.common.extension

import android.graphics.Bitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream

// 영수증 OCR 용 업로드 크기: 긴 영수증도 글씨가 뭉개지지 않도록 긴 변 기준으로 제한
internal const val RECEIPT_UPLOAD_MAX_SIDE = 2000
// JPEG 품질 100 은 용량만 크고 인식률 차이가 없어 90 사용
internal const val RECEIPT_UPLOAD_QUALITY = 90

/**
 * 긴 변이 [maxSide] 를 넘으면 비율을 유지해 축소(확대는 하지 않음)한 뒤 JPEG 바이트로 변환
 * 원본 Bitmap은 recycle 하지 않는다.
 */
fun Bitmap.toResizedJpegBytes(
    maxSide: Int = RECEIPT_UPLOAD_MAX_SIDE,
    quality: Int = RECEIPT_UPLOAD_QUALITY
): ByteArray {
    val resized = scaledToMaxSide(maxSide)
    return try {
        ByteArrayOutputStream().use { outputStream ->
            resized.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            outputStream.toByteArray()
        }
    } finally {
        if (resized !== this) resized.recycle()
    }
}

/** 긴 변이 [maxSide] 이하가 되도록 축소한 Bitmap (이미 작으면 자기 자신) */
fun Bitmap.scaledToMaxSide(maxSide: Int): Bitmap {
    val ratio = scaleRatioForMaxSide(width, height, maxSide)
    if (ratio >= 1f) return this
    return scale(
        (width * ratio).toInt().coerceAtLeast(1),
        (height * ratio).toInt().coerceAtLeast(1),
        filter = true
    )
}

/** 긴 변을 [maxSide] 에 맞추는 축소 비율 (축소가 필요 없으면 1) */
internal fun scaleRatioForMaxSide(width: Int, height: Int, maxSide: Int): Float {
    val longSide = maxOf(width, height)
    if (longSide <= 0 || longSide <= maxSide) return 1f
    return maxSide.toFloat() / longSide
}

/** The largest step of two (BitmapFactory's inSampleSize) that leaves the long side at [maxSide] or more */
internal fun sampleSizeForMaxSide(width: Int, height: Int, maxSide: Int): Int {
    var size = 1
    while (maxOf(width, height) / (size * 2) >= maxSide) size *= 2
    return size
}
