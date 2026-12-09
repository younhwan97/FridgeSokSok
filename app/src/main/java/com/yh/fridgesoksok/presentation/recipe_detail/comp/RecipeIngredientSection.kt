package com.yh.fridgesoksok.presentation.recipe_detail.comp

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.model.Type
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor2

@Composable
fun RecipeIngredientSection(
    ingredients: List<String>,
    ingredientTypes: List<Int>,
    // Recipe needs ingredients beyond the user's own: the notice sits under the circles
    hasAddedIngredients: Boolean = false,
    addedIngredients: List<String> = emptyList(),
) {
    Column(
        modifier = Modifier.padding(vertical = RecipeSectionVerticalPadding)
    ) {
        RecipeSectionTitle(
            text = stringResource(R.string.recipe_fridge_ingredients),
            modifier = Modifier.padding(horizontal = RecipeSectionHorizontalPadding)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = RecipeSectionHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ingredientTypes.size) { index ->
                Column(
                    modifier = Modifier.size(width = 80.dp, height = 106.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(CustomGreyColor2)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(
                                Type.entries.firstOrNull { it.id == ingredientTypes[index] }?.icon ?: R.drawable.ingredients
                            ),
                            contentDescription = null,
                            contentScale = ContentScale.None
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = ingredients[index],
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (hasAddedIngredients) {
            RecipeAddedIngredientsNotice(
                addedIngredients = addedIngredients,
                modifier = Modifier
                    .padding(horizontal = RecipeSectionHorizontalPadding)
                    .padding(top = 16.dp)
            )
        }
    }
}