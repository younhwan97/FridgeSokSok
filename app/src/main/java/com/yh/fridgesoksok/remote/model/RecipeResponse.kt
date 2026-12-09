package com.yh.fridgesoksok.remote.model

import com.yh.fridgesoksok.common.RecipeContentParser
import com.yh.fridgesoksok.data.model.RecipeEntity
import com.yh.fridgesoksok.data.model.RecipeIngredientEntity

data class RecipeResponse(
    val id: String?,
    val recipeImageUrl: String?,
    val recipeName: String?,
    val recipeContent: String?,
    val ingredientNames: List<String>?,
    val ingredientTypes: List<Int>?,
    val createdAt: String?,
    // Structured fields (absent on older servers; then they are read from recipeContent)
    val description: String? = null,
    val servings: String? = null,
    val cookingTime: String? = null,
    val difficulty: String? = null,
    val cookingMethod: String? = null,
    val ingredients: List<RecipeIngredientResponse?>? = null,
    val steps: List<String?>? = null,
    // Ingredients beyond the user's own and basic condiments (absent on older servers)
    val addedIngredients: List<String?>? = null,
    val hasAddedIngredients: Boolean? = null,
    // Who the photo at recipeImageUrl is credited to (e.g. 식품의약품안전처); absent for illustrations
    val recipeImageSource: String? = null
)

data class RecipeIngredientResponse(
    val name: String?,
    val amount: String? = null,
    val group: String? = null
)

fun RecipeResponse.toEntity(): RecipeEntity {
    // Trust nothing: drop blank steps and nameless ingredients before deciding what to use
    val serverSteps = steps.orEmpty().mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
    val serverIngredients = ingredients.orEmpty().mapNotNull { item ->
        val name = item?.name?.trim().orEmpty()
        if (name.isEmpty()) null
        else RecipeIngredientEntity(name, item?.amount?.trim().orEmpty(), item?.group?.trim().orEmpty())
    }
    // No usable steps from the server: read the plain text ourselves
    val parsed = if (serverSteps.isEmpty()) RecipeContentParser.parse(recipeContent) else null
    // Older servers do not send the field: read the [추가 재료] section of the text instead
    val added = addedIngredients?.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        ?: (parsed ?: RecipeContentParser.parse(recipeContent)).addedIngredients

    return RecipeEntity(
        id = id.orEmpty(),
        recipeImageUrl = recipeImageUrl.orEmpty(),
        recipeName = recipeName.orEmpty(),
        recipeContent = recipeContent.orEmpty(),
        ingredients = ingredientNames.orEmpty(),
        ingredientTypes = ingredientTypes.orEmpty(),
        createdAt = createdAt.orEmpty(),
        description = description.clean() ?: parsed?.description.orEmpty(),
        servings = servings.clean() ?: parsed?.servings.orEmpty(),
        cookingTime = cookingTime.clean() ?: parsed?.cookingTime.orEmpty(),
        difficulty = difficulty.clean() ?: parsed?.difficulty.orEmpty(),
        cookingMethod = cookingMethod.clean() ?: parsed?.cookingMethod.orEmpty(),
        ingredientItems = serverIngredients.ifEmpty {
            parsed?.ingredients.orEmpty().map { RecipeIngredientEntity(it.name, it.amount, it.group) }
        },
        steps = serverSteps.ifEmpty { parsed?.steps.orEmpty() },
        addedIngredients = added,
        hasAddedIngredients = hasAddedIngredients == true || added.isNotEmpty(),
        recipeImageSource = recipeImageSource.clean().orEmpty()
    )
}

private fun String?.clean(): String? = this?.trim()?.takeIf(String::isNotEmpty)
