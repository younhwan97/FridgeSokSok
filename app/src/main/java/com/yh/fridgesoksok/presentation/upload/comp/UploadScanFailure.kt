package com.yh.fridgesoksok.presentation.upload.comp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.extension.koreanBalancedWrap
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7
import com.yh.fridgesoksok.presentation.upload.ScanFailure

/**
 * 영수증 인식 실패 안내: 사유 한 줄과 같은 사진으로 다시 시도하는 버튼.
 * 읽어낸 식품이 없을 때는 다시 찍기도 함께 보여준다.
 */
@Composable
fun UploadScanFailure(
    modifier: Modifier = Modifier,
    failure: ScanFailure,
    onRetry: () -> Unit,
    onRetake: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(failure.message),
            style = MaterialTheme.typography.bodyMedium.koreanBalancedWrap(),
            color = CustomGreyColor7,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = stringResource(R.string.button_retry),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = CustomGreyColor1
            )
        }

        if (failure == ScanFailure.EMPTY) {
            TextButton(onClick = onRetake) {
                Text(
                    text = stringResource(R.string.button_receipt_retake),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
