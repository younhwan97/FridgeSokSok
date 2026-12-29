package com.yh.fridgesoksok.domain.usecase

import com.yh.fridgesoksok.domain.repository.RecipeRepository
import javax.inject.Inject

class ReportRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    operator fun invoke(recipeId: String) =
        repository.reportRecipe(recipeId)
}
