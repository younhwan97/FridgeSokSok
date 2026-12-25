package com.yh.fridgesoksok.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.ApiUsage
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.ApiUsage as UsageModel
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.MarkReceiptNoticeSeenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.presentation.expiry.ExpiryAlerts
import com.yh.fridgesoksok.presentation.fridge.RecipeGenerationState
import com.yh.fridgesoksok.presentation.model.FoodModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getLocalApiUsageUseCase: GetLocalApiUsageUseCase,
    private val getApiUsageUseCase: GetApiUsageUseCase,
    private val updateApiUsageUseCase: UpdateApiUsageUseCase,
    private val getReceiptNoticeSeenUseCase: GetReceiptNoticeSeenUseCase,
    private val markReceiptNoticeSeenUseCase: MarkReceiptNoticeSeenUseCase
) : ViewModel() {

    // 홈 UI 모드 (기본 / 레시피 재료 선택)
    private val _uiMode = MutableStateFlow(HomeUiMode.DEFAULT)
    val uiMode = _uiMode.asStateFlow()

    // 레시피 생성 API 사용 가능 여부
    private val _isRecipeGenerationAvailable = MutableStateFlow(false)
    val isRecipeGenerationAvailable = _isRecipeGenerationAvailable.asStateFlow()

    // 오늘 남은 사용 횟수 (null: 아직 모름 → 표시/제한하지 않음)
    private val _recipeRemaining = MutableStateFlow<Int?>(null)
    val recipeRemaining = _recipeRemaining.asStateFlow()
    private val _receiptRemaining = MutableStateFlow<Int?>(null)
    val receiptRemaining = _receiptRemaining.asStateFlow()

    // 전체 선택 트리거 (FridgeViewModel에게 전달)
    private val _selectAllTrigger = MutableSharedFlow<Unit>()
    val selectAllTrigger = _selectAllTrigger.asSharedFlow()

    // 전체 해제 트리거 (FridgeViewModel에게 전달)
    private val _deselectAllTrigger = MutableSharedFlow<Unit>()
    val deselectAllTrigger = _deselectAllTrigger.asSharedFlow()

    // 레시피 생성 트리거 (FridgeViewModel에게 전달)
    private val _generateRecipeTrigger = MutableSharedFlow<Unit>()
    val generateRecipeTrigger = _generateRecipeTrigger.asSharedFlow()

    // 자동 레시피 생성 트리거 (FridgeViewModel에게 전달)
    private val _generateRecipeFromFridgeTrigger = MutableSharedFlow<Unit>()
    val generateRecipeFromFridgeTrigger = _generateRecipeFromFridgeTrigger.asSharedFlow()

    // 레시피 생성 상태 (FridgeViewModel에서 보고받음)
    private val _recipeGenerationState = MutableStateFlow<RecipeGenerationState>(RecipeGenerationState.Idle)
    val recipeGenerationState = _recipeGenerationState.asStateFlow()

    // 소비기한 알림함 (FridgeScreen 이 식품 목록을 보고하면 계산)
    private val _expiryAlerts = MutableStateFlow(ExpiryAlerts())
    val expiryAlerts = _expiryAlerts.asStateFlow()

    // Receipt notice: the scan source waiting for the user's answer (null = no notice shown)
    private val _receiptNotice = MutableStateFlow<ReceiptScanSource?>(null)
    val receiptNotice = _receiptNotice.asStateFlow()

    // Receipt scan launch event (HomeScreen opens the camera or the photo picker)
    private val _receiptScanLaunch = MutableSharedFlow<ReceiptScanSource>()
    val receiptScanLaunch = _receiptScanLaunch.asSharedFlow()

    // Set on confirm so a tap before the stored flag is written does not show the notice again
    private var receiptNoticeConfirmed = false

    init {
        checkRecipeGenerationAvailability()
    }

    /**
     * Camera / gallery tap on the FAB menu. Before the first scan, and once more after the
     * notice's text changed, shows the notice of what the picture is sent to; otherwise opens the camera or the picker at once.
     */
    fun requestReceiptScan(source: ReceiptScanSource) {
        if (receiptNoticeConfirmed || getReceiptNoticeSeenUseCase()) {
            launchReceiptScan(source)
        } else {
            _receiptNotice.value = source
        }
    }

    /**
     * Notice confirmed: store this text of it as seen and continue to the camera or picker.
     */
    fun confirmReceiptNotice() {
        val source = _receiptNotice.value ?: return
        _receiptNotice.value = null
        receiptNoticeConfirmed = true
        markReceiptNoticeSeenUseCase().launchIn(viewModelScope)
        launchReceiptScan(source)
    }

    /**
     * Notice cancelled: nothing is opened and the notice is shown again on the next tap.
     */
    fun dismissReceiptNotice() {
        _receiptNotice.value = null
    }

    private fun launchReceiptScan(source: ReceiptScanSource) {
        viewModelScope.launch { _receiptScanLaunch.emit(source) }
    }

    /**
     * 냉장고 식품 목록 갱신 보고 (FridgeScreen 이 호출) → 알림함 다시 계산
     */
    fun updateFridgeFoods(foods: List<FoodModel>) {
        _expiryAlerts.value = ExpiryAlerts.from(foods)
    }

    /**
     * 전체 선택 트리거
     */
    fun triggerSelectAll() {
        viewModelScope.launch {
            _selectAllTrigger.emit(Unit)
        }
    }

    /**
     * 전체 해제 트리거
     */
    fun triggerDeselectAll() {
        viewModelScope.launch {
            _deselectAllTrigger.emit(Unit)
        }
    }

    /**
     * 기본 UI 모드로 변경
     */
    fun updateToDefaultUiMode() {
        _uiMode.value = HomeUiMode.DEFAULT
    }

    /**
     * 레시피 재료 선택 모드로 변경
     */
    fun updateToRecipeUiMode() {
        _uiMode.value = HomeUiMode.RECIPE_SELECT
    }

    /**
     * UI 모드 리셋 (기본 모드로 복귀)
     */
    fun resetUiMode() {
        _uiMode.value = HomeUiMode.DEFAULT
    }

    /**
     * 레시피 생성 트리거 (FridgeViewModel에게 전달)
     */
    fun triggerGenerateRecipe() {
        viewModelScope.launch {
            _generateRecipeTrigger.emit(Unit)
        }
    }

    /**
     * 자동 레시피 생성 트리거 (FridgeViewModel에게 전달)
     */
    fun triggerGenerateRecipeFromFridge() {
        viewModelScope.launch {
            _generateRecipeFromFridgeTrigger.emit(Unit)
        }
    }

    /**
     * 레시피 생성 상태 업데이트 (FridgeViewModel이 호출)
     */
    fun updateRecipeGenerationState(state: RecipeGenerationState) {
        val wasLoading = _recipeGenerationState.value == RecipeGenerationState.Loading
        _recipeGenerationState.value = state

        // 레시피 생성 API 호출이 끝나면 (성공/실패 무관) 남은 사용 횟수 갱신
        if (wasLoading && state != RecipeGenerationState.Loading) {
            refreshApiUsage()
        }
    }

    /**
     * 서버에서 API 사용량을 다시 조회해 로컬 저장 및 남은 횟수/사용 가능 여부 갱신
     * (홈 화면 진입 시, 레시피 생성 후 호출. 영수증 인식 후 돌아올 때도 홈 진입으로 갱신됨)
     * 조회 실패 시 기존 값을 유지
     */
    fun refreshApiUsage() {
        getApiUsageUseCase().onEach { result ->
            if (result !is Resource.Success) return@onEach
            val usages = result.data.orEmpty()
            applyUsages(usages)
            updateApiUsageUseCase(usages).launchIn(viewModelScope)
        }.launchIn(viewModelScope)
    }

    /**
     * 로컬에 저장된 사용량으로 초기 표시 (서버 조회 전)
     */
    private fun checkRecipeGenerationAvailability() {
        applyUsages(
            listOf(
                getLocalApiUsageUseCase(ApiUsage.RECIPE_GENERATION.key),
                getLocalApiUsageUseCase(ApiUsage.RECEIPT_OCR.key)
            )
        )
    }

    private fun applyUsages(usages: List<UsageModel>) {
        usages.find { it.feature == ApiUsage.RECIPE_GENERATION.key }?.let { usage ->
            _isRecipeGenerationAvailable.value = usage.used < usage.max
            _recipeRemaining.value = usage.remainingOrNull()
        }
        usages.find { it.feature == ApiUsage.RECEIPT_OCR.key }?.let { usage ->
            _receiptRemaining.value = usage.remainingOrNull()
        }
    }

    // 한도 정보가 없으면(max 0) 모르는 것으로 취급
    private fun UsageModel.remainingOrNull(): Int? =
        if (max <= 0) null else (max - used).coerceAtLeast(0)
}
