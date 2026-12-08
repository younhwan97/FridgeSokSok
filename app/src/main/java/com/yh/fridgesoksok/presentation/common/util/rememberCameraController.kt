package com.yh.fridgesoksok.presentation.common.util

import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
fun rememberCameraController(context: android.content.Context): LifecycleCameraController {
    return remember {
        LifecycleCameraController(context).apply {
            // 사진만 찍으므로 동영상 use case 는 켜지 않음 (카메라 준비가 느려지고 자원을 더 씀)
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
    }
}

