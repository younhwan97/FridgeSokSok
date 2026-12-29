package com.yh.fridgesoksok.presentation.recipe_detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.usecase.ReportRecipeUseCase
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.NETWORK_ERROR
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.RECIPE_REPORT_FAILED
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

enum class RecipeReportState { Idle, Sending, Reported }

@HiltViewModel
class RecipeDetailViewModel @Inject constructor(
    private val reportRecipeUseCase: ReportRecipeUseCase
) : ViewModel() {

    private val _reportState = MutableStateFlow(RecipeReportState.Idle)
    val reportState = _reportState.asStateFlow()

    private val _errorMessage = MutableSharedFlow<Int>() // @StringRes
    val errorMessage = _errorMessage.asSharedFlow()

    /** Reports the recipe once: taps while it is being sent, or after it was accepted, do nothing. */
    fun reportRecipe(recipeId: String) {
        if (_reportState.value != RecipeReportState.Idle) return
        _reportState.value = RecipeReportState.Sending
        reportRecipeUseCase(recipeId).onEach { result ->
            when (result) {
                is Resource.Success -> _reportState.value = RecipeReportState.Reported

                is Resource.Error -> {
                    _reportState.value = RecipeReportState.Idle
                    _errorMessage.emit(
                        if (result.status == Resource.STATUS_NETWORK_ERROR) NETWORK_ERROR else RECIPE_REPORT_FAILED
                    )
                }

                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }
}
