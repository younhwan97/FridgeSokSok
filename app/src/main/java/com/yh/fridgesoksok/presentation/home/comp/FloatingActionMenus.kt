package com.yh.fridgesoksok.presentation.home.comp

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R

@Composable
fun FloatingActionMenus(
    expanded: Boolean,
    onCaptureClick: () -> Unit,
    onUploadClick: () -> Unit,
    onManualClick: () -> Unit,
    receiptRemaining: Int? = null,
) {
    // 영수증 인식 횟수를 다 쓰면 찍기/올리기를 막고 안내
    val receiptEnabled = receiptRemaining != 0
    val receiptCaption = when (receiptRemaining) {
        null -> null
        0 -> stringResource(R.string.quota_used_up)
        else -> stringResource(R.string.quota_receipt_remaining, receiptRemaining)
    }

    AnimatedVisibility(
        visible = expanded,
        enter = scaleIn(transformOrigin = TransformOrigin(0.5f, 1f)) + fadeIn(),
        exit = scaleOut(transformOrigin = TransformOrigin(0.5f, 1f)) + fadeOut(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .background(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp)
                )
                // As wide as the longest label needs at the user's font size, on one line
                .widthIn(min = 186.dp)
                .width(IntrinsicSize.Max)
                .clip(RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp)
        ) {
            FabMenu(
                onClick = { onCaptureClick() },
                iconResource = painterResource(R.drawable.camera),
                text = stringResource(R.string.menu_capture_receipt),
                caption = receiptCaption,
                enabled = receiptEnabled
            )

            FabMenu(
                onClick = { onUploadClick() },
                iconResource = painterResource(R.drawable.picture),
                text = stringResource(R.string.menu_upload_receipt),
                caption = receiptCaption,
                // Of no use once the scans are used up
                hint = if (receiptEnabled) stringResource(R.string.menu_upload_limit, MAX_SCAN_PICTURES) else null,
                enabled = receiptEnabled
            )

            FabMenu(
                onClick = { onManualClick() },
                iconResource = painterResource(R.drawable.pencil),
                text = stringResource(R.string.menu_add_manually)
            )
        }
    }
}

@Composable
fun FabMenu(
    onClick: () -> Unit,
    iconResource: Painter,
    text: String,
    caption: String? = null,
    hint: String? = null,
    enabled: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { onClick() }
            .alpha(if (enabled) 1f else 0.4f)
    ) {
        Image(
            painter = iconResource,
            contentDescription = "Icon",
            modifier = Modifier
                .padding(end = 8.dp)
                .padding(start = 16.dp)
                .size(24.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Column(modifier = Modifier.padding(end = 16.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium
            )
            listOfNotNull(hint, caption).forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
                    color = CustomGreyColor6
                )
            }
        }
    }
}