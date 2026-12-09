package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.yh.fridgesoksok.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.extension.toFormattedDate
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor2
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

@Composable
fun RecipeHeader(
    recipeName: String,
    recipeCreatedAt: String,
    description: String = "",
    servings: String = "",
    cookingTime: String = "",
    difficulty: String = "",
    cookingMethod: String = "",
) {
    Column(
        modifier = Modifier.padding(top = 20.dp, bottom = RecipeSectionVerticalPadding)
    ) {
        Text(
            modifier = Modifier.padding(horizontal = RecipeSectionHorizontalPadding),
            text = recipeName,
            style = MaterialTheme.typography.headlineLarge.recipeText(24.sp, 32.sp, FontWeight.SemiBold),
            color = CustomGreyColor7
        )

        if (description.isNotBlank()) {
            Text(
                modifier = Modifier
                    .padding(horizontal = RecipeSectionHorizontalPadding)
                    .padding(top = 8.dp),
                text = description,
                style = MaterialTheme.typography.bodyMedium.recipeText(15.sp, 24.sp),
                color = CustomGreyColor6
            )
        }

        // 인분 · 조리시간 · 난이도 · 조리방법 (값이 있는 것만, 항상 같은 순서)
        val infos = listOf(
            R.string.recipe_info_servings to servings,
            R.string.recipe_info_time to cookingTime,
            R.string.recipe_info_difficulty to difficulty,
            R.string.recipe_info_method to cookingMethod,
        ).filter { it.second.isNotBlank() }

        if (infos.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = RecipeSectionHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                infos.forEach { (label, value) ->
                    Row(
                        modifier = Modifier
                            .background(CustomGreyColor2, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.Normal,
                            color = CustomGreyColor6
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = CustomGreyColor7,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Text(
            modifier = Modifier
                .padding(horizontal = RecipeSectionHorizontalPadding)
                .padding(top = 12.dp),
            // 서버 값(2026-11-13T20:19:04.99) 대신 목록과 같은 형식(2026.11.13)으로 표시
            text = stringResource(
                R.string.recipe_created_at,
                remember(recipeCreatedAt) { recipeCreatedAt.toFormattedDate(DateFormatter.yyyyMMddDot) }
            ),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Normal,
            color = CustomGreyColor5
        )
    }
}
