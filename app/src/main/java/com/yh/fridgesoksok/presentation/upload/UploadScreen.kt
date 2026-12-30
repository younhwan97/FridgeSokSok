package com.yh.fridgesoksok.presentation.upload

import com.yh.fridgesoksok.presentation.share.SharedPictureViewModel
import com.yh.fridgesoksok.presentation.share.SharedPictureEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.SharedViewModel
import com.yh.fridgesoksok.presentation.common.comp.BlockingLoadingOverlay
import com.yh.fridgesoksok.presentation.common.comp.Snackbar
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_FOOD
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_SOURCE
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.KEY_ADDED_FOOD_COUNT
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.MIN_COUNT
import com.yh.fridgesoksok.presentation.common.constants.NavigationConstants.SOURCE_UPLOAD
import com.yh.fridgesoksok.presentation.common.util.rememberActionCooldown
import com.yh.fridgesoksok.presentation.common.util.openPictures
import com.yh.fridgesoksok.presentation.common.util.rememberGalleryPickerLauncher
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.model.holdsSaving
import com.yh.fridgesoksok.presentation.upload.comp.UploadAnalyzingReceipt
import com.yh.fridgesoksok.presentation.upload.comp.UploadReceiptPreviewDialog
import com.yh.fridgesoksok.presentation.upload.comp.UploadBottomButton
import com.yh.fridgesoksok.presentation.upload.comp.UploadItemListSection
import com.yh.fridgesoksok.presentation.upload.comp.UploadTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UploadScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    sharedPictureViewModel: SharedPictureViewModel,
    viewModel: UploadViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    // 중복처리 제어
    val (canTrigger, triggerCooldown) = rememberActionCooldown(delayMillis = 1400)

    // ViewModel 상태 구독
    val uploadState by viewModel.state.collectAsStateWithLifecycle()
    val newFoods by viewModel.newFoods.collectAsStateWithLifecycle() // 업로드할 음식 목록
    val receiptPreviews by viewModel.receiptPreviews.collectAsStateWithLifecycle() // 원본 사진 미리보기
    val scanFailure by viewModel.scanFailure.collectAsStateWithLifecycle() // 인식 실패 사유 (없으면 null)
    val scanSource by viewModel.scanSource.collectAsStateWithLifecycle() // 인식한 사진의 출처 (카메라, 갤러리)
    val canRetryScan by viewModel.canRetryScan.collectAsStateWithLifecycle() // 실패한 사진을 다시 보낼 수 있는지
    val countsFromArrival by viewModel.countsFromArrival.collectAsStateWithLifecycle() // 소비기한을 도착일부터 계산할지
    var showReceipt by remember { mutableStateOf(false) }

    // SharedViewModel 상태 구독
    val receipt by sharedViewModel.receipt.collectAsStateWithLifecycle() // 영수증 이미지 (Camera/Gallery에서 셋팅)

    // 다른 사진 올리기: 고른 사진을 처음 올릴 때와 같은 길로 보냄 (디코딩은 메인 스레드를 막지 않도록 IO 에서)
    val scope = rememberCoroutineScope()
    var isOpeningPicture by remember { mutableStateOf(false) }
    val launchGallery = rememberGalleryPickerLauncher { uris ->
        isOpeningPicture = true
        scope.launch {
            sharedViewModel.setReceipt(
                withContext(Dispatchers.IO) { openPictures(context, uris, ReceiptSource.GALLERY) }
            )
            isOpeningPicture = false
        }
    }

    // Camera/Gallery -> Upload 이미지 전달 후 OCR 처리
    LaunchedEffect(receipt) {
        receipt?.let {
            // SharedViewModel로 전달된 이미지(Bitmap)를 서버에 업로드하여 OCR 수행
            viewModel.uploadReceiptImages(it)
            // 상태 초기화
            sharedViewModel.clearReceipt()
        }
    }

    // Pictures shared from another app are a further scan here: the list stays and the new foods are added to it.
    // They wait while a scan or a save is running (after a save the home screen takes them)
    SharedPictureEffect(
        viewModel = sharedPictureViewModel,
        enabled = uploadState == UploadState.Success && !isOpeningPicture && receipt == null,
        snackbarHostState = snackbarHostState,
        onPictures = {
            showReceipt = false
            sharedViewModel.setReceipt(it)
        }
    )

    // ViewModel 이벤트 구독 (병렬 처리)
    LaunchedEffect(Unit) {
        // 식품 등록 성공 시 Home 화면으로 이동
        launch {
            viewModel.foodsAdded.collectLatest { count ->
                // 냉장고 화면에서 완료 안내를 띄우도록 개수 전달
                runCatching { navController.getBackStackEntry(Screen.HomeScreen.route) }
                    .getOrNull()?.savedStateHandle?.set(KEY_ADDED_FOOD_COUNT, count)
                navController.popBackStack(Screen.HomeScreen.route, inclusive = false)
            }
        }

        // 서버처리 실패 시 스낵바 메시징
        launch {
            viewModel.errorMessage.collectLatest {
                snackbarHostState.showSnackbar(context.getString(it).withSentenceBreak())
            }
        }

        // Pictures the scan goes without, said one after the other (a message of the scan itself waits for its turn)
        launch {
            viewModel.skippedPictures.collect { skipped ->
                if (skipped.isCut) {
                    val message = context.getString(R.string.info_pictures_cut, MAX_SCAN_PICTURES)
                    snackbarHostState.showSnackbar(message.withSentenceBreak())
                }
                if (skipped.notOpened > 0) {
                    val message = context.getString(R.string.info_pictures_not_opened, skipped.notOpened)
                    snackbarHostState.showSnackbar(message.withSentenceBreak())
                }
            }
        }
    }

    // 화면
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            UploadTopAppBar(
                isNavigationEnabled = canTrigger,
                onNavigationClick = {
                    triggerCooldown()
                    navController.popBackStack()
                },
                onActionClick = {
                    navigateToEditFood(
                        navController = navController,
                        food = null
                    )
                }
            )
        },
        snackbarHost = {
            Snackbar(
                // 8dp above the button, which is drawn 12dp above its slot (UploadBottomButton)
                modifier = Modifier.padding(bottom = 20.dp),
                snackBarHostState = snackbarHostState
            )
        },
        bottomBar = {
            UploadBottomButton(
                uploadState = uploadState,
                // 소비기한 확인이 필요한 항목이 남아 있으면 추가 불가
                enabled = newFoods.isNotEmpty() && newFoods.none { it.holdsSaving() } && canTrigger,
                onClick = {
                    viewModel.addFoods()
                }
            )
        }
    ) { innerPadding ->
        UploadItemListSection(
            innerPadding = innerPadding,
            foods = newFoods,
            receiptPreviews = receiptPreviews,
            onReceiptClick = { showReceipt = true },
            onEdit = { food ->
                navigateToEditFood(
                    navController = navController,
                    food = food
                )
            },
            onDelete = viewModel::deleteFood,
            onStorageChange = viewModel::changeStorage,
            onIncrease = { id ->
                viewModel.updateCount(id) { count -> count + 1 }
            },
            onDecrease = { id ->
                viewModel.updateCount(id) { count ->
                    if (count > MIN_COUNT) count - 1 else count
                }
            },
            countsFromArrival = countsFromArrival,
            onCountStartChange = viewModel::changeCountStart,
            scanFailure = scanFailure,
            scanSource = scanSource,
            canRetryScan = canRetryScan,
            onScanFailureAction = { action ->
                when (action) {
                    ScanFailureAction.RETRY -> viewModel.retryScan()
                    // 다시 찍기: 들어온 카메라 화면으로 돌아감
                    ScanFailureAction.RETAKE -> if (canTrigger) {
                        triggerCooldown()
                        navController.popBackStack()
                    }
                    ScanFailureAction.PICK_ANOTHER -> if (canTrigger) {
                        triggerCooldown()
                        launchGallery()
                    }
                }
            }
        )

        // 원본 영수증 크게 보기
        if (showReceipt && receiptPreviews.isNotEmpty()) {
            UploadReceiptPreviewDialog(
                receipts = receiptPreviews,
                onDismiss = { showReceipt = false }
            )
        }

        // 로딩 or 업로딩 상태일 때 Blocking 화면을 이용해 터치 제어
        when (uploadState) {
            UploadState.Loading -> UploadAnalyzingReceipt()
            UploadState.Uploading -> BlockingLoadingOverlay(showLoading = false)
            else -> if (isOpeningPicture) BlockingLoadingOverlay(showLoading = false)
        }
    }
}

/**
 * EditFood 화면으로 네비게이션
 */
private fun navigateToEditFood(
    navController: NavController,
    food: FoodModel?
) {
    navController.currentBackStackEntry?.savedStateHandle?.apply {
        set(KEY_FOOD, food)
        set(KEY_SOURCE, SOURCE_UPLOAD)
    }
    navController.navigate(Screen.EditFoodScreen.route)
}
