package com.yh.fridgesoksok.presentation.fridge.comp

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.R

@Composable
/**
 * 냉장고 목록이 비었을 때 안내
 * @param isSearching 식품은 있지만 검색어·유형 필터로 다 걸러져 비었는지 여부
 */
fun FridgeEmptyState(
    modifier: Modifier = Modifier,
    isSearching: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 냉장고 아이콘
        Image(
            painter = painterResource(id = R.drawable.fridge),
            contentDescription = "Empty fridge",
            modifier = Modifier
                .size(120.dp)
                .alpha(0.8f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 메인 메시지
        Text(
            text = stringResource(if (isSearching) R.string.fridge_empty_search_title else R.string.fridge_empty_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        // 안내 메시지
        Text(
            text = stringResource(if (isSearching) R.string.fridge_empty_search_message else R.string.fridge_empty_message),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}
