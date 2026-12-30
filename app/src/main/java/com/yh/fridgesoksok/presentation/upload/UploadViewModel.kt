package com.yh.fridgesoksok.presentation.upload

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.domain.usecase.AddFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UploadReceiptImageUseCase
import com.yh.fridgesoksok.presentation.common.extension.scaledToMaxSide
import com.yh.fridgesoksok.presentation.common.extension.toResizedJpegBytes
import com.yh.fridgesoksok.presentation.common.constants.HttpConstants.HTTP_OK
import com.yh.fridgesoksok.presentation.common.constants.HttpConstants.HTTP_TOO_MANY_REQUESTS
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.EXPIRY_DATE_CHECK_REQUIRED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.EXPIRY_INPUT_REQUIRED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.FOOD_ADD_FAILED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.RECEIPT_QUOTA_EXCEEDED
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import com.yh.fridgesoksok.presentation.model.countedFrom
import com.yh.fridgesoksok.presentation.model.needsPastDateLook
import com.yh.fridgesoksok.presentation.model.toDomain
import com.yh.fridgesoksok.presentation.model.toPresentation
import com.yh.fridgesoksok.presentation.model.withStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.UUID
import javax.inject.Inject


@HiltViewModel
class UploadViewModel @Inject constructor(
    private val loadUserUseCase: LoadUserUseCase,
    private val addFoodsUseCase: AddFoodsUseCase,
    private val uploadReceiptImageUseCase: UploadReceiptImageUseCase,
    private val scanFailureReporter: ScanFailureReporter,
) : ViewModel() {

    // 화면 상태
    private val _state = MutableStateFlow<UploadState>(UploadState.Success)
    val state = _state.asStateFlow()

    // 인식에 사용한 사진들 (결과와 비교하는 미리보기용, 축소본)
    private val _receiptPreviews = MutableStateFlow<List<Bitmap>>(emptyList())
    val receiptPreviews = _receiptPreviews.asStateFlow()

    // 인식 실패 사유 (목록 자리에 문구와 다시 시도 버튼을 보여줌). 실패가 없으면 null
    private val _scanFailure = MutableStateFlow<ScanFailure?>(null)
    val scanFailure = _scanFailure.asStateFlow()

    // Where the pictures of the latest scan came from (decides the line and the buttons of a failure)
    private val _scanSource = MutableStateFlow(ReceiptSource.CAMERA)
    val scanSource = _scanSource.asStateFlow()

    // Whether the pictures of the failed scan are still here to be sent again
    private val _canRetryScan = MutableStateFlow(false)
    val canRetryScan = _canRetryScan.asStateFlow()

    // 다시 시도에 쓰는 사진들 (서버에 보낸 JPEG 과 미리보기). 인식에 성공하거나 화면을 떠날 때까지 보관
    private var pendingImages: List<ByteArray> = emptyList()
    private var pendingPreviews: List<Bitmap> = emptyList()

    // Pictures the running scan goes without. Kept until the screen has read it, so none is left out in silence
    private val _skippedPictures = Channel<SkippedPictures>(Channel.BUFFERED)
    val skippedPictures = _skippedPictures.receiveAsFlow()

    // 업로드할 음식 목록
    private val _newFoods = MutableStateFlow<List<FoodModel>>(emptyList())
    val newFoods = _newFoods.asStateFlow()

    // One choice for the whole list, later scans too: count shelf lives from the day the order arrived, or from today
    private val _countsFromArrival = MutableStateFlow(true)
    val countsFromArrival = _countsFromArrival.asStateFlow()

    // EditFood에서 추가된 식품 큐 (중복 추가 방지, Thread-safe)
    private val processedFoodIds = Collections.synchronizedSet(mutableSetOf<String>())

    // 에러 메시지
    private val _errorMessage = MutableSharedFlow<Int>() // @StringRes
    val errorMessage = _errorMessage.asSharedFlow()

    // 식품 추가 완료 이벤트 (추가된 식품 개수)
    private val _foodsAdded = MutableSharedFlow<Int>()
    val foodsAdded = _foodsAdded.asSharedFlow()

    /**
     * 음식 추가 또는 업데이트
     * - ID가 있고 기존 리스트에 존재하면 → 업데이트
     * - ID가 없거나 리스트에 없으면 → 새로 추가
     */
    fun addOrUpdateFood(editedFood: FoodModel, deduplicationKey: String? = null) {
        // 편집 화면을 거친 항목은 사용자가 소비기한을 확인한 것으로 간주
        val food = editedFood.copy(
            needsExpiryInput = false,
            needsLabelCheck = false,
            needsDateCheck = false,
            dateStandIn = false,
            seenDate = editedFood.expiryDate
        )

        // 중복 추가 방지 (deduplicationKey가 있는 경우)
        if (deduplicationKey != null) {
            if (processedFoodIds.contains(deduplicationKey)) {
                return
            }
            processedFoodIds.add(deduplicationKey)
        }

        _newFoods.update { currentList ->
            val existingIndex = currentList.indexOfFirst {
                it.id == food.id && food.id.isNotBlank()
            }

            if (existingIndex >= 0) {
                // 기존 항목 업데이트
                currentList.toMutableList().apply {
                    set(existingIndex, food)
                }
            } else {
                // 새 항목 추가 (UUID 생성)
                val newFood = if (food.id.isBlank()) {
                    food.copy(id = UUID.randomUUID().toString())
                } else {
                    food
                }
                currentList + newFood
            }
        }
    }

    /**
     * 사진(최대 3장)을 한 번의 인식으로 업로드
     */
    fun uploadReceiptImages(pictures: ReceiptPictures) {
        if (pictures.bitmaps.isEmpty()) return showUnreadable(pictures.source)
        viewModelScope.launch {
            _state.value = UploadState.Loading
            // The camera screen may still be drawing its photo; pictures from elsewhere are on no screen
            val canRecycle = pictures.source != ReceiptSource.CAMERA
            // 리사이즈/인코딩은 메인 스레드를 막지 않도록 Default 디스패처에서 수행
            val ready = withContext(Dispatchers.Default) {
                pictures.bitmaps.readyForScan { bitmap ->
                    ReadyPicture(bitmap.toResizedJpegBytes(), bitmap.scaledForPreview())
                        .also { if (canRecycle && it.preview !== bitmap) bitmap.recycle() }
                }
            }
            if (ready.isEmpty()) {
                _state.value = UploadState.Success
                showUnreadable(pictures.source)
                return@launch
            }
            val notOpened = pictures.notOpened + pictures.bitmaps.size - ready.size
            if (pictures.isCut || notOpened > 0) _skippedPictures.send(SkippedPictures(pictures.isCut, notOpened))
            scanReceipt(ready.map { it.image }, ready.map { it.preview }, pictures.source)
        }
    }

    /** No picture could be opened: the same line as one that read nothing. Nothing is sent, the list stays. */
    private fun showUnreadable(source: ReceiptSource) {
        clearPendingReceipt()
        _scanSource.value = source
        _scanFailure.value = ScanFailure.EMPTY
    }

    /**
     * 인식에 실패한 사진들을 모두 그대로 다시 보냄
     */
    fun retryScan() {
        // 연타 방지: 이미 인식 중이면 무시 (Loading 이 오기 전 두 번째 탭도 막도록 즉시 상태 변경)
        if (_state.value == UploadState.Loading) return
        if (pendingImages.isEmpty()) return
        _state.value = UploadState.Loading
        scanReceipt(pendingImages, pendingPreviews, _scanSource.value)
    }

    /**
     * JPEG 으로 바꾼 사진들을 서버에 한 번에 보내 인식. 실패하면 [retryScan] 이 다시 보낼 수 있게 사진을 보관
     */
    @VisibleForTesting
    internal fun scanReceipt(
        images: List<ByteArray>,
        previews: List<Bitmap> = emptyList(),
        source: ReceiptSource = ReceiptSource.CAMERA
    ) {
        pendingImages = images
        _canRetryScan.value = true
        pendingPreviews = previews
        _scanSource.value = source
        _state.value = UploadState.Loading

        uploadReceiptImageUseCase(images).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    // 이름이 빈 항목은 매핑에서 빠지므로, 매핑한 뒤에 남은 항목이 있는지로 판단
                    val mappedFoods = result.data.orEmpty().toUploadFoods(fromArrival = _countsFromArrival.value)
                    if (mappedFoods.isNotEmpty()) {
                        _newFoods.update { it + mappedFoods }
                        _receiptPreviews.value = previews
                        clearPendingReceipt()
                        _scanFailure.value = null
                        savingHoldMessage(mappedFoods)?.let { _errorMessage.emit(it) }
                    } else {
                        _scanFailure.value = ScanFailure.EMPTY
                        scanFailureReporter.report(ScanFailureReporter.OUTCOME_EMPTY, HTTP_OK)
                    }
                    _state.value = UploadState.Success
                }

                is Resource.Loading -> {
                    _state.value = UploadState.Loading
                }

                is Resource.Error -> {
                    val isNetworkError = result.status == Resource.STATUS_NETWORK_ERROR
                    if (result.status == HTTP_TOO_MANY_REQUESTS) {
                        // 횟수 소진은 다시 보내도 같은 결과이므로 안내만 하고 사진을 보관하지 않음 (예상된 결과라 실패로 기록하지 않음)
                        clearPendingReceipt()
                        _scanFailure.value = null
                        _errorMessage.emit(RECEIPT_QUOTA_EXCEEDED)
                    } else if (isNetworkError) {
                        _scanFailure.value = ScanFailure.NETWORK
                        scanFailureReporter.report(ScanFailureReporter.OUTCOME_NETWORK, null)
                    } else {
                        _scanFailure.value = ScanFailure.SERVER
                        scanFailureReporter.report(ScanFailureReporter.OUTCOME_HTTP, result.status)
                    }
                    // 별도의 에러 스크린이 존재하지 않고, 재처리를 가능하도록 하기 위해 Success 세팅
                    _state.value = UploadState.Success
                }
            }
        }.launchIn(viewModelScope)
    }

    /** What to tell the user about foods that cannot be saved yet: one message, a missing date before a past one. */
    @StringRes
    private fun savingHoldMessage(foods: List<FoodModel>): Int? = when {
        foods.any { it.needsExpiryInput } -> EXPIRY_INPUT_REQUIRED
        foods.any { it.needsPastDateLook() } -> EXPIRY_DATE_CHECK_REQUIRED
        else -> null
    }

    private fun clearPendingReceipt() {
        pendingImages = emptyList()
        _canRetryScan.value = false
        pendingPreviews = emptyList()
    }

    /**
     * 식품 목록 서버에 추가
     */
    fun addFoods() {
        // 연타 방지: 이미 업로드 중이면 무시 (Loading 이 오기 전 두 번째 탭도 막도록 즉시 상태 변경)
        if (_state.value == UploadState.Uploading) return
        // The button is already off for these; a date can still turn past at midnight while the list is open
        savingHoldMessage(_newFoods.value)?.let { message ->
            viewModelScope.launch { _errorMessage.emit(message) }
            return
        }
        _state.value = UploadState.Uploading
        val fridgeId = loadUserUseCase().defaultFridgeId

        addFoodsUseCase(fridgeId, _newFoods.value.map { it.toDomain() }).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val foodModel = result.data?.map { it.toPresentation() }
                    if (foodModel != null) {
                        viewModelScope.launch {
                            _foodsAdded.emit(foodModel.size)
                        }
                    } else {
                        _errorMessage.emit(FOOD_ADD_FAILED)
                        _state.value = UploadState.Success
                    }
                }

                is Resource.Loading -> {
                    _state.value = UploadState.Uploading
                }

                is Resource.Error -> {
                    _errorMessage.emit(FOOD_ADD_FAILED)
                    // 별도의 에러 스크린이 존재하지 않고, 재처리를 가능하도록 하기 위해 Success 세팅
                    _state.value = UploadState.Success
                }
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 특정 음식의 수량 업데이트
     */
    fun updateCount(id: String, update: (Int) -> Int) {
        _newFoods.update { list ->
            list.map { food ->
                if (food.id == id) food.copy(count = update(food.count)) else food
            }
        }
    }

    /**
     * 보관 장소 변경 (냉동실로 옮기면 알고 있는 냉동 시간으로 날짜를 다시 계산)
     */
    fun changeStorage(id: String, storage: Storage) {
        _newFoods.update { list ->
            list.map { food ->
                if (food.id == id) food.withStorage(storage) else food
            }
        }
    }

    /**
     * Changes the day the dates are counted from, for every food on the list that came with an arrival day.
     */
    fun changeCountStart(fromArrival: Boolean) {
        _countsFromArrival.value = fromArrival
        _newFoods.update { list -> list.map { it.countedFrom(arrival = fromArrival) } }
    }

    /**
     * 음식 삭제
     */
    fun deleteFood(id: String) {
        _newFoods.update { list ->
            list.filterNot { food -> food.id == id }
        }
    }
}

/** Pictures handed over that a scan goes without: those beyond the limit ([isCut]) and those that did not open. */
data class SkippedPictures(val isCut: Boolean, val notOpened: Int)

/** A picture as it is sent (JPEG) and as it is shown. */
internal class ReadyPicture(val image: ByteArray, val preview: Bitmap)

/** Makes the pictures ready one after another. One there is no memory for is left out, so the others still go. */
internal fun List<Bitmap>.readyForScan(prepare: (Bitmap) -> ReadyPicture): List<ReadyPicture> = mapNotNull { bitmap ->
    try {
        prepare(bitmap)
    } catch (_: OutOfMemoryError) {
        null
    }
}

// 미리보기는 화면에서 확대해 볼 정도면 충분하므로 긴 변 1600px 로 축소 (메모리 절약)
private const val RECEIPT_PREVIEW_MAX_SIDE = 1600

private fun Bitmap.scaledForPreview(): Bitmap = scaledToMaxSide(RECEIPT_PREVIEW_MAX_SIDE)
