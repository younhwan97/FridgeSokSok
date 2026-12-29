package com.yh.fridgesoksok.presentation.edit_food

import com.yh.fridgesoksok.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_FOOD
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_SOURCE
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.SOURCE_HOME
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ButtonText.DELETE
import com.yh.fridgesoksok.presentation.common.constants.StringResources.DialogMessages.DELETE_FOOD_CONFIRM
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.rememberActionCooldown
import com.yh.fridgesoksok.presentation.edit_food.comp.EditFoodBottomButton
import com.yh.fridgesoksok.presentation.edit_food.comp.EditFoodContent
import com.yh.fridgesoksok.presentation.edit_food.comp.EditFoodDateSelector
import com.yh.fridgesoksok.presentation.edit_food.comp.EditFoodNameSuggestion
import com.yh.fridgesoksok.presentation.edit_food.comp.EditFoodTopAppBar
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.theme.CustomErrorColor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun EditFoodScreen(
    navController: NavController,
    viewModel: EditFoodViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown(delayMillis = 1400)

    // ViewModel 상태
    val currentFood by viewModel.food.collectAsStateWithLifecycle()
    val isEditMode by viewModel.isEditMode.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle() // 화면 상태 (초기 Success, 변경 시 Uploading)
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle() // 추천 검색어

    // UI 상태
    var showDateSelectorDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val suggestionOffsetY = remember { mutableFloatStateOf(0f) }

    // 초기화
    LaunchedEffect(Unit) {
        val savedStateHandle = navController.previousBackStackEntry?.savedStateHandle
        val food = savedStateHandle?.get<FoodModel>(KEY_FOOD)
        val source = savedStateHandle?.get<String>(KEY_SOURCE)

        val isEdit = source == SOURCE_HOME
        viewModel.initializeFood(food, isEdit)

        // 사용 후 즉시 제거! (재사용 방지)
        savedStateHandle?.remove<FoodModel>(KEY_FOOD)
        savedStateHandle?.remove<String>(KEY_SOURCE)
    }

    // UploadViewModel 가져오기 (백스택 엔트리를 통해)
    val uploadViewModel = navController.previousBackStackEntry?.let {
        hiltViewModel<com.yh.fridgesoksok.presentation.upload.UploadViewModel>(
            viewModelStoreOwner = it
        )
    }

    // 저장 성공 시 네비게이션 - 한 번만 실행되도록
    var hasNavigated by remember { mutableStateOf(false) }

    // ViewModel 이벤트 구독 (병렬 처리)
    LaunchedEffect(Unit) {
        // 저장 성공 시 네비게이션
        launch {
            viewModel.foodSaved.collectLatest {
                if (hasNavigated) {
                    return@collectLatest
                }

                hasNavigated = true

                if (isEditMode) {
                    // 편집 모드 -> HomeScreen으로 복귀
                    navController.popBackStack(Screen.HomeScreen.route, inclusive = false)
                } else {
                    // 추가 모드 -> UploadViewModel에 직접 전달
                    currentFood?.let { food ->
                        uploadViewModel?.let { vm ->
                            // 중복 방지를 위해 고유 키 생성
                            val deduplicationKey = "${food.itemName}_${System.currentTimeMillis()}"
                            vm.addOrUpdateFood(food, deduplicationKey)
                        }
                    }
                    navController.popBackStack()
                }
            }
        }

        // 서버 처리 실패 시 스낵바 메시징
        launch {
            viewModel.errorMessage.collectLatest {
                snackbarHostState.showSnackbar(context.getString(it))
            }
        }
    }

    // 뒤로가기 처리
    BackHandler(enabled = canTrigger) {
        if (suggestions.isNotEmpty()) {
            viewModel.clearSuggestions()
        } else {
            triggerCooldown()
            navController.popBackStack()
        }
    }

    // 화면
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            EditFoodTopAppBar(
                title = if (isEditMode) stringResource(R.string.button_edit) else stringResource(R.string.title_add_food),
                isNavigationEnabled = canTrigger,
                onNavigationClick = {
                    triggerCooldown()
                    navController.popBackStack()
                },
                onDeleteClick = if (isEditMode) ({ showDeleteDialog = true }) else null
            )
        },
        snackbarHost = {
            Snackbar(
                modifier = Modifier.padding(vertical = 16.dp),
                snackBarHostState = snackbarHostState
            )
        },
        bottomBar = {
            EditFoodBottomButton(
                text = if (isEditMode) stringResource(R.string.button_edit) else stringResource(R.string.button_add),
                editFoodState = state,
                enabled = canTrigger,
                onClick = viewModel::saveFood
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            currentFood?.let { food ->
                EditFoodContent(
                    food = food,
                    nameError = false,
                    onFoodChange = viewModel::updateFoodField,
                    onNameChange = viewModel::renameFood,
                    onStorageChange = viewModel::changeStorage,
                    onDateEditRequest = { showDateSelectorDialog = true },
                    onSuggestionUpdate = viewModel::onNameInputChanged,
                    onSuggestionClear = viewModel::clearSuggestions,
                    onSuggestionAnchorPositioned = { coordinates ->
                        suggestionOffsetY.floatValue = coordinates.positionInRoot().y + coordinates.size.height
                    }
                )
            }
        }

        // 추천 검색어
        if (suggestions.isNotEmpty()) {
            EditFoodNameSuggestion(
                suggestions = suggestions,
                suggestionOffsetY = suggestionOffsetY.floatValue,
                onSuggestionSelected = viewModel::selectSuggestion
            )
        }

        // 날짜 선택 다이얼로그
        if (showDateSelectorDialog) {
            EditFoodDateSelector(
                selectedDate = LocalDate.parse(currentFood?.expiryDate, DateFormatter.yyyyMMdd),
                onDismissRequest = { showDateSelectorDialog = false },
                onConfirm = viewModel::changeExpiryDate
            )
        }

        // 삭제 확인 다이얼로그 (냉장고 목록의 삭제 확인과 같은 모양)
        if (showDeleteDialog) {
            ConfirmDialog(
                title = currentFood?.itemName?.ifBlank { null } ?: stringResource(DELETE),
                message = stringResource(DELETE_FOOD_CONFIRM),
                confirmText = stringResource(DELETE),
                confirmTextColor = CustomErrorColor,
                confirmContainerColor = MaterialTheme.colorScheme.errorContainer,
                onConfirm = {
                    showDeleteDialog = false
                    viewModel.deleteFood()
                },
                onDismiss = { showDeleteDialog = false }
            )
        }

        // Blocking 화면을 이용해 터치 제어
        if (state == EditFoodState.Uploading || !canTrigger) {
            BlockingLoadingOverlay(showLoading = false)
        }
    }
}