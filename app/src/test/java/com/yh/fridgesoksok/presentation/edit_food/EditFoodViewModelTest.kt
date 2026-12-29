package com.yh.fridgesoksok.presentation.edit_food

import com.yh.fridgesoksok.presentation.model.countedFrom
import androidx.lifecycle.SavedStateHandle
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.data.repository.FakeFoodRepository
import com.yh.fridgesoksok.domain.model.LocalFood
import com.yh.fridgesoksok.domain.model.Storage
import com.yh.fridgesoksok.domain.usecase.DeleteFoodUseCase
import com.yh.fridgesoksok.domain.usecase.SearchLocalFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateFoodUseCase
import com.yh.fridgesoksok.presentation.common.extension.DateFormatter
import com.yh.fridgesoksok.presentation.common.util.shelfLifeExpiryDate
import com.yh.fridgesoksok.presentation.model.FoodModel
import com.yh.fridgesoksok.presentation.model.LocalFoodModel
import com.yh.fridgesoksok.presentation.model.toDomain
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class EditFoodViewModelTest {

    // initializeFood looks up a saved food's hours by name in viewModelScope
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: EditFoodViewModel
    private lateinit var fakeFoodRepository: FakeFoodRepository
    private lateinit var savedStateHandle: SavedStateHandle

    @Before
    fun setUp() {
        fakeFoodRepository = FakeFoodRepository()
        savedStateHandle = SavedStateHandle()
        viewModel = EditFoodViewModel(
            updateFoodUseCase = UpdateFoodUseCase(fakeFoodRepository),
            deleteFoodUseCase = DeleteFoodUseCase(fakeFoodRepository),
            searchLocalFoodsUseCase = SearchLocalFoodsUseCase(fakeFoodRepository),
            savedStateHandle = savedStateHandle
        )
    }

    @Test
    fun `음식을 초기화하면 food가 설정되어야 한다`() {
        val food = FoodModel(
            id = "test-id",
            itemName = "사과",
            count = 1,
            expiryDate = "2025-12-31",
            categoryId = 1,
            fridgeId = "test-fridge",
            createdAt = "2025-01-01"
        )

        viewModel.initializeFood(food, isEditMode = true)

        assertNotNull(viewModel.food.value)
        assertEquals("사과", viewModel.food.value?.itemName)
        assertEquals(true, viewModel.isEditMode.value)
    }

    @Test
    fun `새 음식을 추가할 때는 기본값으로 초기화되어야 한다`() {
        viewModel.initializeFood(null, isEditMode = false)

        assertNotNull(viewModel.food.value)
        assertEquals(false, viewModel.isEditMode.value)
    }

    @Test
    fun `초기 상태는 Success여야 한다`() {
        assertEquals(EditFoodState.Success, viewModel.state.value)
    }

    private val milk = FoodModel(
        id = "milk-id", fridgeId = "fridge", itemName = "우유", count = 1,
        expiryDate = "20261231", categoryId = 1, createdAt = "20261201"
    )

    @Test
    fun `deleting the food in the edit screen removes it and closes the screen`() = runTest {
        fakeFoodRepository.addFoods("fridge", listOf(milk.toDomain())).first()
        viewModel.initializeFood(milk, isEditMode = true)
        val closed = async { viewModel.foodSaved.first() }
        mainDispatcherRule.advance()

        viewModel.deleteFood()
        mainDispatcherRule.advance()

        closed.await()
        assertEquals(emptyList<Any>(), fakeFoodRepository.getFoods("fridge").first().data)
    }

    @Test
    fun `a failed delete says so and keeps the screen open for another try`() = runTest {
        fakeFoodRepository.addFoods("fridge", listOf(milk.toDomain())).first()
        viewModel.initializeFood(milk, isEditMode = true)
        val errors = mutableListOf<Int>()
        var closed = false
        backgroundScope.launch { viewModel.errorMessage.collect { errors += it } }
        backgroundScope.launch { viewModel.foodSaved.collect { closed = true } }
        mainDispatcherRule.runCurrent()

        fakeFoodRepository.shouldFail = true
        viewModel.deleteFood()
        mainDispatcherRule.runCurrent()

        assertEquals(listOf(R.string.error_food_delete_failed), errors)
        assertEquals(EditFoodState.Success, viewModel.state.value)
        assertFalse(closed)

        fakeFoodRepository.shouldFail = false
        viewModel.deleteFood()
        mainDispatcherRule.runCurrent()

        assertTrue(closed)
    }

    @Test
    fun `a food not saved yet has nothing to delete`() = runTest {
        fakeFoodRepository.addFoods("fridge", listOf(milk.toDomain())).first()
        viewModel.initializeFood(milk, isEditMode = false)

        viewModel.deleteFood()
        mainDispatcherRule.advance()

        assertEquals(1, fakeFoodRepository.getFoods("fridge").first().data?.size)
    }

    @Test
    fun `picking a suggestion sets name, category and an expiry date computed as for receipts`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72))

        val food = viewModel.food.value!!
        assertEquals("삼겹살", food.itemName)
        assertEquals(11, food.categoryId)
        assertEquals(shelfLifeExpiryDate(72, LocalDate.now()).format(DateFormatter.yyyyMMdd), food.expiryDate)
        assertEquals(food, savedStateHandle.get<FoodModel>("food"))
        assertTrue(viewModel.suggestions.value.isEmpty())
    }

    private fun dateIn(hours: Int, from: LocalDate = LocalDate.now()) =
        shelfLifeExpiryDate(hours, from).format(DateFormatter.yyyyMMdd)

    @Test
    fun `a picked fresh food keeps its freezer time, so moving it to the freezer changes the date`() {
        viewModel.initializeFood(null, isEditMode = false)
        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72, frozenHours = 2880))

        viewModel.changeStorage(Storage.FREEZER)

        val food = viewModel.food.value!!
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(dateIn(2880), food.expiryDate)
        assertEquals(food, savedStateHandle.get<FoodModel>("food"))
    }

    @Test
    fun `picking a suggestion while the freezer is chosen uses the freezer time`() {
        viewModel.initializeFood(null, isEditMode = false)
        viewModel.changeStorage(Storage.FREEZER)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72, frozenHours = 2880))

        assertEquals(dateIn(2880), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a suggestion named 냉동 moves the food to the freezer`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "냉동 새우", categoryId = 15, hours = 4320, frozenHours = 4320))

        val food = viewModel.food.value!!
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(dateIn(4320), food.expiryDate)
        assertNull(food.shelfLifeHours)
    }

    @Test
    fun `a saved food finds its hours by name, so moving it to the freezer counts from the day it was added`() {
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("삼겹살", 11, 72, frozenHours = 2880)))
        // Added yesterday: a recomputed date is only used when it is not already past, so the dates follow the clock
        val addedOn = LocalDate.now().minusDays(1)
        val saved = FoodModel(
            id = "food-1", fridgeId = "fridge", itemName = "삼겹살", expiryDate = dateIn(72, addedOn),
            categoryId = 11, createdAt = addedOn.format(DateFormatter.yyyyMMdd)
        )

        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()
        assertEquals(dateIn(72, addedOn), viewModel.food.value!!.expiryDate)

        viewModel.changeStorage(Storage.FREEZER)
        assertEquals(dateIn(2880, addedOn), viewModel.food.value!!.expiryDate)

        viewModel.changeStorage(Storage.FRIDGE)
        assertEquals(dateIn(72, addedOn), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a saved fresh food thawed weeks later keeps its freezer date and asks for a check`() {
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("삼겹살", 11, 72, frozenHours = 2880)))
        val saved = FoodModel(
            id = "food-5", fridgeId = "fridge", itemName = "삼겹살", expiryDate = "20991231",
            categoryId = 11, createdAt = "20261001", storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals("20991231", viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a packaged product picked while the freezer is chosen keeps its one time as a freezer time`() {
        viewModel.initializeFood(null, isEditMode = false)
        viewModel.changeStorage(Storage.FREEZER)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "비비고 왕교자", categoryId = 7, hours = 6480))

        val picked = viewModel.food.value!!
        assertEquals(dateIn(6480), picked.expiryDate)
        assertNull(picked.shelfLifeHours)
        assertEquals(6480, picked.frozenShelfLifeHours)

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals(dateIn(6480), viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a saved food whose name has no entry keeps its date when moved`() {
        val saved = FoodModel(
            id = "food-2", fridgeId = "fridge", itemName = "엄마표 반찬", expiryDate = "20261120",
            categoryId = 14, createdAt = "20261108"
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FREEZER)

        assertEquals(Storage.FREEZER, viewModel.food.value!!.storage)
        assertEquals("20261120", viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a saved frozen product moved to the fridge keeps its date and asks for a check`() {
        // The dictionary's one value for a packaged product is its label life (here frozen), not a fridge time
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("비비고 왕교자", 7, 6480)))
        val saved = FoodModel(
            id = "food-4", fridgeId = "fridge", itemName = "비비고 왕교자", expiryDate = "20270601",
            categoryId = 7, createdAt = "20261108", storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals("20270601", viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a frozen product moved out before its name lookup finishes still gets no fridge time`() {
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("비비고 왕교자", 7, 6480)))
        val saved = FoodModel(
            id = "food-6", fridgeId = "fridge", itemName = "비비고 왕교자", expiryDate = "20270601",
            categoryId = 7, createdAt = "20261108", storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)

        viewModel.changeStorage(Storage.FRIDGE)
        mainDispatcherRule.advance()

        assertNull(viewModel.food.value!!.shelfLifeHours)
        assertEquals("20270601", viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a date the user or a suggestion sets no longer needs a check`() {
        val saved = FoodModel(
            id = "food-3", fridgeId = "fridge", itemName = "왕교자", expiryDate = "20270601",
            categoryId = 7, createdAt = "20261108", storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()
        viewModel.changeStorage(Storage.FRIDGE)
        assertTrue(viewModel.food.value!!.needsDateCheck)

        viewModel.changeExpiryDate(LocalDate.of(2026, 11, 20))

        assertEquals("20261120", viewModel.food.value!!.expiryDate)
        assertFalse(viewModel.food.value!!.needsDateCheck)

        viewModel.changeStorage(Storage.PANTRY)
        assertTrue(viewModel.food.value!!.needsDateCheck)
        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72))
        assertFalse(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `typing a new name forgets the old food's hours`() {
        viewModel.initializeFood(null, isEditMode = false)
        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72, frozenHours = 2880))
        val dateBefore = viewModel.food.value!!.expiryDate

        viewModel.renameFood("우유")
        viewModel.changeStorage(Storage.FREEZER)

        assertEquals("우유", viewModel.food.value!!.itemName)
        assertEquals(dateBefore, viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `saving an edited food sends its storage`() {
        val saved = FoodModel(
            id = "food-3", fridgeId = "fridge", itemName = "만두", expiryDate = "20270101",
            categoryId = 9, createdAt = "20261108"
        )
        viewModel.initializeFood(saved, isEditMode = true)
        viewModel.changeStorage(Storage.FREEZER)

        viewModel.saveFood()
        mainDispatcherRule.advance()

        assertEquals(Storage.FREEZER, fakeFoodRepository.updatedFoods.last().storage)
    }

    @Test
    fun `a saved food keeps its suggested storage and shows no check once its saved storage is picked again`() {
        val saved = FoodModel(
            id = "food-9", fridgeId = "fridge", itemName = "왕교자", expiryDate = "20270601",
            categoryId = 7, createdAt = "20261108", storage = Storage.FREEZER, suggestedStorage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FRIDGE)
        assertTrue(viewModel.food.value!!.needsDateCheck)
        assertEquals(Storage.FREEZER, viewModel.food.value!!.suggestedStorage)

        viewModel.changeStorage(Storage.FREEZER)
        assertFalse(viewModel.food.value!!.needsDateCheck)
        assertEquals("20270601", viewModel.food.value!!.expiryDate)

        // The suggestion was fixed when the food was saved: a new name does not drop it
        viewModel.renameFood("왕교자 김치")
        assertEquals(Storage.FREEZER, viewModel.food.value!!.suggestedStorage)
    }

    @Test
    fun `a food not saved yet drops its suggested storage with a new name and gets 냉동 from a frozen name`() {
        val scanned = FoodModel(
            id = "receipt-1", fridgeId = "", itemName = "삼겹살", expiryDate = "20261111",
            categoryId = 11, createdAt = "20261108", shelfLifeHours = 72, suggestedStorage = Storage.FRIDGE
        )
        viewModel.initializeFood(scanned, isEditMode = false)
        mainDispatcherRule.advance()

        viewModel.renameFood("목살")
        assertEquals(null, viewModel.food.value!!.suggestedStorage)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "냉동새우", categoryId = 15, hours = 4320, frozenHours = 4320))
        assertEquals(Storage.FREEZER, viewModel.food.value!!.suggestedStorage)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "서울우유", categoryId = 6, hours = 3360))
        assertEquals(null, viewModel.food.value!!.suggestedStorage)
    }

    @Test
    fun `a kind nearly always sold frozen arrives in the freezer and one tap gives the fridge date`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(
            LocalFoodModel(itemName = "김치만두", categoryId = 7, hours = 120, frozenHours = 6480, usuallyFrozen = true)
        )

        var food = viewModel.food.value!!
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(Storage.FREEZER, food.suggestedStorage)
        assertEquals(dateIn(6480), food.expiryDate)

        viewModel.changeStorage(Storage.FRIDGE)
        food = viewModel.food.value!!
        assertEquals(dateIn(120), food.expiryDate)
        assertEquals(false, food.needsDateCheck)
        assertEquals("the suggestion stays on screen", Storage.FREEZER, food.suggestedStorage)

        viewModel.changeStorage(Storage.FREEZER)
        assertEquals(dateIn(6480), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a food kept at room temperature arrives as 실온 with its date and the user can still change it`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(
            LocalFoodModel(itemName = "바나나", categoryId = 19, hours = 120, frozenHours = 2160, roomTemperature = true)
        )

        var food = viewModel.food.value!!
        assertEquals(Storage.PANTRY, food.storage)
        assertEquals(Storage.PANTRY, food.suggestedStorage)
        assertEquals(dateIn(120), food.expiryDate)
        assertEquals(false, food.needsDateCheck)

        viewModel.changeStorage(Storage.FREEZER)
        food = viewModel.food.value!!
        assertEquals(Storage.FREEZER, food.storage)
        assertEquals(dateIn(2160), food.expiryDate)
        assertEquals("the suggestion stays on screen", Storage.PANTRY, food.suggestedStorage)

        viewModel.changeStorage(Storage.PANTRY)
        food = viewModel.food.value!!
        assertEquals(dateIn(120), food.expiryDate)
        assertEquals(false, food.needsDateCheck)

        // 냉장 has no time of its own in the table: the date stays and the check is asked, as for a receipt item
        viewModel.changeStorage(Storage.FRIDGE)
        food = viewModel.food.value!!
        assertEquals(Storage.FRIDGE, food.storage)
        assertEquals(dateIn(120), food.expiryDate)
        assertEquals(true, food.needsDateCheck)
    }

    @Test
    fun `a room-temperature food named 냉동 goes to the freezer, not to 실온`() {
        viewModel.initializeFood(null, isEditMode = false)

        // What FreshFoodCatalog.match gives 냉동 바나나: the freezer time, no room-temperature mark
        viewModel.selectSuggestion(LocalFoodModel(itemName = "냉동 바나나", categoryId = 19, hours = 2160, frozenHours = 2160))

        assertEquals(Storage.FREEZER, viewModel.food.value!!.storage)
        assertEquals(Storage.FREEZER, viewModel.food.value!!.suggestedStorage)
        assertEquals(dateIn(2160), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `picking another food after a room-temperature one does not keep 실온 as the suggestion`() {
        viewModel.initializeFood(null, isEditMode = false)
        viewModel.selectSuggestion(LocalFoodModel(itemName = "양파", categoryId = 18, hours = 720, frozenHours = 8640, roomTemperature = true))
        assertEquals(Storage.PANTRY, viewModel.food.value!!.suggestedStorage)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "서울우유", categoryId = 6, hours = 3360))

        assertNull(viewModel.food.value!!.suggestedStorage)
    }

    @Test
    fun `a saved food keeps the suggestion it was saved with when a room-temperature name is picked`() {
        val saved = FoodModel(
            id = "food-1", itemName = "사과", count = 1, expiryDate = "2026-12-31", categoryId = 19,
            fridgeId = "fridge-1", createdAt = "2026-12-01", suggestedStorage = Storage.FRIDGE
        )
        viewModel.initializeFood(saved, isEditMode = true)

        viewModel.selectSuggestion(
            LocalFoodModel(itemName = "바나나", categoryId = 19, hours = 120, frozenHours = 2160, roomTemperature = true)
        )

        assertEquals(Storage.PANTRY, viewModel.food.value!!.storage)
        assertEquals(Storage.FRIDGE, viewModel.food.value!!.suggestedStorage)
        assertEquals(dateIn(120), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a packaged food with a freezer time moves its date to the freezer and back`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "치즈떡", categoryId = 3, hours = 24, frozenHours = 8640))

        assertEquals(Storage.FRIDGE, viewModel.food.value!!.storage)
        assertEquals(null, viewModel.food.value!!.suggestedStorage)
        assertEquals(dateIn(24), viewModel.food.value!!.expiryDate)

        viewModel.changeStorage(Storage.FREEZER)
        assertEquals(dateIn(8640), viewModel.food.value!!.expiryDate)
        viewModel.changeStorage(Storage.FRIDGE)
        assertEquals(dateIn(24), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a food only registered frozen arrives in the freezer and asks for a check when moved out`() {
        viewModel.initializeFood(null, isEditMode = false)

        viewModel.selectSuggestion(
            LocalFoodModel(itemName = "비비고 왕교자", categoryId = 7, hours = 6480, frozenHours = 6480, usuallyFrozen = true)
        )
        assertEquals(Storage.FREEZER, viewModel.food.value!!.storage)
        assertEquals(dateIn(6480), viewModel.food.value!!.expiryDate)

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals("its one time is never a fridge time", dateIn(6480), viewModel.food.value!!.expiryDate)
        assertEquals(true, viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `a screen re-created by a configuration change keeps the food being edited`() {
        // Dark mode, rotation or a font size change re-creates EditFoodScreen; its LaunchedEffect runs again
        // with nothing left in the previous entry's savedStateHandle, so it calls initializeFood(null, false).
        val saved = FoodModel(
            id = "food-1",
            itemName = "김치만두",
            count = 2,
            expiryDate = "2027-09-11",
            categoryId = 7,
            fridgeId = "fridge-1",
            createdAt = "2026-12-15",
            storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        viewModel.renameFood("고기만두")

        viewModel.initializeFood(null, isEditMode = false)

        assertEquals("고기만두", viewModel.food.value!!.itemName)
        assertEquals("food-1", viewModel.food.value!!.id)
        assertEquals(Storage.FREEZER, viewModel.food.value!!.storage)
        assertTrue("still 변경하기, not 식품 추가하기", viewModel.isEditMode.value)
    }

    @Test
    fun `a saved food in the freezer with a freezer time gets its fridge date when moved out`() {
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("김치만두", 7, 120, frozenHours = 6480, usuallyFrozen = true)))
        val added = LocalDate.now().minusDays(1)
        val saved = FoodModel(
            id = "food-7", fridgeId = "fridge", itemName = "김치만두", expiryDate = dateIn(6480, added),
            categoryId = 7, createdAt = added.format(DateFormatter.yyyyMMdd), storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals(dateIn(120, added), viewModel.food.value!!.expiryDate)
        assertFalse(viewModel.food.value!!.needsDateCheck)

        viewModel.changeStorage(Storage.FREEZER)
        assertEquals(dateIn(6480, added), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a saved food only registered frozen gets no fridge time from its equal freezer time`() {
        fakeFoodRepository.initializeLocalFoods(listOf(LocalFood("비비고 왕교자", 7, 6480, frozenHours = 6480, usuallyFrozen = true)))
        val saved = FoodModel(
            id = "food-8", fridgeId = "fridge", itemName = "비비고 왕교자", expiryDate = "20270601",
            categoryId = 7, createdAt = "20261108", storage = Storage.FREEZER
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.changeStorage(Storage.FRIDGE)

        assertEquals("20270601", viewModel.food.value!!.expiryDate)
        assertTrue(viewModel.food.value!!.needsDateCheck)
    }

    @Test
    fun `picking a kind sold frozen while editing a saved fridge food moves it to the freezer and keeps its suggestion`() {
        val saved = FoodModel(
            id = "food-9", fridgeId = "fridge", itemName = "만두", expiryDate = "20270101",
            categoryId = 7, createdAt = "20261201", storage = Storage.FRIDGE, suggestedStorage = Storage.FRIDGE
        )
        viewModel.initializeFood(saved, isEditMode = true)
        mainDispatcherRule.advance()

        viewModel.selectSuggestion(
            LocalFoodModel(itemName = "김치만두", categoryId = 7, hours = 120, frozenHours = 6480, usuallyFrozen = true)
        )

        assertEquals(Storage.FREEZER, viewModel.food.value!!.storage)
        assertEquals(dateIn(6480), viewModel.food.value!!.expiryDate)
        assertEquals("a saved food keeps the suggestion it was saved with", Storage.FRIDGE, viewModel.food.value!!.suggestedStorage)
    }

    // 두부 of an order that arrived three days ago: 5 days in the fridge, 60 in the freezer
    private val arrival = LocalDate.now().minusDays(3)
    private val orderedTofu = FoodModel(
        id = "order-1", fridgeId = "", itemName = "두부", categoryId = 1,
        createdAt = LocalDate.now().format(DateFormatter.yyyyMMdd), expiryDate = dateIn(120, arrival),
        shelfLifeHours = 120, frozenShelfLifeHours = 1440,
        arrivalDate = arrival.format(DateFormatter.yyyyMMdd), startDate = arrival.format(DateFormatter.yyyyMMdd),
        isDateCounted = true
    )

    @Test
    fun `an order's food moved to the freezer on this screen counts from its arrival day`() {
        viewModel.initializeFood(orderedTofu, isEditMode = false)

        viewModel.changeStorage(Storage.FREEZER)

        assertEquals(dateIn(1440, arrival), viewModel.food.value!!.expiryDate)
    }

    @Test
    fun `a suggestion picked for an order's food counts from its arrival day`() {
        viewModel.initializeFood(orderedTofu, isEditMode = false)

        viewModel.selectSuggestion(LocalFoodModel(itemName = "순두부", categoryId = 1, hours = 240))

        val food = viewModel.food.value!!
        assertEquals(dateIn(240, arrival), food.expiryDate)
        // Counted by the app, so the choice still moves it
        assertEquals(dateIn(240), food.countedFrom(arrival = false).expiryDate)
    }

    @Test
    fun `only a date the user sets is protected from the choice, not a new name or count`() {
        viewModel.initializeFood(orderedTofu, isEditMode = false)
        viewModel.renameFood("부침두부")
        viewModel.updateFoodField(viewModel.food.value!!.copy(count = 3))
        assertEquals(dateIn(120), viewModel.food.value!!.countedFrom(arrival = false).expiryDate)

        viewModel.changeExpiryDate(LocalDate.of(2099, 1, 1))

        assertEquals("20990101", viewModel.food.value!!.countedFrom(arrival = false).expiryDate)
    }

    @Test
    fun `another name drops the chilled time of the scanned food`() {
        val today = LocalDate.now()
        fun date(hours: Int) = shelfLifeExpiryDate(hours, today).format(DateFormatter.yyyyMMdd)
        val dumplings = FoodModel(
            id = "1", fridgeId = "", itemName = "김치만두", expiryDate = date(6480), categoryId = 7,
            createdAt = today.format(DateFormatter.yyyyMMdd), storage = Storage.FREEZER,
            frozenShelfLifeHours = 6480, chilledShelfLifeHours = 120
        )
        viewModel.initializeFood(dumplings, isEditMode = false)

        viewModel.renameFood("새우")
        viewModel.changeStorage(Storage.FRIDGE)
        assertEquals("typed", date(6480), viewModel.food.value?.expiryDate)
        assertEquals(true, viewModel.food.value?.needsDateCheck)

        viewModel.updateFoodField(dumplings)
        viewModel.selectSuggestion(LocalFoodModel(itemName = "삼겹살", categoryId = 11, hours = 72, frozenHours = 2880))
        viewModel.changeStorage(Storage.FRIDGE)
        assertEquals("picked", date(72), viewModel.food.value?.expiryDate)
    }
}
