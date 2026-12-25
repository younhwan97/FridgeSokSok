package com.yh.fridgesoksok.presentation.upload

import androidx.annotation.StringRes
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.NETWORK_ERROR
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.RECEIPT_RECOGNITION_FAILED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.SERVER_ERROR

sealed class UploadState {
    data object Loading : UploadState()
    data object Success : UploadState()
    data object Error : UploadState()
    data object Uploading : UploadState()
}

/**
 * 영수증 인식 실패 사유. 목록 자리에 보여줄 문구와 버튼은 사진의 출처에 따라 [guide] 가 정한다.
 * (횟수 소진 429 는 다시 보내도 같으므로 여기 없이 스낵바로만 안내)
 */
enum class ScanFailure(@StringRes val message: Int) {
    // 응답은 왔지만 읽어낸 식품이 없음 → 다시 찍기 또는 다른 사진 올리기
    EMPTY(RECEIPT_RECOGNITION_FAILED),

    // 연결 없음 / 시간 초과
    NETWORK(NETWORK_ERROR),

    // 5xx, 413 등 그 밖의 실패
    SERVER(SERVER_ERROR)
}
