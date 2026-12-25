package com.yh.fridgesoksok.presentation.common.comp

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.yh.fridgesoksok.R

/** One-time notice before the first scan: what the picture is sent to and what to keep out of it. */
@Composable
fun ReceiptNoticeDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.dialog_receipt_notice_title),
        message = stringResource(R.string.dialog_receipt_notice),
        confirmText = stringResource(R.string.button_confirm),
        dismissText = stringResource(R.string.button_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
