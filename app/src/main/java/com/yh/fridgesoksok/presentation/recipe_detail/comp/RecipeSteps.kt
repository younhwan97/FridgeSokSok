package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** 번호가 매겨진 조리 순서. 번호는 앱이 붙인다(서버 단계 문장에는 번호가 없다). */
@Composable
fun RecipeSteps(
    steps: List<String>,
) {
    Column(
        modifier = Modifier.padding(
            horizontal = RecipeSectionHorizontalPadding,
            vertical = RecipeSectionVerticalPadding
        )
    ) {
        RecipeSectionTitle(stringResource(R.string.recipe_steps))

        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            steps.forEachIndexed { index, step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            // 24dp circle on a 26sp first line: 1dp down centres it
                            .padding(top = 1.dp)
                            .size(24.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Text(
                        modifier = Modifier.weight(1f),
                        text = step,
                        style = MaterialTheme.typography.bodyLarge.recipeText(16.sp, 26.sp),
                        color = CustomGreyColor7
                    )
                }
            }
        }
    }
}
