package com.yh.fridgesoksok.presentation.home

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_FOOD
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_SOURCE
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.SOURCE_HOME
import com.yh.fridgesoksok.presentation.expiry.ExpiryAlertSheet
import com.yh.fridgesoksok.presentation.common.util.rememberActionCooldown
import com.yh.fridgesoksok.presentation.common.util.rememberCameraLauncher
import com.yh.fridgesoksok.presentation.common.util.rememberGalleryPickerLauncher
import com.yh.fridgesoksok.presentation.common.util.rememberNotificationPermissionLauncher
import com.yh.fridgesoksok.presentation.common.util.uriToBitmap
import com.yh.fridgesoksok.presentation.fridge.RecipeGenerationState
import com.yh.fridgesoksok.presentation.home.comp.HomeBottomBar
import com.yh.fridgesoksok.presentation.home.comp.HomeFabBar
import com.yh.fridgesoksok.presentation.home.comp.HomeFabOverlay
import com.yh.fridgesoksok.presentation.home.comp.HomeGeneratingRecipe
import com.yh.fridgesoksok.presentation.home.comp.HomeNavGraph
import com.yh.fridgesoksok.presentation.home.comp.HomeTopAppBar
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    homeViewModel: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val systemUiController = rememberSystemUiController()

    // 하단 바 색상 설정
    SideEffect {
        systemUiController.setNavigationBarColor(CustomGreyColor1)
    }

    // Home 라우팅 (Fridge, Recipe, Account)
    val homeNavController = rememberNavController()
    val currentRoute = homeNavController.currentBackStackEntryAsState().value?.destination?.route
        ?: Screen.FridgeTab.route

    // ViewModel 상태 구독
    val homeUiMode by homeViewModel.uiMode.collectAsStateWithLifecycle() // HomeUI 모드 (Default, Recipe 재료선택)
    val recipeGenerationState by homeViewModel.recipeGenerationState.collectAsStateWithLifecycle() // 레시피 생성 상태
    val isRecipeGenerationAvailable by homeViewModel.isRecipeGenerationAvailable.collectAsStateWithLifecycle() // 레시피 생성 API 사용 가능 여부
    val recipeRemaining by homeViewModel.recipeRemaining.collectAsStateWithLifecycle() // 오늘 남은 레시피 생성 횟수
    val receiptRemaining by homeViewModel.receiptRemaining.collectAsStateWithLifecycle() // 오늘 남은 영수증 인식 횟수

    val expiryAlerts by homeViewModel.expiryAlerts.collectAsStateWithLifecycle() // 소비기한 알림함 (🔔)
    val receiptNotice by homeViewModel.receiptNotice.collectAsStateWithLifecycle() // one-time receipt notice

    // UI 상태
    var isFabExpanded by remember { mutableStateOf(false) }
    var showExpiryAlerts by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown()

    // 알림, 갤러리, 카메라 런처
    val launchNotification = rememberNotificationPermissionLauncher(context) { }
    val launchCamera = rememberCameraLauncher(context) {
        navController.navigate(Screen.CameraScreen.route)
    }
    // 사진 선택기에서 이미 골랐으므로 확인 없이 바로 업로드 (디코딩은 메인 스레드를 막지 않도록 IO 에서)
    val launchGallery = rememberGalleryPickerLauncher { uri ->
        isFabExpanded = false
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { uriToBitmap(context, uri) }
            if (bitmap != null) {
                // 공유 뷰모델 영수증 이미지 셋팅 후 Upload 화면으로 이동
                sharedViewModel.setReceipt(bitmap)
                navController.navigate(Screen.UploadScreen.route)
            }
        }
    }

    // Open the camera or the photo picker once the receipt notice allows it
    val currentLaunchCamera by rememberUpdatedState(launchCamera)
    val currentLaunchGallery by rememberUpdatedState(launchGallery)
    LaunchedEffect(Unit) {
        homeViewModel.receiptScanLaunch.collect { source ->
            when (source) {
                ReceiptScanSource.CAMERA -> currentLaunchCamera()
                ReceiptScanSource.GALLERY -> currentLaunchGallery()
            }
        }
    }

    // 홈 진입 시(영수증 인식 후 돌아올 때 포함) 남은 사용 횟수 갱신
    LaunchedEffect(Unit) {
        homeViewModel.refreshApiUsage()
    }

    // 알림 권한 요청
    LaunchedEffect(Unit) {
        launchNotification()
    }

    // 화면 변경 시 UI 모드 리셋
    LaunchedEffect(currentRoute) {
        homeViewModel.resetUiMode()
    }

    // 뒤로가기 처리
    BackHandler(isFabExpanded || homeUiMode == HomeUiMode.RECIPE_SELECT) {
        when {
            // FAB 오픈 상태에서 뒤로가기 시 FAB 닫기
            isFabExpanded -> isFabExpanded = false
            // 레시피 재료선택 모드에서 뒤로가기 시 HomeUI 모드 리셋
            homeUiMode == HomeUiMode.RECIPE_SELECT -> homeViewModel.resetUiMode()
        }
    }

    // 화면
    Scaffold(
        topBar = {
            HomeTopAppBar(
                mode = homeUiMode,
                currentRoute = currentRoute,
                recipeGenerationState = recipeGenerationState,
                recipeRemaining = recipeRemaining,
                expiryAlertCount = expiryAlerts.count,
                onClickExpiryBell = { showExpiryAlerts = true },
                onClickAiRecipeBtn = { homeViewModel.updateToRecipeUiMode() },
                onClickNavigationBtn = {
                    homeViewModel.updateToDefaultUiMode()
                    homeViewModel.triggerDeselectAll()
                },
                onClickSelectAll = homeViewModel::triggerSelectAll,
                onClickDeselectAll = homeViewModel::triggerDeselectAll
            )
        },
        bottomBar = {
            HomeBottomBar(
                mode = homeUiMode,
                currentRoute = currentRoute,
                homeNavController = homeNavController,
                recipeGenerationState = recipeGenerationState,
                isRecipeGenerationAvailable = isRecipeGenerationAvailable,
                onClickGenerateRecipe = homeViewModel::triggerGenerateRecipe,
                onClickGenerateRecipeFromFridge = homeViewModel::triggerGenerateRecipeFromFridge
            )
        },
        floatingActionButton = {
            HomeFabBar(
                mode = homeUiMode,
                currentRoute = currentRoute,
                isFabMenuExpanded = isFabExpanded,
                onToggleFab = { isFabExpanded = !isFabExpanded },
                onCaptureClick = {
                    triggerCooldown()
                    homeViewModel.requestReceiptScan(ReceiptScanSource.CAMERA)
                },
                onUploadClick = {
                    triggerCooldown()
                    homeViewModel.requestReceiptScan(ReceiptScanSource.GALLERY)
                },
                onManualClick = {
                    triggerCooldown()
                    navController.navigate(Screen.UploadScreen.route)
                },
                receiptRemaining = receiptRemaining
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            HomeNavGraph(
                mode = homeUiMode,
                homeNavController = homeNavController,
                navController = navController,
                homeViewModel = homeViewModel,
                sharedViewModel = sharedViewModel
            )
        }

        // FAB 오버레이
        if (isFabExpanded) {
            HomeFabOverlay(
                currentRoute = currentRoute,
                onClickFabOverlay = { isFabExpanded = false }
            )
        }

        // 소비기한 알림함 (식품을 누르면 수정 화면으로)
        if (showExpiryAlerts) {
            ExpiryAlertSheet(
                alerts = expiryAlerts,
                onClickFood = { food ->
                    showExpiryAlerts = false
                    navController.currentBackStackEntry?.savedStateHandle?.apply {
                        set(KEY_FOOD, food)
                        set(KEY_SOURCE, SOURCE_HOME)
                    }
                    navController.navigate(Screen.EditFoodScreen.route)
                },
                onDismiss = { showExpiryAlerts = false }
            )
        }

        // One-time notice before the first receipt scan: what is sent to Naver and OpenAI
        if (receiptNotice != null) {
            ConfirmDialog(
                title = stringResource(R.string.dialog_receipt_notice_title),
                message = stringResource(R.string.dialog_receipt_notice),
                confirmText = stringResource(R.string.button_confirm),
                dismissText = stringResource(R.string.button_cancel),
                onConfirm = homeViewModel::confirmReceiptNotice,
                onDismiss = homeViewModel::dismissReceiptNotice
            )
        }

        // 레시피 생성 오버레이
        if (recipeGenerationState == RecipeGenerationState.Loading) {
            HomeGeneratingRecipe()
        }

        // Blocking 화면을 이용해 터치 제어
        if (!canTrigger) {
            BlockingLoadingOverlay(showLoading = false)
        }
    }
}
