package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

@Composable
fun RecipeContent(
    recipeContent: String
) {
    Text(
        modifier = Modifier.padding(
            horizontal = RecipeSectionHorizontalPadding,
            vertical = RecipeSectionVerticalPadding
        ),
        text = recipeContent,
        style = MaterialTheme.typography.bodyLarge.recipeText(16.sp, 26.sp),
        color = CustomGreyColor7
    )
}
