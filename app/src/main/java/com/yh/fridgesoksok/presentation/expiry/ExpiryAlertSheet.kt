package com.yh.fridgesoksok.presentation.expiry

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.Type
import com.yh.fridgesoksok.presentation.theme.CustomErrorColor
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor2
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

private val SoonColor = Color(0xFFFFA940) // 식품 카드 D-day 배지의 주황과 같은 색

/**
 * 소비기한 알림함 (🔔 버튼) — 지남 / 오늘까지 / 3일 안에 묶음. 식품을 누르면 수정 화면으로.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryAlertSheet(
    alerts: ExpiryAlerts,
    onClickFood: (FoodModel) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.expiry_alerts_title),
                style = MaterialTheme.typography.headlineMedium,
                color = CustomGreyColor7
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.expiry_alerts_subtitle, ExpiryAlerts.SOON_DAYS),
                style = MaterialTheme.typography.bodySmall,
                color = CustomGreyColor5
            )
            Spacer(Modifier.height(16.dp))

            if (alerts.isEmpty) {
                EmptyAlerts()
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    section(R.string.expiry_section_expired, CustomGreyColor6, alerts.expired, onClickFood)
                    section(R.string.expiry_section_today, CustomErrorColor, alerts.today, onClickFood)
                    section(R.string.expiry_section_soon, SoonColor, alerts.soon, onClickFood)
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    @StringRes title: Int,
    color: Color,
    foods: List<FoodModel>,
    onClickFood: (FoodModel) -> Unit
) {
    if (foods.isEmpty()) return
    item(key = "header_$title") {
        Row(
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(color, RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(title) + "  " + foods.size,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = CustomGreyColor7
            )
        }
    }
    items(foods, key = { "food_${it.id}" }) { food ->
        ExpiryFoodRow(food = food, onClick = { onClickFood(food) })
    }
}

@Composable
private fun ExpiryFoodRow(
    food: FoodModel,
    onClick: () -> Unit
) {
    // 배지 색은 냉장고 식품 카드(FoodListItem)의 D-day 배지와 같게: 지남 회색, 0~2일 빨강, 3일 주황
    val color = when {
        food.dDay < 0 -> CustomGreyColor6
        food.dDay <= 2 -> CustomErrorColor
        else -> SoonColor
    }
    val icon = Type.entries.firstOrNull { it.id == food.categoryId }?.icon ?: R.drawable.health
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CustomGreyColor2)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Image(
                modifier = Modifier.size(32.dp),
                painter = painterResource(icon),
                contentDescription = null
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = food.itemName,
                style = MaterialTheme.typography.bodyMedium,
                color = CustomGreyColor7,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.expiry_count, food.count),
                style = MaterialTheme.typography.bodySmall,
                color = CustomGreyColor5
            )
        }
        Box(
            modifier = Modifier
                .background(color, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = dDayLabel(food.dDay),
                style = MaterialTheme.typography.bodySmall,
                color = if (color == SoonColor) Color.Black else Color.White
            )
        }
    }
}

@Composable
private fun dDayLabel(dDay: Long): String = when {
    dDay < 0 -> stringResource(R.string.expiry_badge_expired, -dDay)
    dDay == 0L -> stringResource(R.string.expiry_badge_today)
    else -> "D-$dDay"
}

@Composable
private fun EmptyAlerts() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "👍", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.expiry_alerts_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = CustomGreyColor5,
            textAlign = TextAlign.Center
        )
    }
}
