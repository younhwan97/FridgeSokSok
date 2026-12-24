package com.yh.fridgesoksok.presentation.login

import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.DefaultStepEventReporter
import com.yh.fridgesoksok.common.FakeStepEventDevice
import com.yh.fridgesoksok.common.FakeStepEventReporter
import com.yh.fridgesoksok.common.LoginFailureReporter
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.StepEventReporter
import com.yh.fridgesoksok.common.StepEventSender
import com.yh.fridgesoksok.common.StepEventSession
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.usecase.ClearUserUseCase
import com.yh.fridgesoksok.domain.usecase.CreateUserOnChannelUseCase
import com.yh.fridgesoksok.domain.usecase.CreateUserOnServerUseCase
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalUserFcmTokenUseCase
import com.yh.fridgesoksok.domain.usecase.GetUserDefaultFridgeUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.SaveUserUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUserFcmTokenUseCase
import com.yh.fridgesoksok.presentation.onboarding.FoodDictionaryLoader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: LoginViewModel
    private lateinit var fakeUserRepository: FakeUserRepository
    private lateinit var failureReporter: FakeLoginFailureReporter
    private lateinit var stepEvents: FakeStepEventReporter
    private lateinit var foodDictionaryLoader: FoodDictionaryLoader

    // 음식 사전 준비: 기본은 이미 끝난 상태, 기다림을 보는 테스트만 끝나지 않은 것으로 바꿈
    private var foodDictionaryGate = CompletableDeferred(Unit)
    private var foodDictionaryFails = false

    // 단계와 상태 코드만 기록하는 가짜 구현 (Firebase 없음)
    private class FakeLoginFailureReporter : LoginFailureReporter {
        val reports = mutableListOf<Pair<String, Int?>>()
        override fun report(step: String, status: Int?) {
            reports += step to status
        }
    }

    @Before
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
        failureReporter = FakeLoginFailureReporter()
        stepEvents = FakeStepEventReporter()
        foodDictionaryLoader = FoodDictionaryLoader(CoroutineScope(SupervisorJob() + Dispatchers.Main)) {
            foodDictionaryGate.await()
            if (foodDictionaryFails) throw IOException("disk full")
        }
        foodDictionaryLoader.start()
        mainDispatcherRule.advance()
        viewModel = newViewModel(stepEvents)
    }

    private fun newViewModel(stepEvents: StepEventReporter) =
        LoginViewModel(
            createUserOnChannelUseCase = CreateUserOnChannelUseCase(fakeUserRepository),
            saveUserUseCase = SaveUserUseCase(fakeUserRepository),
            createUserOnServerUseCase = CreateUserOnServerUseCase(fakeUserRepository),
            getUserDefaultFridgeUseCase = GetUserDefaultFridgeUseCase(fakeUserRepository),
            getLocalUserFcmTokenUseCase = GetLocalUserFcmTokenUseCase(fakeUserRepository),
            updateUserFcmTokenUseCase = UpdateUserFcmTokenUseCase(fakeUserRepository),
            getApiUsageUseCase = GetApiUsageUseCase(fakeUserRepository),
            updateApiUsageUseCase = UpdateApiUsageUseCase(fakeUserRepository),
            loadUserUseCase = LoadUserUseCase(fakeUserRepository),
            clearUserUseCase = ClearUserUseCase(fakeUserRepository),
            foodDictionaryLoader = foodDictionaryLoader,
            failureReporter = failureReporter,
            stepEvents = stepEvents
        )

    private fun login(channel: Channel) {
        viewModel.createUserOnChannel(channel)
        mainDispatcherRule.advance()
    }

    @Test
    fun `초기 상태는 Loading이어야 한다`() {
        assertEquals(LoginState.Loading, viewModel.state.value)
    }

    @Test
    fun `ViewModel이 정상적으로 생성되어야 한다`() {
        // ViewModel 생성 확인
        assertEquals(LoginState.Loading, viewModel.state.value)
        assertFalse(viewModel.isLoginInProgress.value)
    }

    @Test
    fun `게스트 가입 중 기본 냉장고 조회가 실패하면 만든 계정을 미완료 상태로 저장해 둔다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)

        login(Channel.GUEST)

        assertEquals(LoginState.Error, viewModel.state.value)
        val saved = fakeUserRepository.loadUser()
        assertEquals("temp", saved.accountType)
        assertEquals("test-access-token", saved.accessToken)
        assertEquals("test-refresh-token", saved.refreshToken)
        // 기본 냉장고 id 가 없으므로 온보딩은 완료된 세션으로 보지 않고 냉장고부터 다시 조회한다
        assertEquals("", saved.defaultFridgeId)
    }

    @Test
    fun `기본 냉장고 조회가 한 번 실패한 뒤 다시 시도하면 계정을 새로 만들지 않고 로그인을 마친다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)

        login(Channel.GUEST)
        assertEquals(LoginState.Error, viewModel.state.value)
        val createdId = fakeUserRepository.loadUser().id

        login(Channel.GUEST)

        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(1, fakeUserRepository.channelCreateCallCount)
        assertEquals(2, fakeUserRepository.defaultFridgeCallCount)
        val saved = fakeUserRepository.loadUser()
        assertEquals(createdId, saved.id)
        assertEquals("fridge-1", saved.defaultFridgeId)
    }

    @Test
    fun `미완료 게스트가 저장되어 있어도 카카오 로그인은 그 계정으로 이어가지 않는다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)
        login(Channel.GUEST)

        login(Channel.KAKAO)

        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(2, fakeUserRepository.channelCreateCallCount)
        assertEquals("KAKAO", fakeUserRepository.loadUser().accountType)
    }

    @Test
    fun `이어서 진행한 게스트의 기본 냉장고 조회를 서버가 거부하면 저장된 계정을 지우고 다음 시도는 계정을 새로 만든다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)
        login(Channel.GUEST)
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)

        login(Channel.GUEST)

        assertEquals(LoginState.Error, viewModel.state.value)
        assertEquals(1, fakeUserRepository.channelCreateCallCount)
        assertEquals("", fakeUserRepository.loadUser().accessToken)

        login(Channel.GUEST)

        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(2, fakeUserRepository.channelCreateCallCount)
        assertEquals("fridge-1", fakeUserRepository.loadUser().defaultFridgeId)
    }

    @Test
    fun `이어서 진행한 게스트의 기본 냉장고 조회가 네트워크 오류로 실패하면 저장된 계정을 그대로 둔다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)
        login(Channel.GUEST)
        val createdId = fakeUserRepository.loadUser().id
        fakeUserRepository.defaultFridgeErrors += Resource.Error("offline", status = Resource.STATUS_NETWORK_ERROR)

        login(Channel.GUEST)

        assertEquals(LoginState.Error, viewModel.state.value)
        assertEquals(createdId, fakeUserRepository.loadUser().id)

        login(Channel.GUEST)

        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(1, fakeUserRepository.channelCreateCallCount)
        assertEquals(createdId, fakeUserRepository.loadUser().id)
    }

    @Test
    fun `카카오 로그인은 서버에 요청하기 전에 저장된 미완료 게스트를 지운다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 500", status = 500)
        login(Channel.GUEST)
        assertEquals("temp", fakeUserRepository.loadUser().accountType)

        login(Channel.KAKAO)

        assertEquals(LoginState.Success, viewModel.state.value)
        // 서버에 카카오 사용자를 만드는 시점에는 게스트의 토큰이 저장돼 있지 않아야 한다
        assertEquals("", fakeUserRepository.storedAccessTokenAtServerCreate)
        assertEquals("KAKAO", fakeUserRepository.loadUser().accountType)
    }

    @Test
    fun `첫 시도에 성공하는 게스트 가입은 계정을 한 번만 만든다`() {
        fakeUserRepository.clearUser()

        login(Channel.GUEST)

        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(1, fakeUserRepository.channelCreateCallCount)
        assertEquals("fridge-1", fakeUserRepository.loadUser().defaultFridgeId)
        assertTrue(failureReporter.reports.isEmpty())
    }

    @Test
    fun `로그인이 진행되는 동안에만 진행 중 상태여야 한다`() {
        fakeUserRepository.clearUser()

        viewModel.createUserOnChannel(Channel.GUEST)
        assertTrue(viewModel.isLoginInProgress.value)

        // 진행 중의 추가 탭은 무시
        viewModel.createUserOnChannel(Channel.GUEST)
        mainDispatcherRule.advance()

        assertFalse(viewModel.isLoginInProgress.value)
        assertEquals(LoginState.Success, viewModel.state.value)
        assertEquals(1, fakeUserRepository.channelCreateCallCount)
    }

    @Test
    fun `실패하면 진행 중 상태가 풀리고 단계와 상태 코드만 기록한다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 503", status = 503)

        login(Channel.GUEST)

        assertFalse(viewModel.isLoginInProgress.value)
        assertEquals(listOf<Pair<String, Int?>>(STEP_DEFAULT_FRIDGE to 503), failureReporter.reports)
    }

    @Test
    fun `게스트 계정 생성이 거부되면 guest_create 단계로 기록한다`() {
        fakeUserRepository.channelLoginError = Resource.Error("HTTP 500", status = 500)

        login(Channel.GUEST)

        assertFalse(viewModel.isLoginInProgress.value)
        assertEquals(listOf<Pair<String, Int?>>(STEP_GUEST_CREATE to 500), failureReporter.reports)
    }

    @Test
    fun `요청 한도(429)로 거부된 게스트 계정 생성은 실패로 기록하지 않는다`() {
        fakeUserRepository.channelLoginError = Resource.Error("HTTP 429", status = 429)

        login(Channel.GUEST)

        assertFalse(viewModel.isLoginInProgress.value)
        assertEquals(LoginState.Error, viewModel.state.value)
        assertTrue(failureReporter.reports.isEmpty())
    }

    @Test
    fun `네트워크 오류로 실패한 게스트 계정 생성은 실패로 기록한다`() {
        fakeUserRepository.channelLoginError = Resource.Error("offline", status = Resource.STATUS_NETWORK_ERROR)

        login(Channel.GUEST)

        assertEquals(
            listOf<Pair<String, Int?>>(STEP_GUEST_CREATE to Resource.STATUS_NETWORK_ERROR),
            failureReporter.reports
        )
    }

    @Test
    fun `사용자가 카카오·네이버 로그인을 취소하면 진행 중 상태가 풀리고 실패로 기록하지 않는다`() {
        fakeUserRepository.channelLoginError = Resource.Error("cancelled", status = Resource.STATUS_CANCELLED)

        login(Channel.KAKAO)
        assertFalse(viewModel.isLoginInProgress.value)

        login(Channel.NAVER)
        assertFalse(viewModel.isLoginInProgress.value)
        assertEquals(LoginState.Error, viewModel.state.value)
        assertTrue(failureReporter.reports.isEmpty())
    }

    // --- 가입 전 단계 이벤트 (법무 2026-12-23, 7절 5) ---

    @Test
    fun `로그인 화면이 보이면 login_shown 을 보낸다`() {
        viewModel.onLoginShown()

        assertEquals(listOf("login_shown"), stepEvents.calls)
    }

    @Test
    fun `버튼 세 개는 각각 자기 채널의 login_tap 을 보낸다`() {
        fakeUserRepository.channelLoginError = Resource.Error("HTTP 500", status = 500)

        Channel.entries.forEach(::login)

        assertEquals(
            listOf("login_tap:KAKAO", "login_tap:NAVER", "login_tap:GUEST"),
            stepEvents.calls.filter { it.startsWith("login_tap") }
        )
    }

    @Test
    fun `로그인에 성공하면 단계가 빈 login_result ok 를 보낸다`() {
        fakeUserRepository.clearUser()

        login(Channel.GUEST)
        assertEquals(LoginState.Success, viewModel.state.value)

        assertEquals(listOf("login_tap:GUEST", "login_result:GUEST:ok::null"), stepEvents.calls)
    }

    @Test
    fun `카카오 로그인에 성공하면 카카오 채널의 login_result ok 를 보낸다`() {
        fakeUserRepository.clearUser()

        login(Channel.KAKAO)
        assertEquals(LoginState.Success, viewModel.state.value)

        assertEquals(listOf("login_tap:KAKAO", "login_result:KAKAO:ok::null"), stepEvents.calls)
    }

    @Test
    fun `로그인에 실패하면 단계와 상태 코드가 든 login_result fail 을 보낸다`() {
        fakeUserRepository.clearUser()
        fakeUserRepository.defaultFridgeErrors += Resource.Error("HTTP 503", status = 503)

        login(Channel.GUEST)

        assertEquals(listOf("login_tap:GUEST", "login_result:GUEST:fail:default_fridge:503"), stepEvents.calls)
    }

    @Test
    fun `네트워크 오류로 실패하면 앱의 상태값이 든 login_result fail 을 보낸다`() {
        fakeUserRepository.channelLoginError = Resource.Error("offline", status = Resource.STATUS_NETWORK_ERROR)

        login(Channel.NAVER)

        assertEquals(listOf("login_tap:NAVER", "login_result:NAVER:fail:naver_sdk:-2"), stepEvents.calls)
    }

    @Test
    fun `사용자가 직접 취소하면 login_result cancel 을 보낸다`() {
        fakeUserRepository.channelLoginError = Resource.Error("cancelled", status = Resource.STATUS_CANCELLED)

        login(Channel.KAKAO)

        assertEquals(listOf("login_tap:KAKAO", "login_result:KAKAO:cancel:kakao_sdk:-3"), stepEvents.calls)
    }

    @Test
    fun `서버가 429 로 답하면 login_result limit 을 보낸다`() {
        fakeUserRepository.channelLoginError = Resource.Error("HTTP 429", status = 429)

        login(Channel.GUEST)

        assertEquals(listOf("login_tap:GUEST", "login_result:GUEST:limit:guest_create:429"), stepEvents.calls)
    }

    @Test
    fun `진행 중에 다시 누른 버튼은 시도를 시작하지 않으므로 이벤트도 없고, 결과는 시도마다 한 번이다`() {
        fakeUserRepository.clearUser()

        viewModel.createUserOnChannel(Channel.GUEST)
        viewModel.createUserOnChannel(Channel.KAKAO)
        mainDispatcherRule.advance()

        assertEquals(listOf("login_tap:GUEST", "login_result:GUEST:ok::null"), stepEvents.calls)
    }

    // --- 7절 4: 이벤트 전송이 실패하거나 끝나지 않아도 로그인 흐름은 같다 ---

    @Test
    fun `이벤트 전송이 실패해도 로그인 결과는 같다`() {
        val scope = CoroutineScope(Dispatchers.IO)
        try {
            viewModel = newViewModel(realReporter(scope) { throw IOException("no network") })
            fakeUserRepository.clearUser()

            viewModel.onLoginShown()
            login(Channel.GUEST)

            assertEquals(LoginState.Success, viewModel.state.value)
            assertFalse(viewModel.isLoginInProgress.value)
            assertTrue(failureReporter.reports.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `이벤트 전송이 끝나지 않아도 로그인은 기다리지 않고 끝난다`() {
        val scope = CoroutineScope(Dispatchers.IO)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        try {
            // 응답이 오지 않는 서버: 첫 전송이 풀어 줄 때까지 돌아오지 않는다
            viewModel = newViewModel(realReporter(scope) { entered.countDown(); release.await() })
            fakeUserRepository.clearUser()

            viewModel.onLoginShown()
            login(Channel.GUEST)

            // 로그인은 끝났고, 전송은 아직 붙잡혀 있다
            assertEquals(LoginState.Success, viewModel.state.value)
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertEquals(1L, release.count)
        } finally {
            release.countDown()
            scope.cancel()
        }
    }

    private fun realReporter(scope: CoroutineScope, sender: StepEventSender) = DefaultStepEventReporter(
        enabled = true,
        session = StepEventSession(),
        device = FakeStepEventDevice(),
        sender = sender,
        scope = scope,
        elapsedMs = { 0L }
    )

    // 음식 사전을 아직 준비하는 중인 첫 실행으로 바꿈
    private fun foodDictionaryStillLoading() {
        foodDictionaryGate = CompletableDeferred()
        foodDictionaryLoader.start()
        mainDispatcherRule.advance()
    }

    @Test
    fun `음식 사전이 준비되기 전에 로그인이 끝나면 진행 표시를 둔 채 기다렸다가 홈으로 간다`() {
        foodDictionaryStillLoading()

        login(Channel.KAKAO)

        assertEquals(LoginState.Loading, viewModel.state.value)
        assertTrue(viewModel.isLoginInProgress.value)

        foodDictionaryGate.complete(Unit)
        mainDispatcherRule.advance()

        assertEquals(LoginState.Success, viewModel.state.value)
        assertFalse(viewModel.isLoginInProgress.value)
    }

    @Test
    fun `음식 사전 준비가 실패해도 로그인한 사용자는 홈으로 간다`() {
        foodDictionaryFails = true
        foodDictionaryStillLoading()
        login(Channel.KAKAO)
        assertEquals(LoginState.Loading, viewModel.state.value)

        foodDictionaryGate.complete(Unit)
        mainDispatcherRule.advance()

        assertEquals(LoginState.Success, viewModel.state.value)
        assertFalse(viewModel.isLoginInProgress.value)
    }

    @Test
    fun `음식 사전을 기다리는 동안에도 login_result 는 로그인이 끝난 때 한 번만 보낸다`() {
        foodDictionaryStillLoading()

        login(Channel.KAKAO)
        val whileWaiting = stepEvents.calls.toList()
        viewModel.createUserOnChannel(Channel.KAKAO)
        foodDictionaryGate.complete(Unit)
        mainDispatcherRule.advance()

        assertEquals(listOf("login_tap:KAKAO", "login_result:KAKAO:ok::null"), whileWaiting)
        assertEquals(whileWaiting, stepEvents.calls)
    }
}
