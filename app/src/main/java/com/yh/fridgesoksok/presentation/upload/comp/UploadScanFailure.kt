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
import com.yh.fridgesoksok.presentation.common.extension.koreanBalancedWrap
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7
import com.yh.fridgesoksok.presentation.upload.ScanFailureAction
import com.yh.fridgesoksok.presentation.upload.ScanFailureGuide
import com.yh.fridgesoksok.presentation.upload.withSentenceBreak

/**
 * 영수증 인식 실패 안내: 사유 한 줄과 큰 버튼, 있으면 그 아래 작은 버튼 ([ScanFailureGuide]).
 */
@Composable
fun UploadScanFailure(
    modifier: Modifier = Modifier,
    guide: ScanFailureGuide,
    onAction: (ScanFailureAction) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(guide.message).withSentenceBreak(),
            style = MaterialTheme.typography.bodyMedium.koreanBalancedWrap(),
            color = CustomGreyColor7,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = { onAction(guide.primary) },
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = stringResource(guide.primary.label),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = CustomGreyColor1
            )
        }

        guide.secondary?.let { secondary ->
            TextButton(onClick = { onAction(secondary) }) {
                Text(
                    text = stringResource(secondary.label),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
