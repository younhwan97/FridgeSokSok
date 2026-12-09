package com.yh.fridgesoksok.presentation.model

import android.os.Parcelable
import com.yh.fridgesoksok.domain.model.Recipe
import kotlinx.parcelize.Parcelize

@Parcelize
data class RecipeModel(
    val id: String,
    val recipeImageUrl: String,
    val recipeName: String,
    val recipeContent: String,
    val ingredients: List<String>,
    val ingredientTypes: List<Int>,
    val createdAt: String,
    // Structured view of recipeContent; blank / empty when unknown.
    // Empty steps mean the content could not be read and is shown as plain text.
    val description: String = "",
    val servings: String = "",
    val cookingTime: String = "",
    val difficulty: String = "",
    val cookingMethod: String = "",
    val ingredientItems: List<RecipeIngredientModel> = emptyList(),
    val steps: List<String> = emptyList(),
    // Ingredients needed beyond the user's own and basic condiments; the flag can be true with no names
    val addedIngredients: List<String> = emptyList(),
    val hasAddedIngredients: Boolean = false,
    // Credit line for the photo at recipeImageUrl; blank when there is none to give
    val recipeImageSource: String = ""
) : Parcelable

fun Recipe.toPresentation(): RecipeModel {
    return RecipeModel(
        id = id,
        recipeImageUrl = recipeImageUrl,
        recipeName = recipeName,
        recipeContent = recipeContent,
        ingredients = ingredients,
        ingredientTypes = ingredientTypes,
        createdAt = createdAt,
        description = description,
        servings = servings,
        cookingTime = cookingTime,
        difficulty = difficulty,
        cookingMethod = cookingMethod,
        ingredientItems = ingredientItems.map { RecipeIngredientModel(it.name, it.amount, it.group) },
        steps = steps,
        addedIngredients = addedIngredients,
        hasAddedIngredients = hasAddedIngredients,
        recipeImageSource = recipeImageSource
    )
}

@Parcelize
data class RecipeIngredientModel(
    val name: String,
    val amount: String = "",
    val group: String = ""
) : Parcelable

/** Short text under a recipe's name in lists: the description, else the steps, else the raw content. */
fun RecipeModel.previewText(): String = when {
    description.isNotBlank() -> description
    steps.isNotEmpty() -> steps.joinToString(" ")
    else -> recipeContent
}
