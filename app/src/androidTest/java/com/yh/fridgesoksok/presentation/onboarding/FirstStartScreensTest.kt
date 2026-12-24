package com.yh.fridgesoksok.presentation.onboarding

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.StepEventReporter
import com.yh.fridgesoksok.domain.model.ApiUsage
import com.yh.fridgesoksok.domain.model.Fridge
import com.yh.fridgesoksok.domain.model.ServerStatus
import com.yh.fridgesoksok.domain.model.Token
import com.yh.fridgesoksok.domain.model.User
import com.yh.fridgesoksok.domain.repository.UserRepository
import com.yh.fridgesoksok.domain.usecase.ClearUserUseCase
import com.yh.fridgesoksok.domain.usecase.CreateUserOnChannelUseCase
import com.yh.fridgesoksok.domain.usecase.CreateUserOnServerUseCase
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalUserFcmTokenUseCase
import com.yh.fridgesoksok.domain.usecase.GetServerStatusUseCase
import com.yh.fridgesoksok.domain.usecase.GetUserDefaultFridgeUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.ReissueUserTokenUseCase
import com.yh.fridgesoksok.domain.usecase.SaveUserUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUserFcmTokenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUserUseCase
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.login.LoginScreen
import com.yh.fridgesoksok.presentation.login.LoginViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.lang.reflect.Proxy

/**
 * The real splash and login screens on a food list that has not finished loading.
 * No server: the user repository answers from memory, and Home is a line of text.
 */
@RunWith(AndroidJUnit4::class)
class FirstStartScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val guestButton =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.login_guest)
    private val splashText =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.onboarding_initializing)

    private val noUser = User("", "", "", "", "", "")
    private val guest = User("user-1", "access", "refresh", "tester", "temp", "fridge-1")
    private var storedUser = noUser

    private val users = Proxy.newProxyInstance(
        javaClass.classLoader, arrayOf(UserRepository::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getServerStatus" -> flowOf(Resource.Success(ServerStatus("1", "UP", "", "")))
            "loadUser" -> storedUser
            "saveUser", "updateUser" -> {
                storedUser = args[0] as User
                flowOf(Resource.Success(true))
            }
            "createUserOnChannel" -> flowOf(Resource.Success(guest.copy(defaultFridgeId = "")))
            "reissueUserToken" -> flowOf(Resource.Success(Token("access", "refresh")))
            "getUserDefaultFridge" -> flowOf(Resource.Success(Fridge("fridge-1", "fridge", "", emptyList())))
            "getApiUsage" -> flowOf(Resource.Success(listOf(ApiUsage("receipt", 2, 0))))
            "updateApiUsage" -> flowOf(Resource.Success(true))
            "getLocalUserFcmToken" -> ""
            else -> error("unexpected call: ${method.name}")
        }
    } as UserRepository

    private val events = mutableListOf<String>()
    private val stepEvents = object : StepEventReporter {
        override fun appOpen(hasUser: Boolean) { events += "app_open" }
        override fun startCheck(result: String, status: Int?) { events += "start_check" }
        override fun loginShown() { events += "login_shown" }
        override fun loginTap(channel: Channel) { events += "login_tap" }
        override fun loginResult(channel: Channel, outcome: String, step: String, status: Int?) {
            events += "login_result"
        }
    }

    private val foodList = CompletableDeferred<Unit>()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loader = FoodDictionaryLoader(appScope) { foodList.await() }

    @After
    fun tearDown() = appScope.cancel()

    private fun startApp() {
        val onboarding = OnboardingViewModel(
            GetServerStatusUseCase(users), LoadUserUseCase(users), UpdateUserUseCase(users),
            ReissueUserTokenUseCase(users), GetUserDefaultFridgeUseCase(users),
            GetLocalUserFcmTokenUseCase(users), UpdateUserFcmTokenUseCase(users),
            GetApiUsageUseCase(users), UpdateApiUsageUseCase(users), stepEvents
        )
        val initializer = AppInitializerViewModel(loader)
        val login = LoginViewModel(
            createUserOnChannelUseCase = CreateUserOnChannelUseCase(users),
            saveUserUseCase = SaveUserUseCase(users),
            createUserOnServerUseCase = CreateUserOnServerUseCase(users),
            getUserDefaultFridgeUseCase = GetUserDefaultFridgeUseCase(users),
            getLocalUserFcmTokenUseCase = GetLocalUserFcmTokenUseCase(users),
            updateUserFcmTokenUseCase = UpdateUserFcmTokenUseCase(users),
            getApiUsageUseCase = GetApiUsageUseCase(users),
            updateApiUsageUseCase = UpdateApiUsageUseCase(users),
            loadUserUseCase = LoadUserUseCase(users),
            clearUserUseCase = ClearUserUseCase(users),
            foodDictionaryLoader = loader,
            stepEvents = stepEvents
        )
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = Screen.OnboardingScreen.route) {
                composable(Screen.OnboardingScreen.route) { OnboardingScreen(navController, onboarding, initializer) }
                composable(Screen.LoginScreen.route) { LoginScreen(navController, login) }
                composable(Screen.HomeScreen.route) { Text(HOME) }
            }
        }
    }

    private fun waitForText(text: String) = composeTestRule.waitUntil(5_000) {
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    // The login spinner never comes to rest, so wait a moment of real time instead of for idleness
    private fun assertHomeStaysClosed() {
        Thread.sleep(500)
        composeTestRule.onNodeWithText(HOME).assertDoesNotExist()
    }

    @Test
    fun a_new_user_signs_in_while_the_list_loads_and_home_opens_when_it_is_done() {
        startApp()

        waitForText(guestButton)
        composeTestRule.onNodeWithText(guestButton).performClick()
        composeTestRule.waitUntil(5_000) { "login_result" in events }
        assertHomeStaysClosed()

        foodList.complete(Unit)
        waitForText(HOME)
        assertEquals(listOf("app_open", "start_check", "login_shown", "login_tap", "login_result"), events)
    }

    @Test
    fun the_list_finishing_behind_the_login_screen_does_not_show_login_again() {
        startApp()
        waitForText(guestButton)

        foodList.complete(Unit)
        composeTestRule.waitUntil(5_000) { loader.isFinished.value }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(guestButton).assertExists()
        assertEquals(listOf("app_open", "start_check", "login_shown"), events)
    }

    @Test
    fun a_signed_in_user_waits_on_the_splash() {
        storedUser = guest
        startApp()

        waitForText(splashText)
        assertHomeStaysClosed()
        composeTestRule.onNodeWithText(splashText).assertExists()

        foodList.complete(Unit)
        waitForText(HOME)
        assertEquals(listOf("app_open", "start_check"), events)
    }

    private companion object {
        const val HOME = "home"
    }
}
