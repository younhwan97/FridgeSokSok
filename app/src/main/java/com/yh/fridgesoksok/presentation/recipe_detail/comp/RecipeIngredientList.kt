package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.model.RecipeIngredientModel
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor5
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** 재료 전체 목록: 이름은 왼쪽, 분량은 오른쪽. 그룹(양념 등)이 바뀌면 소제목을 넣는다. */
@Composable
fun RecipeIngredientList(
    ingredients: List<RecipeIngredientModel>,
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.recipe_ingredients),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = CustomGreyColor7
        )

        ingredients.forEachIndexed { index, ingredient ->
            val previousGroup = ingredients.getOrNull(index - 1)?.group.orEmpty()
            if (ingredient.group.isNotBlank() && ingredient.group != previousGroup) {
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = ingredient.group,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CustomGreyColor5
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = ingredient.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                    color = CustomGreyColor7
                )
                if (ingredient.amount.isNotBlank()) {
                    Text(
                        text = ingredient.amount,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                        color = CustomGreyColor6,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}
