package com.yh.fridgesoksok.presentation.common.util

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES

/**
 * 시스템 사진 선택기로 이미지를 [MAX_SCAN_PICTURES]장까지 선택 (한 번에 인식할 사진들)
 * 사진 선택기(미지원 기기는 문서 선택기로 대체)는 저장소 권한이 필요 없으므로 권한을 요청하지 않음
 * 문서 선택기는 장수를 제한하지 않아 더 많이 올 수 있음
 */
@Composable
fun rememberGalleryPickerLauncher(
    onImagesSelected: (List<Uri>) -> Unit = {}
): () -> Unit {
    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_SCAN_PICTURES)
    ) { uris -> if (uris.isNotEmpty()) onImagesSelected(uris) }

    return {
        pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}
