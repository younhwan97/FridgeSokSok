package com.yh.fridgesoksok.presentation.home

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import com.yh.fridgesoksok.presentation.share.SharedPictureViewModel
import com.yh.fridgesoksok.presentation.share.SharedPictureEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.common.comp.ReceiptNoticeDialog
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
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
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.theme.CustomGreyColor1
import com.yh.fridgesoksok.presentation.update.AppUpdateViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    sharedPictureViewModel: SharedPictureViewModel,
    homeViewModel: HomeViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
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
    // A picked receipt photo is being opened (the upload screen comes next)
    var isOpeningReceipt by remember { mutableStateOf(false) }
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
        isOpeningReceipt = true
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { uriToBitmap(context, uri) }
            // 공유 뷰모델 영수증 이미지 셋팅 후 Upload 화면으로 이동 (열 수 없는 사진이면 null: Upload 화면이 안내)
            sharedViewModel.setReceipt(bitmap, ReceiptSource.GALLERY)
            navController.navigate(Screen.UploadScreen.route)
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

    // In-app update (Play, flexible flow). Checked whenever the home screen comes to the front; Play's
    // dialog is shown at most once a day, and never over a starting receipt scan or the recipe wait.
    val updateDownloaded by appUpdateViewModel.updateDownloaded.collectAsStateWithLifecycle()
    val updateSnackbarHostState = remember { SnackbarHostState() }
    val updateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
    val sharedPicture by sharedPictureViewModel.picture.collectAsStateWithLifecycle()
    val isRecipeWait = recipeGenerationState == RecipeGenerationState.Loading
    val canPromptUpdate by rememberUpdatedState(!isRecipeWait && !isOpeningReceipt && receiptNotice == null && sharedPicture == null)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        // RESUMED: the home screen is the one on top (not the camera, upload or edit screens)
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch(start = CoroutineStart.UNDISPATCHED) {
                appUpdateViewModel.updatePrompt.collect { info ->
                    if (canPromptUpdate) appUpdateViewModel.startUpdate(info, updateLauncher)
                }
            }
            appUpdateViewModel.onHomeOpened()
        }
    }
    // A picture shared from another app goes the way of a picked one. It waits for a running recipe, a picture being
    // opened and an open notice
    val messageSnackbarHostState = remember { SnackbarHostState() }
    SharedPictureEffect(
        viewModel = sharedPictureViewModel,
        enabled = !isRecipeWait && !isOpeningReceipt && receiptNotice == null,
        snackbarHostState = messageSnackbarHostState,
        onPicture = {
            isFabExpanded = false
            showExpiryAlerts = false
            isOpeningReceipt = true
            sharedViewModel.setReceipt(it.bitmap, it.source)
            navController.navigate(Screen.UploadScreen.route)
        }
    )

    // Downloaded: "새 버전이 준비됐어요" with 다시 시작, until tapped; hidden during the recipe wait
    val showUpdateSnackbar = updateDownloaded && !isRecipeWait
    LaunchedEffect(showUpdateSnackbar) {
        if (showUpdateSnackbar) {
            val result = updateSnackbarHostState.showSnackbar(
                message = context.getString(R.string.update_ready),
                actionLabel = context.getString(R.string.update_restart),
                duration = SnackbarDuration.Indefinite
            )
            if (result == SnackbarResult.ActionPerformed) appUpdateViewModel.completeUpdate()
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
        snackbarHost = {
            // 8dp above the 추가 button: the Scaffold puts the pill right on top of it.
            // The update pill stays until tapped, so a message has a place of its own above it
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Snackbar(
                    modifier = Modifier.padding(bottom = 8.dp),
                    snackBarHostState = messageSnackbarHostState
                )
                Snackbar(
                    modifier = Modifier.padding(bottom = 8.dp),
                    snackBarHostState = updateSnackbarHostState
                )
            }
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
            ReceiptNoticeDialog(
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
