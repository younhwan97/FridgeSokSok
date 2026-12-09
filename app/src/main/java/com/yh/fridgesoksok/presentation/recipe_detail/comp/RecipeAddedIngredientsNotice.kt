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
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor6
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor7

/** Label for a recipe that needs ingredients beyond the user's own and basic condiments. */
@Composable
fun RecipeAddedIngredientsNotice(
    addedIngredients: List<String>,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.recipe_added_ingredients_notice),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = CustomGreyColor7
        )
        if (addedIngredients.isNotEmpty()) {
            Text(
                text = stringResource(R.string.recipe_added_ingredients_names, addedIngredients.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = CustomGreyColor6
            )
        }
    }
}
