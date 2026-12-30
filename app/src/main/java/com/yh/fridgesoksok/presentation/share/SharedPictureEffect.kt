package com.yh.fridgesoksok.presentation.share

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.comp.ReceiptNoticeDialog
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import kotlinx.coroutines.launch

/**
 * Put on a screen that can take pictures shared from another app. While [enabled] is false (a scan, a save or a
 * recipe is running) and on every screen without it (splash, login, edit), they wait and nothing is touched.
 */
@Composable
fun SharedPictureEffect(
    viewModel: SharedPictureViewModel,
    enabled: Boolean,
    snackbarHostState: SnackbarHostState,
    onPictures: (ReceiptPictures) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPictures by rememberUpdatedState(onPictures)
    val pictures by viewModel.pictures.collectAsStateWithLifecycle()
    val step by viewModel.step.collectAsStateWithLifecycle()

    LaunchedEffect(enabled, pictures) {
        if (enabled) viewModel.check()
    }
    LaunchedEffect(enabled, step) {
        if (!enabled) return@LaunchedEffect
        when (step) {
            SharedPictureStep.READY -> viewModel.take()?.let(currentOnPictures)
            SharedPictureStep.USED_UP -> {
                viewModel.usedUpShown()
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.quota_used_up)) }
            }
            SharedPictureStep.NOTICE, null -> Unit
        }
    }
    if (enabled && pictures != null && step == SharedPictureStep.NOTICE) {
        ReceiptNoticeDialog(onConfirm = viewModel::confirmNotice, onDismiss = viewModel::letGo)
    }
}
