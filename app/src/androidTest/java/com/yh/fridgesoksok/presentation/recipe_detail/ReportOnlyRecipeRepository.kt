package com.yh.fridgesoksok.presentation.recipe_detail

import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.Food
import com.yh.fridgesoksok.domain.model.Recipe
import com.yh.fridgesoksok.domain.repository.RecipeRepository
import com.yh.fridgesoksok.domain.usecase.ReportRecipeUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/** The recipe detail screen only ever reports; nothing here reaches a server. */
internal class ReportOnlyRecipeRepository : RecipeRepository {
    val reportedIds = mutableListOf<String>()
    var result: Resource<Unit> = Resource.Success(Unit)

    override fun reportRecipe(recipeId: String): Flow<Resource<Unit>> = flow {
        reportedIds += recipeId
        emit(result)
    }

    override fun createRecipe(foods: Collection<Food>): Flow<Resource<Recipe>> = emptyFlow()
    override fun createRecipeFromFridge(): Flow<Resource<Recipe>> = emptyFlow()
    override fun getRecipes(): Flow<Resource<List<Recipe>>> = emptyFlow()
    override fun deleteRecipe(recipeId: String): Flow<Resource<Boolean>> = emptyFlow()
}

internal fun recipeDetailViewModel(repository: RecipeRepository = ReportOnlyRecipeRepository()) =
    RecipeDetailViewModel(ReportRecipeUseCase(repository))
