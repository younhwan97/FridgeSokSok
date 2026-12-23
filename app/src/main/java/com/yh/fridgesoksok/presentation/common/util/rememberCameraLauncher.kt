package com.yh.fridgesoksok.presentation.common.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog
import com.yh.fridgesoksok.presentation.common.extension.launchAppSettings

@Composable
fun rememberCameraLauncher(
    context: Context,
    onGranted: () -> Unit = {}
): () -> Unit {
    // 시스템 권한 창이 더 뜨지 않을 때만 설정 화면으로 안내 (시스템이 다시 물어볼 수 있으면 안내하지 않음)
    var showPermissionDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onGranted()
        } else {
            // 거부된 뒤 rationale 이 false 면 시스템이 다시 묻지 않음
            val activity = context.findActivity()
            showPermissionDialog = activity == null ||
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        }
    }

    // 카메라 권한 확인 다이얼로그
    if (showPermissionDialog) {
        ConfirmDialog(
            message = stringResource(R.string.dialog_camera_permission),
            confirmText = stringResource(R.string.button_go_to_settings),
            onConfirm = {
                showPermissionDialog = false
                // 앱 설정 화면 이동
                launchAppSettings(context)
            },
            onDismiss = {
                showPermissionDialog = false
            }
        )
    }

    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            onGranted()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}