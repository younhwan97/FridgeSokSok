package com.yh.fridgesoksok.presentation.edit_food

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.domain.usecase.DeleteFoodUseCase
import com.yh.fridgesoksok.domain.usecase.SearchLocalFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateFoodUseCase
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.FOOD_DELETE_FAILED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.FOOD_NAME_REQUIRED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.FOOD_UPDATE_FAILED
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.shelfLifeExpiryDate
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.LocalFoodModel
import com.yh.fridgesoksok.presentation.model.Type
import com.yh.fridgesoksok.presentation.model.toDomain
import com.yh.fridgesoksok.presentation.model.toPresentation
import com.yh.fridgesoksok.presentation.model.withStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private const val MIN_SEARCH_LENGTH = 2
private const val DEFAULT_EXPIRY_WEEKS = 2L
private const val KEY_FOOD = "food"
private const val KEY_IS_EDIT_MODE = "isEditMode"
private const val FROZEN_WORD = "냉동"

@HiltViewModel
class EditFoodViewModel @Inject constructor(
    private val updateFoodUseCase: UpdateFoodUseCase,
    private val deleteFoodUseCase: DeleteFoodUseCase,
    private val searchLocalFoodsUseCase: SearchLocalFoodsUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // 현재 편집 중인 음식
    private val _food = MutableStateFlow<FoodModel?>(null)
    val food = _food.asStateFlow()

    // 편집 모드 여부
    private val _isEditMode = MutableStateFlow(false)
    val isEditMode = _isEditMode.asStateFlow()

    // 화면 상태
    private val _state = MutableStateFlow<EditFoodState>(EditFoodState.Success)
    val state = _state.asStateFlow()

    // 추천 검색어
    private val _suggestions = MutableStateFlow<List<LocalFoodModel>>(emptyList())
    val suggestions = _suggestions.asStateFlow()

    // 에러 메시지
    private val _errorMessage = MutableSharedFlow<Int>() // @StringRes
    val errorMessage = _errorMessage.asSharedFlow()

    // 음식 저장(또는 삭제) 완료 이벤트
    private val _foodSaved = MutableSharedFlow<Unit>()
    val foodSaved = _foodSaved.asSharedFlow()

    // 저장 중복 방지 플래그 (Thread-safe)
    private val _isSaving = MutableStateFlow(false)

    /**
     * 음식 데이터 초기화
     * @param food 편집할 음식 (null이면 새 음식 추가)
     * @param isEditMode true: 기존 음식 수정, false: 새 음식 추가
     */
    fun initializeFood(food: FoodModel?, isEditMode: Boolean) {
        // A configuration change (dark mode, rotation, font size) re-creates the screen and runs its
        // LaunchedEffect again with nothing left to pass, while this ViewModel survives: keep what is open
        if (_food.value != null) return

        _isEditMode.value = isEditMode
        _food.value = food ?: createDefaultFood()

        // SavedStateHandle에도 저장 (프로세스 종료 대비)
        savedStateHandle[KEY_FOOD] = _food.value
        savedStateHandle[KEY_IS_EDIT_MODE] = isEditMode

        _food.value?.let { lookUpShelfLifeHours(it) }
    }

    /**
     * 저장된 식품처럼 보관 시간을 모르는 식품은 이름으로 찾아 둔다 (신선식품 표, 이름 사전).
     * 날짜와 보관 장소는 바꾸지 않고, 나중에 냉동실로 옮기거나 꺼낼 때 날짜 계산에만 쓴다.
     */
    private fun lookUpShelfLifeHours(food: FoodModel) {
        if (food.itemName.isBlank() || food.shelfLifeHours != null || food.frozenShelfLifeHours != null) return
        viewModelScope.launch {
            val result = searchLocalFoodsUseCase(food.itemName).first { it !is Resource.Loading }
            val match = (result as? Resource.Success)?.data
                ?.firstOrNull { it.itemName.withoutSpaces() == food.itemName.withoutSpaces() }
                ?: return@launch
            val current = _food.value ?: return@launch
            // 조회하는 사이 사용자가 이름을 바꿨으면 버린다
            if (current.itemName != food.itemName || current.shelfLifeHours != null || current.frozenShelfLifeHours != null) {
                return@launch
            }
            val frozenName = match.itemName.contains(FROZEN_WORD)
            // 냉동실에 있는 포장 식품: 사전의 값 하나는 포장에 적힌 기간(대개 냉동 기준)이라 냉장 시간으로 쓰면 안 된다
            // (화면을 열 때 냉동이었으면, 조회가 끝나기 전에 사용자가 꺼냈더라도 마찬가지)
            val inFreezer = food.storage == Storage.FREEZER || current.storage == Storage.FREEZER
            // 냉동 시간이 사전 값과 같으면(냉동으로만 등록된 이름) 그 값도 냉장 시간으로 쓰지 않는다
            val onlyFreezerTime = match.frozenHours == null || match.frozenHours <= match.hours
            if (!frozenName && onlyFreezerTime && inFreezer) return@launch
            updateFoodField(
                current.copy(
                    shelfLifeHours = if (frozenName) null else match.hours,
                    frozenShelfLifeHours = if (frozenName) match.hours else match.frozenHours
                )
            )
        }
    }

    /**
     * 음식 저장 (서버에 전송 또는 결과 반환)
     */
    fun saveFood() {
        // 중복 저장 방지
        if (_isSaving.value) {
            return
        }

        val currentFood = _food.value ?: return

        // 유효성 검사
        if (currentFood.itemName.isBlank()) {
            viewModelScope.launch {
                _errorMessage.emit(FOOD_NAME_REQUIRED)
            }
            return
        }

        _isSaving.value = true

        if (_isEditMode.value) {
            // 편집 모드: 서버 업데이트
            updateFoodOnServer(currentFood)
        } else {
            // 추가 모드: 결과만 반환
            viewModelScope.launch {
                _foodSaved.emit(Unit)
                _isSaving.value = false
            }
        }
    }

    /**
     * 음식 삭제 (저장된 식품을 수정할 때만). 성공하면 저장과 같은 이벤트를 보내 홈으로 돌아간다.
     */
    fun deleteFood() {
        if (!_isEditMode.value || _isSaving.value) return
        val foodId = _food.value?.id?.takeIf { it.isNotBlank() } ?: return

        _isSaving.value = true
        deleteFoodUseCase(foodId).onEach { result ->
            when (result) {
                is Resource.Loading -> _state.value = EditFoodState.Uploading
                is Resource.Success -> if (result.data == true) {
                    _state.value = EditFoodState.Success
                    _isSaving.value = false
                    _foodSaved.emit(Unit)
                } else {
                    onDeleteFailed()
                }
                is Resource.Error -> onDeleteFailed()
            }
        }.launchIn(viewModelScope)
    }

    private suspend fun onDeleteFailed() {
        // 화면을 그대로 두고 다시 시도할 수 있게 한다
        _state.value = EditFoodState.Success
        _isSaving.value = false
        _errorMessage.emit(FOOD_DELETE_FAILED)
    }

    /**
     * 보관 장소 변경 (UI에서 호출). 냉동실에 넣거나 꺼낼 때 알고 있는 시간으로 날짜를 다시 계산한다.
     */
    fun changeStorage(storage: Storage) {
        _food.value?.let { updateFoodField(it.withStorage(storage)) }
    }

    /**
     * 소비기한을 직접 선택 (UI에서 호출). 사용자가 날짜를 정했으니 날짜 확인 안내는 내린다.
     */
    fun changeExpiryDate(date: LocalDate) {
        _food.value?.let {
            updateFoodField(
                it.copy(expiryDate = date.format(DateFormatter.yyyyMMdd), isDateCounted = false, needsDateCheck = false)
            )
        }
    }

    /**
     * 이름을 직접 입력 (UI에서 호출). 다른 식품이 되었을 수 있으니 이전 이름의 보관 시간은 버린다.
     * 아직 저장하지 않은 식품은 추천 보관도 버린다 (저장된 식품의 추천 보관은 저장할 때 정해져 바뀌지 않는다).
     */
    fun renameFood(name: String) {
        _food.value?.let {
            updateFoodField(
                it.copy(
                    itemName = name,
                    shelfLifeHours = null,
                    frozenShelfLifeHours = null,
                    chilledShelfLifeHours = null,
                    suggestedStorage = if (_isEditMode.value) it.suggestedStorage else null
                )
            )
        }
    }

    /**
     * 음식 정보 업데이트 (UI에서 호출)
     */
    fun updateFoodField(updatedFood: FoodModel) {
        _food.value = updatedFood
        savedStateHandle[KEY_FOOD] = updatedFood
    }

    /**
     * 추천 검색어 업데이트
     */
    fun onNameInputChanged(query: String) {
        if (query.length >= MIN_SEARCH_LENGTH) {
            searchLocalFoodsUseCase(query).onEach { result ->
                _suggestions.value = when (result) {
                    is Resource.Success -> result.data?.map { it.toPresentation() } ?: emptyList()
                    is Resource.Error -> emptyList()
                    is Resource.Loading -> _suggestions.value
                }
            }.launchIn(viewModelScope)
        }
    }

    /**
     * Applies a picked suggestion: name, category and an expiry date computed as for receipt items
     * (shelfLifeExpiryDate). A name with 냉동 moves the food to the freezer; in the freezer the date uses
     * the freezer time when the suggestion has one. Both times are kept for a later storage change.
     * An order's food counts from its start day (startDate), any other from today.
     * The date now belongs to the storage on screen, so that storage becomes the one a later change is
     * compared with. A kind nearly always sold frozen (usuallyFrozen: 김치만두, 볶음밥, 핫도그) arrives in the
     * freezer with its freezer time, like a name with 냉동, and keeps its fridge time for the switch back.
     * A fresh food the server keeps at room temperature (roomTemperature: 감자, 양파, 바나나) arrives as 실온
     * with the table's date, unless its name says 냉동; the user can still change it.
     * For a food not saved yet, a name with 냉동, such a kind or such a fresh food is the app's suggested
     * storage; other suggestions name no storage, so there is none.
     */
    fun selectSuggestion(suggestion: LocalFoodModel) {
        _food.value?.let { food ->
            val frozenName = suggestion.itemName.contains(FROZEN_WORD)
            // 거의 냉동으로만 파는 종류(만두, 볶음밥 ...)는 냉동으로 추천한다. 한 번 눌러 냉장으로 바꾸면 냉장 날짜가 된다
            val suggestsFreezer = frozenName || suggestion.usuallyFrozen
            val suggestsPantry = !suggestsFreezer && suggestion.roomTemperature
            val storage = when {
                suggestsFreezer -> Storage.FREEZER
                suggestsPantry -> Storage.PANTRY
                else -> food.storage
            }
            // 냉동으로 두는 식품에 값이 하나뿐이면(이름에 냉동, 또는 냉동 시간이 없는 포장 식품) 그 값은 냉동 시간으로만 쓴다
            // (냉동 시간이 사전 값과 같은 이름은 냉동으로만 등록된 식품이라 냉장 시간을 모른다)
            val onlyFreezerTime = frozenName ||
                (storage == Storage.FREEZER && (suggestion.frozenHours == null || suggestion.frozenHours <= suggestion.hours))
            val usualHours = if (onlyFreezerTime) null else suggestion.hours
            val frozenHours = if (onlyFreezerTime) suggestion.hours else suggestion.frozenHours
            val hours = (if (storage == Storage.FREEZER) frozenHours else usualHours) ?: suggestion.hours
            val startDay = food.startDate?.let { LocalDate.parse(it, DateFormatter.yyyyMMdd) } ?: LocalDate.now()
            updateFoodField(
                food.copy(
                    itemName = suggestion.itemName,
                    categoryId = suggestion.categoryId,
                    expiryDate = shelfLifeExpiryDate(hours, startDay).format(DateFormatter.yyyyMMdd),
                    isDateCounted = true,
                    storage = storage,
                    shelfLifeHours = usualHours,
                    frozenShelfLifeHours = frozenHours,
                    chilledShelfLifeHours = null,
                    needsDateCheck = false,
                    originalStorage = null,
                    originalExpiryDate = null,
                    isOriginalDateCounted = false,
                    suggestedStorage = when {
                        _isEditMode.value -> food.suggestedStorage
                        suggestsFreezer -> Storage.FREEZER
                        suggestsPantry -> Storage.PANTRY
                        else -> null
                    }
                )
            )
        }
        clearSuggestions()
    }

    /**
     * 추천 검색어 초기화
     */
    fun clearSuggestions() {
        _suggestions.value = emptyList()
    }

    /**
     * 기본 음식 데이터 생성
     */
    private fun createDefaultFood(): FoodModel {
        val today = LocalDate.now()
        val expiryDate = today.plusWeeks(DEFAULT_EXPIRY_WEEKS)

        return FoodModel(
            id = "",
            count = 1,
            fridgeId = "",
            itemName = "",
            categoryId = Type.Meat.id,
            createdAt = today.format(DateFormatter.yyyyMMdd),
            expiryDate = expiryDate.format(DateFormatter.yyyyMMdd)
        )
    }

    /**
     * 서버에 음식 업데이트
     */
    private fun updateFoodOnServer(food: FoodModel) {
        if (food.id.isBlank()) return

        updateFoodUseCase(food.toDomain()).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    _state.value = EditFoodState.Success
                    _isSaving.value = false
                    _foodSaved.emit(Unit)
                }
                is Resource.Loading -> {
                    _state.value = EditFoodState.Uploading
                }
                is Resource.Error -> {
                    _errorMessage.emit(FOOD_UPDATE_FAILED)
                    _isSaving.value = false
                    // 별도의 에러 스크린이 존재하지 않고, 재처리를 가능하도록 하기 위해 Success 세팅
                    _state.value = EditFoodState.Success
                }
            }
        }.launchIn(viewModelScope)
    }
}

private fun String.withoutSpaces() = replace(" ", "")
