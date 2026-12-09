package com.yh.fridgesoksok.domain.model

data class Recipe(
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
    val ingredientItems: List<RecipeIngredient> = emptyList(),
    val steps: List<String> = emptyList(),
    // Ingredients needed beyond the user's own and basic condiments; the flag can be true with no names
    val addedIngredients: List<String> = emptyList(),
    val hasAddedIngredients: Boolean = false,
    // Credit line for the photo at recipeImageUrl; blank when there is none to give
    val recipeImageSource: String = ""
)

/** One line of a recipe's ingredient list. [amount] and [group] (a sub-heading such as 양념) may be blank. */
data class RecipeIngredient(
    val name: String,
    val amount: String = "",
    val group: String = ""
)
