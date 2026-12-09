package com.yh.fridgesoksok.data.model

import com.yh.fridgesoksok.domain.model.Recipe
import com.yh.fridgesoksok.domain.model.RecipeIngredient

data class RecipeEntity(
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
    val ingredientItems: List<RecipeIngredientEntity> = emptyList(),
    val steps: List<String> = emptyList()
)

fun Recipe.toEntity(): RecipeEntity {
    return RecipeEntity(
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
        ingredientItems = ingredientItems.map { RecipeIngredientEntity(it.name, it.amount, it.group) },
        steps = steps
    )
}

fun RecipeEntity.toDomain(): Recipe {
    return Recipe(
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
        ingredientItems = ingredientItems.map { RecipeIngredient(it.name, it.amount, it.group) },
        steps = steps
    )
}

data class RecipeIngredientEntity(
    val name: String,
    val amount: String = "",
    val group: String = ""
)
