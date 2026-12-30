package com.yh.fridgesoksok.presentation.upload.comp

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.extension.koreanBalancedWrap
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES
import com.yh.fridgesoksok.presentation.upload.SkippedPictures
import com.yh.fridgesoksok.presentation.upload.withSentenceBreak
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import kotlinx.coroutines.delay

// 서버 처리 순서(OCR → 품목 정리 → 소비기한 매칭)에 맞춘 안내 문구와 다음 문구까지의 시간
private val ANALYZING_STEPS = listOf(
    R.string.upload_step_reading to 2500L,
    R.string.upload_step_sorting to 4000L,
    R.string.upload_step_expiry to 5000L,
    R.string.upload_step_almost to Long.MAX_VALUE
)

/**
 * 영수증 인식 대기 화면 (수 초 걸리므로 진행 중임을 문구로 안내)
 * 이번 인식에서 빠진 사진이 있으면([skipped]) 기다리는 동안 함께 알림: 스낵바는 이 화면의 어두운 막에 가려짐
 */
@Composable
fun UploadAnalyzingReceipt(skipped: SkippedPictures? = null) {
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (step < ANALYZING_STEPS.lastIndex) {
            delay(ANALYZING_STEPS[step].second)
            step++
        }
    }

    BlockingLoadingOverlay(
        bgColor = Color.Black.copy(alpha = 0.66f),
        showLoading = false,
        showContent = true
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = CustomGreyColor1
            )

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(300)))
                        .togetherWith(slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(200)))
                },
                label = "analyzingStep"
            ) { index ->
                Text(
                    text = stringResource(ANALYZING_STEPS[index].first),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CustomGreyColor1,
                    textAlign = TextAlign.Center
                )
            }

            skipped?.messages().orEmpty().forEach { message ->
                Text(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    text = message.withSentenceBreak(),
                    style = MaterialTheme.typography.bodyMedium.koreanBalancedWrap(),
                    color = CustomGreyColor1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SkippedPictures.messages(): List<String> = listOfNotNull(
    if (isCut) stringResource(R.string.info_pictures_cut, MAX_SCAN_PICTURES) else null,
    if (notOpened > 0) stringResource(R.string.info_pictures_not_opened, notOpened) else null
)
