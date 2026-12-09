package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** Label for a recipe that needs ingredients beyond the user's own and basic condiments. */
@Composable
fun RecipeAddedIngredientsNotice(
    addedIngredients: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = stringResource(R.string.recipe_added_ingredients_notice),
            style = MaterialTheme.typography.bodyMedium.recipeText(14.sp, 20.sp, FontWeight.SemiBold),
            color = CustomGreyColor7
        )
        if (addedIngredients.isNotEmpty()) {
            Text(
                text = stringResource(R.string.recipe_added_ingredients_names, addedIngredients.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium.recipeText(13.sp, 20.sp),
                color = CustomGreyColor6
            )
        }
    }
}
