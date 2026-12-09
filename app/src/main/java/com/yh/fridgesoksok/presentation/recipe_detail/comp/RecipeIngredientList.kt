package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.model.RecipeIngredientModel
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** 재료 전체 목록: 이름은 왼쪽, 분량은 오른쪽. 그룹(양념 등)이 바뀌면 소제목을 넣는다. */
@Composable
fun RecipeIngredientList(
    ingredients: List<RecipeIngredientModel>,
    // Shown beside the heading as "2인분 기준" when known
    servings: String = "",
    // Names the recipe needs beyond the user's own; each gets a small 추가 tag
    addedIngredients: List<String> = emptyList(),
) {
    Column(
        modifier = Modifier.padding(
            horizontal = RecipeSectionHorizontalPadding,
            vertical = RecipeSectionVerticalPadding
        )
    ) {
        RecipeSectionTitle(
            text = stringResource(R.string.recipe_ingredients),
            trailing = if (servings.isBlank()) "" else stringResource(R.string.recipe_ingredients_basis, servings.trim())
        )

        ingredients.forEachIndexed { index, ingredient ->
            val previousGroup = ingredients.getOrNull(index - 1)?.group.orEmpty()
            if (ingredient.group.isNotBlank() && ingredient.group != previousGroup) {
                Text(
                    modifier = Modifier.padding(top = 18.dp, bottom = 2.dp),
                    text = ingredient.group,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CustomGreyColor6
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        modifier = Modifier.weight(1f, fill = false),
                        text = ingredient.name,
                        style = MaterialTheme.typography.bodyLarge.recipeText(16.sp, 24.sp),
                        color = CustomGreyColor7
                    )
                    if (isAddedIngredient(ingredient.name, addedIngredients)) {
                        Text(
                            modifier = Modifier
                                // 18dp tag on a 24sp line
                                .padding(top = 3.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            text = stringResource(R.string.recipe_added_tag),
                            style = MaterialTheme.typography.bodySmall.recipeText(11.sp, 16.sp, FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
                if (ingredient.amount.isNotBlank()) {
                    Text(
                        text = ingredient.amount,
                        style = MaterialTheme.typography.bodyLarge.recipeText(16.sp, 24.sp),
                        color = CustomGreyColor6,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

/** True when [name] is one of [addedIngredients]; spaces are ignored ("올리브 오일" matches "올리브오일"). */
internal fun isAddedIngredient(name: String, addedIngredients: List<String>): Boolean {
    val key = name.filterNot(Char::isWhitespace)
    return key.isNotEmpty() && addedIngredients.any { it.filterNot(Char::isWhitespace) == key }
}
