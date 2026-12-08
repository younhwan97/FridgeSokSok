package com.yh.fridgesoksok.presentation.common.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.presentation.common.extension.scaleRatioForMaxSide
import com.yh.fridgesoksok.presentation.common.extension.scaledToMaxSide

private const val TAG = "UriToBitmap"

// 갤러리 사진은 긴 변 2560px 로 줄여서 읽는다 (원본 그대로 읽으면 고해상도 사진에서 메모리 부족 위험)
private const val GALLERY_MAX_SIDE = 2560

fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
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
            @Suppress("DEPRECATION")
            val original = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            original.scaledToMaxSide(GALLERY_MAX_SIDE).also { if (it !== original) original.recycle() }
        }
    } catch (e: Exception) {
        Logger.e(TAG, "이미지 읽기 실패", e)
        null
    }
}
