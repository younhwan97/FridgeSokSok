package com.yh.fridgesoksok.presentation.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaActionSound
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCapture.OnImageCapturedCallback
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.camera.comp.*
import com.yh.fridgesoksok.presentation.common.util.*
import com.yh.fridgesoksok.presentation.common.extension.scaleRatioForMaxSide
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    // 카메라 제어 상태
    val cameraController = rememberCameraController(context)
    var isCameraReady by remember { mutableStateOf(false) }
    var isPreviewVisible by remember { mutableStateOf(true) }
    var capturedImageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown(delayMillis = 1400)

    // 카메라 해제
    DisposableEffect(Unit) {
        onDispose { cameraController.unbind() }
    }

    // 뒤로가기 처리
    BackHandler(enabled = canTrigger) {
        if (capturedImageBitmap != null) {
            capturedImageBitmap = null
        } else {
            exitCamera(
                scope = coroutineScope,
                controller = cameraController,
                navController = navController,
                triggerCooldown = triggerCooldown,
                onPreviewDetach = { isPreviewVisible = false }
            )
        }
    }

    // 화면
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Spacer(modifier = Modifier.height(72.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .weight(1f)
        ) {
            when {
                capturedImageBitmap != null -> {
                    capturedImageBitmap?.let { bitmap ->
                        CapturedImageView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center),
                            previewImage = bitmap
                        )
                    }
                }

                else -> {
                    if (isPreviewVisible) {
                        CameraPreviewView(
                            lifecycleOwner = lifecycleOwner,
                            cameraController = cameraController,
                            onCameraReady = { isCameraReady = true }
                        )
                    }

                    if (!isCameraReady) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        CameraControlBar(
            capturedImage = capturedImageBitmap,
            isExitEnabled = canTrigger,
            onCapture = {
                // 카메라가 아직 준비 전이면 takePicture 가 IllegalStateException 으로 앱을 종료시키므로 무시,
                // 변환이 끝나기 전 연타도 무시
                if (!isCameraReady || isCapturing) return@CameraControlBar
                isCapturing = true
                MediaActionSound().play(MediaActionSound.SHUTTER_CLICK)
                captureImage(
                    context = context,
                    controller = cameraController,
                    onSuccess = {
                        isCapturing = false
                        capturedImageBitmap = it
                    },
                    onError = {
                        isCapturing = false
                        Log.e("Camera", "Capture failed: ${it.message}")
                    }
                )
            },
            onRetake = { capturedImageBitmap = null },
            onUseImage = {
                capturedImageBitmap?.let {
                    triggerCooldown()
                    sharedViewModel.setReceipt(ReceiptPictures(listOf(it), ReceiptSource.CAMERA))
                    navController.navigate(Screen.UploadScreen.route)
                }
            },
            onExit = {
                exitCamera(
                    scope = coroutineScope,
                    controller = cameraController,
                    navController = navController,
                    triggerCooldown = triggerCooldown,
                    onPreviewDetach = { isPreviewVisible = false }
                )
            }
        )
    }
}

// 촬영 이미지는 긴 변 2560px 로 축소해 보관 (업로드 2000px·미리보기 1600px 보다 크게, 원본 12MP+ 는 메모리 부담)
private const val CAPTURE_MAX_SIDE = 2560

private fun captureImage(
    context: android.content.Context,
    controller: LifecycleCameraController,
    onSuccess: (Bitmap) -> Unit,
    onError: (ImageCaptureException) -> Unit
) {
    // 사진 변환(JPEG 디코딩·회전·축소)은 수백 ms 걸리므로 백그라운드에서 하고, 결과만 메인 스레드로 넘긴다
    val mainExecutor = ContextCompat.getMainExecutor(context)
    // 카메라가 막 해제·재연결되는 순간에도 앱이 종료되지 않도록 (Camera not initialized)
    try {
        takePictureInBackground(controller, mainExecutor, onSuccess, onError)
    } catch (e: IllegalStateException) {
        onError(ImageCaptureException(ImageCapture.ERROR_CAMERA_CLOSED, "카메라 준비 안 됨", e))
    }
}

private fun takePictureInBackground(
    controller: LifecycleCameraController,
    mainExecutor: java.util.concurrent.Executor,
    onSuccess: (Bitmap) -> Unit,
    onError: (ImageCaptureException) -> Unit
) {
    controller.takePicture(
        Dispatchers.Default.asExecutor(),
        object : OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                // 기본 구현(super)은 image 를 바로 닫으므로 호출하지 않고, 다 읽은 뒤 직접 닫는다
                val bitmap = try {
                    val source = image.toBitmap()
                    // 회전 + 축소를 한 번에 (원본 해상도 Bitmap 을 두 장 들고 있지 않도록)
                    val ratio = scaleRatioForMaxSide(source.width, source.height, CAPTURE_MAX_SIDE)
                    val matrix = Matrix().apply {
                        postRotate(image.imageInfo.rotationDegrees.toFloat())
                        if (ratio < 1f) postScale(ratio, ratio)
                    }
                    val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                    if (result !== source) source.recycle()
                    result
                } catch (e: Exception) {
                    mainExecutor.execute {
                        onError(ImageCaptureException(ImageCapture.ERROR_UNKNOWN, "촬영 이미지 변환 실패", e))
                    }
                    null
                } finally {
                    image.close()
                }
                bitmap?.let { mainExecutor.execute { onSuccess(it) } }
            }

            override fun onError(exception: ImageCaptureException) {
                mainExecutor.execute { onError(exception) }
            }
        }
    )
}

private fun exitCamera(
    scope: CoroutineScope,
    controller: LifecycleCameraController,
    navController: NavController,
    triggerCooldown: () -> Unit,
    onPreviewDetach: () -> Unit
) {
    onPreviewDetach()
    triggerCooldown()
    controller.unbind()
    scope.launch {
        delay(100) // 잔상 제거
        navController.popBackStack()
    }
}