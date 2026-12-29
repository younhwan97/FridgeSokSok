package com.yh.fridgesoksok.presentation.recipe_detail

import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.data.repository.FakeRecipeRepository
import com.yh.fridgesoksok.domain.usecase.ReportRecipeUseCase
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.NETWORK_ERROR
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.RECIPE_REPORT_FAILED
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecipeDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeRecipeRepository()
    private val viewModel by lazy { RecipeDetailViewModel(ReportRecipeUseCase(repository)) }

    @Test
    fun `신고하면 그 레시피 id 로 한 번 보내고 신고됨이 되어야 한다`() {
        viewModel.reportRecipe("recipe-1")
        assertEquals(RecipeReportState.Sending, viewModel.reportState.value)
        mainDispatcherRule.advance()

        assertEquals(listOf("recipe-1"), repository.reportedIds)
        assertEquals(RecipeReportState.Reported, viewModel.reportState.value)
    }

    @Test
    fun `보내는 중이거나 신고한 뒤에 또 눌러도 다시 보내지 않아야 한다`() {
        viewModel.reportRecipe("recipe-1")
        viewModel.reportRecipe("recipe-1")
        mainDispatcherRule.advance()
        viewModel.reportRecipe("recipe-1")
        mainDispatcherRule.advance()

        assertEquals(1, repository.reportedIds.size)
    }

    @Test
    fun `실패하면 이유에 맞는 문구를 보내고 다시 누를 수 있어야 한다`() {
        val messages = mutableListOf<Int>()
        val job = Job()
        CoroutineScope(Dispatchers.Main + job).launch { viewModel.errorMessage.collect { messages += it } }
        mainDispatcherRule.advance()

        repository.reportResult = Resource.Error("not found", status = 404)
        viewModel.reportRecipe("recipe-1")
        mainDispatcherRule.advance()
        assertEquals(RecipeReportState.Idle, viewModel.reportState.value)

        repository.reportResult = Resource.Error("offline", status = Resource.STATUS_NETWORK_ERROR)
        viewModel.reportRecipe("recipe-1")
        mainDispatcherRule.advance()
        assertEquals(listOf(RECIPE_REPORT_FAILED, NETWORK_ERROR), messages)

        repository.reportResult = Resource.Success(Unit)
        viewModel.reportRecipe("recipe-1")
        mainDispatcherRule.advance()
        assertEquals(RecipeReportState.Reported, viewModel.reportState.value)
        job.cancel()
    }
}
