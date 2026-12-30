package com.yh.fridgesoksok.presentation.upload

import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.PICTURE_RECOGNITION_FAILED
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.EXPIRY_DATE_CHECK_REQUIRED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.EXPIRY_INPUT_REQUIRED
import com.yh.fridgesoksok.presentation.model.holdsSaving
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.data.repository.FakeFoodRepository
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.model.Receipt
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.domain.model.User
import com.yh.fridgesoksok.domain.usecase.AddFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UploadReceiptImageUseCase
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.RECEIPT_QUOTA_EXCEEDED
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.ReceiptSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.shelfLifeExpiryDate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UploadViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: UploadViewModel
    private lateinit var fakeScanFailureReporter: FakeScanFailureReporter
    private lateinit var fakeFoodRepository: FakeFoodRepository
    private lateinit var fakeUserRepository: FakeUserRepository

    @Before
    fun setUp() {
        fakeFoodRepository = FakeFoodRepository()
        fakeUserRepository = FakeUserRepository()
        fakeScanFailureReporter = FakeScanFailureReporter()

        // 테스트용 사용자 설정
        runBlocking {
            fakeUserRepository.saveUser(
                User(
                    id = "test-user",
                    accessToken = "test-token",
                    refreshToken = "test-refresh",
                    username = "Test User",
                    accountType = "KAKAO",
                    defaultFridgeId = "test-fridge"
                )
            ).first()
        }

        viewModel = UploadViewModel(
            loadUserUseCase = LoadUserUseCase(fakeUserRepository),
            addFoodsUseCase = AddFoodsUseCase(fakeFoodRepository),
            uploadReceiptImageUseCase = UploadReceiptImageUseCase(fakeFoodRepository),
            scanFailureReporter = fakeScanFailureReporter
        )
    }

    @Test
    fun `초기 상태는 Success여야 한다`() {
        assertEquals(UploadState.Success, viewModel.state.value)
    }

    @Test
    fun `초기 음식 목록은 비어있어야 한다`() {
        assertEquals(0, viewModel.newFoods.value.size)
    }

    @Test
    fun `음식을 추가하면 목록에 추가되어야 한다`() {
        val food = FoodModel(
            id = "",
            itemName = "사과",
            count = 1,
            expiryDate = "2025-12-31",
            categoryId = 1,
            fridgeId = "test-fridge",
            createdAt = "2025-01-01"
        )

        viewModel.addOrUpdateFood(food)

        assertEquals(1, viewModel.newFoods.value.size)
        assertEquals("사과", viewModel.newFoods.value.first().itemName)
    }

    @Test
    fun `편집 화면을 거친 항목은 소비기한 입력 필요 표시가 해제되어야 한다`() {
        // Given: 미매칭 항목이 목록에 있음
        val unmatched = FoodModel(
            id = "receipt-1",
            itemName = "삼다수",
            count = 2,
            expiryDate = "20261108",
            categoryId = 1,
            fridgeId = "",
            createdAt = "20261108",
            needsExpiryInput = true
        )
        viewModel.addOrUpdateFood(unmatched)

        // When: 편집 화면에서 날짜를 정하고 돌아옴
        viewModel.addOrUpdateFood(unmatched.copy(expiryDate = "20271108"))

        // Then
        val food = viewModel.newFoods.value.single()
        assertEquals("20271108", food.expiryDate)
        assertFalse(food.needsExpiryInput)
    }

    @Test
    fun `편집 화면을 거친 항목은 포장 확인 표시도 해제되어야 한다`() {
        val labelFood = FoodModel(
            id = "receipt-2",
            itemName = "서울우유",
            count = 1,
            expiryDate = "20270328",
            categoryId = 6,
            fridgeId = "",
            createdAt = "20261108",
            needsLabelCheck = true
        )
        viewModel.addOrUpdateFood(labelFood)

        viewModel.addOrUpdateFood(labelFood.copy(expiryDate = "20261120"))

        assertFalse(viewModel.newFoods.value.single().needsLabelCheck)
    }

    @Test
    fun `an item that went through the edit screen no longer asks for a date check`() {
        val milk = FoodModel(
            id = "receipt-3", itemName = "서울우유", count = 1, expiryDate = "20270328", categoryId = 6,
            fridgeId = "", createdAt = "20261108"
        )
        viewModel.addOrUpdateFood(milk)
        viewModel.changeStorage("receipt-3", Storage.FREEZER)
        assertTrue(viewModel.newFoods.value.single().needsDateCheck)

        viewModel.addOrUpdateFood(viewModel.newFoods.value.single().copy(expiryDate = "20270601"))

        assertFalse(viewModel.newFoods.value.single().needsDateCheck)
    }

    @Test
    fun `changing an item's storage moves its date with the freezer time`() {
        // A receipt item is added today; the dates follow the clock because a recomputed date already past is not used
        val today = LocalDate.now()
        val porkBelly = FoodModel(
            id = "receipt-1", itemName = "삼겹살", count = 1,
            expiryDate = shelfLifeExpiryDate(72, today).format(DateFormatter.yyyyMMdd), categoryId = 11,
            fridgeId = "", createdAt = today.format(DateFormatter.yyyyMMdd), shelfLifeHours = 72, frozenShelfLifeHours = 2880
        )
        viewModel.addOrUpdateFood(porkBelly)

        viewModel.changeStorage("receipt-1", Storage.FREEZER)

        val food = viewModel.newFoods.value.single()
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(shelfLifeExpiryDate(2880, today).format(DateFormatter.yyyyMMdd), food.expiryDate)
    }

    @Test
    fun `picking the suggested storage again drops the date check and the suggestion stays`() {
        val milk = FoodModel(
            id = "receipt-4", itemName = "서울우유", count = 1, expiryDate = "20270328", categoryId = 6,
            fridgeId = "", createdAt = "20261108", suggestedStorage = Storage.FRIDGE
        )
        viewModel.addOrUpdateFood(milk)

        viewModel.changeStorage("receipt-4", Storage.PANTRY)
        assertTrue(viewModel.newFoods.value.single().needsDateCheck)
        assertEquals(Storage.FRIDGE, viewModel.newFoods.value.single().suggestedStorage)

        viewModel.changeStorage("receipt-4", Storage.FRIDGE)
        assertFalse(viewModel.newFoods.value.single().needsDateCheck)
        assertEquals("20270328", viewModel.newFoods.value.single().expiryDate)
        assertEquals(Storage.FRIDGE, viewModel.newFoods.value.single().suggestedStorage)
    }

    // ---- Receipt scan (uploadReceiptImages hands its JPEG bytes to scanReceipt) ----

    private val receiptImage = byteArrayOf(1, 2, 3)

    private val milk = Receipt(
        id = 1L, itemName = "서울우유", expirationDescription = "", foodType = "유제품",
        shelfLifeHours = 240, categoryId = 6, count = 1
    )

    @Test
    fun `a scan that reads items shows them and reports no failure`() {
        fakeFoodRepository.setReceipts(listOf(milk))

        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        assertEquals(listOf("서울우유"), viewModel.newFoods.value.map { it.itemName })
        assertNull(viewModel.scanFailure.value)
        assertEquals(UploadState.Success, viewModel.state.value)
        assertTrue(fakeScanFailureReporter.reports.isEmpty())
    }

    @Test
    fun `a scan that reads nothing shows the empty-result state and retry sends the same picture again`() {
        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
        assertEquals(UploadState.Success, viewModel.state.value)
        assertTrue(viewModel.newFoods.value.isEmpty())
        assertEquals(listOf("empty" to 200), fakeScanFailureReporter.reports)

        viewModel.retryScan()
        mainDispatcherRule.advance()

        assertEquals(2, fakeFoodRepository.receiptUploadCount)
        assertSame(receiptImage, fakeFoodRepository.lastUploadedImages.single())
        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
    }

    @Test
    fun `a scan whose items all have blank names shows the empty-result state and keeps the picture`() {
        fakeFoodRepository.setReceipts(listOf(milk.copy(itemName = " ")))

        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
        assertEquals(UploadState.Success, viewModel.state.value)
        assertTrue(viewModel.newFoods.value.isEmpty())
        assertEquals(listOf("empty" to 200), fakeScanFailureReporter.reports)

        viewModel.retryScan()
        mainDispatcherRule.advance()

        assertEquals(2, fakeFoodRepository.receiptUploadCount)
        assertSame(receiptImage, fakeFoodRepository.lastUploadedImages.single())
    }

    @Test
    fun `a scan without a connection shows the network state`() {
        fakeFoodRepository.receiptUploadError = Resource.STATUS_NETWORK_ERROR

        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        assertEquals(ScanFailure.NETWORK, viewModel.scanFailure.value)
        assertEquals(UploadState.Success, viewModel.state.value)
        assertEquals(listOf<Pair<String, Int?>>("network" to null), fakeScanFailureReporter.reports)
    }

    @Test
    fun `a scan the server fails shows the server state`() {
        for (status in listOf(500, 503, 413)) {
            fakeScanFailureReporter.reports.clear()
            fakeFoodRepository.receiptUploadError = status

            viewModel.scanReceipt(listOf(receiptImage))
            mainDispatcherRule.advance()

            assertEquals(ScanFailure.SERVER, viewModel.scanFailure.value)
            assertEquals(UploadState.Success, viewModel.state.value)
            assertEquals(listOf<Pair<String, Int?>>("http" to status), fakeScanFailureReporter.reports)
        }
    }

    @Test
    fun `a scan over the limit shows the limit message and offers no retry`() = runTest {
        val messages = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.errorMessage.collect { messages += it }
        }
        fakeFoodRepository.receiptUploadError = 429

        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        assertEquals(listOf(RECEIPT_QUOTA_EXCEEDED), messages)
        assertNull(viewModel.scanFailure.value)
        assertEquals(UploadState.Success, viewModel.state.value)
        // Reaching the daily limit is an expected outcome, not a failure to count
        assertTrue(fakeScanFailureReporter.reports.isEmpty())

        // Sending the same picture again would hit the same limit, so nothing is kept to retry
        viewModel.retryScan()
        mainDispatcherRule.advance()
        assertEquals(1, fakeFoodRepository.receiptUploadCount)
    }

    @Test
    fun `a retry that succeeds clears the failure state and shows the items`() {
        fakeFoodRepository.receiptUploadError = Resource.STATUS_NETWORK_ERROR
        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()
        assertEquals(ScanFailure.NETWORK, viewModel.scanFailure.value)

        fakeFoodRepository.receiptUploadError = null
        fakeFoodRepository.setReceipts(listOf(milk))
        viewModel.retryScan()
        mainDispatcherRule.advance()

        assertNull(viewModel.scanFailure.value)
        assertSame(receiptImage, fakeFoodRepository.lastUploadedImages.single())
        assertEquals(listOf("서울우유"), viewModel.newFoods.value.map { it.itemName })

        // The picture is dropped once the scan succeeded: another retry sends nothing
        viewModel.retryScan()
        mainDispatcherRule.advance()
        assertEquals(2, fakeFoodRepository.receiptUploadCount)
    }

    @Test
    fun `tapping retry twice sends the picture once`() {
        fakeFoodRepository.receiptUploadError = 500
        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()

        viewModel.retryScan()
        viewModel.retryScan()
        mainDispatcherRule.advance()

        assertEquals(2, fakeFoodRepository.receiptUploadCount)
    }

    @Test
    fun `a failed scan knows where its picture came from, also after a retry`() {
        for (source in ReceiptSource.entries) {
            viewModel.scanReceipt(listOf(receiptImage), source = source)
            mainDispatcherRule.advance()
            assertEquals(source, viewModel.scanSource.value)

            viewModel.retryScan()
            mainDispatcherRule.advance()
            assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
            assertEquals(source, viewModel.scanSource.value)
        }
    }

    @Test
    fun `another picture takes the place of the one that failed`() {
        viewModel.scanReceipt(listOf(receiptImage), source = ReceiptSource.GALLERY)
        mainDispatcherRule.advance()
        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)

        val another = byteArrayOf(9, 9)
        fakeFoodRepository.setReceipts(listOf(milk))
        viewModel.scanReceipt(listOf(another), source = ReceiptSource.GALLERY)
        mainDispatcherRule.advance()

        assertSame(another, fakeFoodRepository.lastUploadedImages.single())
        assertNull(viewModel.scanFailure.value)
        assertEquals(listOf("서울우유"), viewModel.newFoods.value.map { it.itemName })
    }

    @Test
    fun `retry does nothing when no scan has failed`() {
        viewModel.retryScan()
        mainDispatcherRule.advance()

        assertEquals(0, fakeFoodRepository.receiptUploadCount)
        assertEquals(UploadState.Success, viewModel.state.value)
    }

    // ---- Order screens: dates from the arrival day ----

    private val now = LocalDate.now()
    private fun date(hours: Int, from: LocalDate) = shelfLifeExpiryDate(hours, from).format(DateFormatter.yyyyMMdd)
    private fun ordered(name: String, hours: Int?, daysAgo: Long) = Receipt(
        id = 1L, itemName = name, expirationDescription = "", foodType = "", shelfLifeHours = hours, categoryId = 1,
        count = 1, storage = Storage.FRIDGE, frozenShelfLifeHours = 2880, receivedOn = now.minusDays(daysAgo)
    )

    private fun scanOf(vararg items: Receipt) {
        fakeFoodRepository.setReceipts(items.toList())
        viewModel.scanReceipt(listOf(receiptImage))
        mainDispatcherRule.advance()
    }

    private fun messagesOf(block: () -> Unit): List<Int> {
        val messages = mutableListOf<Int>()
        runTest {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.errorMessage.collect { messages += it }
            }
            block()
        }
        return messages
    }

    private fun dates() = viewModel.newFoods.value.map { it.expiryDate }

    @Test
    fun `the choice moves the foods whose date the user did not set`() {
        scanOf(ordered("두부", 240, daysAgo = 4), ordered("콩나물", 240, daysAgo = 4))
        val edited = viewModel.newFoods.value[1]
        viewModel.addOrUpdateFood(edited.copy(expiryDate = "20990101", isDateCounted = false))
        assertEquals(listOf(date(240, now.minusDays(4)), "20990101"), dates())

        viewModel.changeCountStart(fromArrival = false)
        assertFalse(viewModel.countsFromArrival.value)
        assertEquals(listOf(date(240, now), "20990101"), dates())

        viewModel.changeCountStart(fromArrival = true)
        assertEquals(listOf(date(240, now.minusDays(4)), "20990101"), dates())
    }

    @Test
    fun `two scans keep their own arrival days and share the choice`() {
        scanOf(ordered("두부", 240, daysAgo = 4))
        viewModel.changeCountStart(fromArrival = false)

        scanOf(ordered("콩나물", 240, daysAgo = 2), milk)
        assertEquals(listOf(date(240, now), date(240, now), date(240, now)), dates())

        viewModel.changeCountStart(fromArrival = true)
        assertEquals(listOf(date(240, now.minusDays(4)), date(240, now.minusDays(2)), date(240, now)), dates())
    }

    @Test
    fun `a scan with a date already past asks for a look, and changing the choice says nothing`() {
        assertEquals(listOf(EXPIRY_DATE_CHECK_REQUIRED), messagesOf { scanOf(ordered("닭가슴살", 24, daysAgo = 4)) })
        assertEquals(emptyList<Int>(), messagesOf {
            viewModel.changeCountStart(fromArrival = false)
            viewModel.changeCountStart(fromArrival = true)
            mainDispatcherRule.advance()
        })
    }

    @Test
    fun `a scan with a missing date and a past one shows only the message for the missing date`() {
        val messages = messagesOf { scanOf(ordered("닭가슴살", 24, daysAgo = 4), ordered("삼다수", null, daysAgo = 4)) }

        assertEquals(listOf(EXPIRY_INPUT_REQUIRED), messages)
    }

    @Test
    fun `a past date is not saved until the food went through the edit screen`() {
        scanOf(ordered("닭가슴살", 24, daysAgo = 4))
        assertTrue(viewModel.newFoods.value.single().holdsSaving())

        assertEquals(listOf(EXPIRY_DATE_CHECK_REQUIRED), messagesOf {
            viewModel.addFoods()
            mainDispatcherRule.advance()
        })
        assertEquals(0, fakeFoodRepository.addedCount("test-fridge"))
        assertEquals(UploadState.Success, viewModel.state.value)

        // The user looks at it and keeps the past date
        viewModel.addOrUpdateFood(viewModel.newFoods.value.single())
        assertFalse(viewModel.newFoods.value.single().holdsSaving())
        viewModel.addFoods()
        mainDispatcherRule.advance()
        assertEquals(1, fakeFoodRepository.addedCount("test-fridge"))
    }

    @Test
    fun `changing the count or the storage and back is no look`() {
        scanOf(ordered("닭가슴살", 24, daysAgo = 4))
        val id = viewModel.newFoods.value.single().id

        viewModel.updateCount(id) { it + 1 }
        viewModel.changeStorage(id, Storage.FREEZER)
        viewModel.changeStorage(id, Storage.FRIDGE)

        assertTrue(viewModel.newFoods.value.single().holdsSaving())
    }

    @Test
    fun `a picture that cannot be opened shows the failure and sends nothing`() = runTest {
        viewModel.addOrUpdateFood(
            FoodModel(id = "1", itemName = "사과", expiryDate = "20301231", categoryId = 1, fridgeId = "", createdAt = "20261225")
        )
        for (source in listOf(ReceiptSource.GALLERY, ReceiptSource.SHARE)) {
            viewModel.uploadReceiptImages(ReceiptPictures(emptyList(), source, notOpened = 1))
            mainDispatcherRule.advance()

            assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
            assertEquals(source, viewModel.scanSource.value)
            assertEquals(PICTURE_RECOGNITION_FAILED, viewModel.scanFailure.value?.guide(source)?.message)
            assertEquals(UploadState.Success, viewModel.state.value)
        }
        assertEquals(listOf("사과"), viewModel.newFoods.value.map { it.itemName })
        assertTrue("nothing was scanned", fakeScanFailureReporter.reports.isEmpty())

        viewModel.retryScan()
        assertEquals(UploadState.Success, viewModel.state.value)
    }

    @Test
    fun `a failed scan can be sent again only while its picture is kept`() {
        viewModel.scanReceipt(listOf(receiptImage), source = ReceiptSource.CAMERA)
        mainDispatcherRule.advance()
        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
        assertTrue(viewModel.canRetryScan.value)

        viewModel.uploadReceiptImages(ReceiptPictures(emptyList(), ReceiptSource.CAMERA, notOpened = 1))
        mainDispatcherRule.advance()
        assertEquals(ScanFailure.EMPTY, viewModel.scanFailure.value)
        assertFalse(viewModel.canRetryScan.value)

        viewModel.scanReceipt(listOf(receiptImage), source = ReceiptSource.CAMERA)
        mainDispatcherRule.advance()
        assertTrue(viewModel.canRetryScan.value)
    }

    @Test
    fun `an item that went through the edit screen is no longer marked as a similar product's date`() {
        scanOf(ordered("수제 두부", 240, daysAgo = 0).copy(dateStandIn = true))
        val food = viewModel.newFoods.value.single()
        assertTrue(food.dateStandIn)
        viewModel.changeStorage(food.id, Storage.FREEZER)
        assertTrue("the freezer time is a similar product's too", viewModel.newFoods.value.single().dateStandIn)

        viewModel.addOrUpdateFood(viewModel.newFoods.value.single().copy(expiryDate = "20301231"))

        assertFalse(viewModel.newFoods.value.single().dateStandIn)
    }
}

/** Keeps the reports instead of sending them (outcome to HTTP status). */
private class FakeScanFailureReporter : ScanFailureReporter {
    val reports = mutableListOf<Pair<String, Int?>>()

    override fun report(outcome: String, httpStatus: Int?) {
        reports += outcome to httpStatus
    }
}
