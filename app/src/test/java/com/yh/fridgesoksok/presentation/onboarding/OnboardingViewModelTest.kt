package com.yh.fridgesoksok.presentation.onboarding

import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.DefaultStepEventReporter
import com.yh.fridgesoksok.common.FakeStepEventDevice
import com.yh.fridgesoksok.common.FakeStepEventReporter
import com.yh.fridgesoksok.common.StepEventReporter
import com.yh.fridgesoksok.common.StepEventSender
import com.yh.fridgesoksok.common.StepEventSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import com.yh.fridgesoksok.data.repository.FakeUserRepository
import com.yh.fridgesoksok.domain.usecase.GetApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.GetLocalUserFcmTokenUseCase
import com.yh.fridgesoksok.domain.usecase.GetServerStatusUseCase
import com.yh.fridgesoksok.domain.usecase.GetUserDefaultFridgeUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.ReissueUserTokenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateApiUsageUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUserFcmTokenUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUserUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.User
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: OnboardingViewModel
    private lateinit var fakeUserRepository: FakeUserRepository
    private lateinit var stepEvents: FakeStepEventReporter

    @Before
    fun setUp() {
        fakeUserRepository = FakeUserRepository()
        stepEvents = FakeStepEventReporter()
        viewModel = newViewModel(stepEvents)
    }

    private fun newViewModel(stepEvents: StepEventReporter) =
        OnboardingViewModel(
            getServerStatusUseCase = GetServerStatusUseCase(fakeUserRepository),
            loadUserUseCase = LoadUserUseCase(fakeUserRepository),
            updateUserUseCase = UpdateUserUseCase(fakeUserRepository),
            reissueUserTokenUseCase = ReissueUserTokenUseCase(fakeUserRepository),
            getUserDefaultFridgeUseCase = GetUserDefaultFridgeUseCase(fakeUserRepository),
            getLocalUserFcmTokenUseCase = GetLocalUserFcmTokenUseCase(fakeUserRepository),
            updateUserFcmTokenUseCase = UpdateUserFcmTokenUseCase(fakeUserRepository),
            getApiUsageUseCase = GetApiUsageUseCase(fakeUserRepository),
            updateApiUsageUseCase = UpdateApiUsageUseCase(fakeUserRepository),
            stepEvents = stepEvents
        )

    @Test
    fun `ViewModel이 정상적으로 생성되어야 한다`() {
        // ViewModel 생성 확인
        assertNotNull(viewModel)
    }

    @Test
    fun `start 를 호출하기 전에는 온보딩을 시작하지 않아야 한다`() = runTest {
        mainDispatcherRule.advance()

        assertEquals(0, fakeUserRepository.reissueCallCount)
        assertEquals(OnboardingState.Loading, viewModel.state.value)
    }

    @Test
    fun `start 를 여러 번 호출해도 온보딩은 한 번만 실행되어야 한다`() = runTest {
        viewModel.start()
        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(1, fakeUserRepository.reissueCallCount)
        assertEquals(OnboardingState.Success, viewModel.state.value)
    }

    @Test
    fun `토큰 검증 호출 없이 재발급만 하고, 저장된 냉장고 id 가 있으면 조회를 생략해야 한다`() = runTest {
        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(0, fakeUserRepository.validateCallCount)
        assertEquals(1, fakeUserRepository.reissueCallCount)
        assertEquals(0, fakeUserRepository.defaultFridgeCallCount)
        assertEquals(OnboardingState.Success, viewModel.state.value)
    }

    @Test
    fun `저장된 냉장고 id 가 없으면 기본 냉장고를 조회해야 한다`() = runTest {
        runBlocking {
            fakeUserRepository.saveUser(
                User("user-1", "access", "refresh", "tester", "GUEST", defaultFridgeId = "")
            ).first()
        }

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(1, fakeUserRepository.defaultFridgeCallCount)
        assertEquals("fridge-1", fakeUserRepository.loadUser().defaultFridgeId)
        assertEquals(OnboardingState.Success, viewModel.state.value)
    }

    @Test
    fun `토큰 재발급이 실패하면 온보딩이 실패해야 한다`() = runTest {
        fakeUserRepository.reissueError = Resource.Error("Invalid or expired refresh token", status = 400)

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(OnboardingState.Error, viewModel.state.value)
    }

    @Test
    fun `인터넷이 없어도 로그인해 둔 사용자는 오프라인으로 홈에 들어가야 한다`() = runTest {
        fakeUserRepository.reissueError = Resource.Error("timeout", status = Resource.STATUS_NETWORK_ERROR)

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(OnboardingState.Success, viewModel.state.value)
    }

    @Test
    fun `인터넷이 없고 냉장고 정보도 없으면 로그인 화면이 아니라 재시도 화면이어야 한다`() = runTest {
        runBlocking {
            fakeUserRepository.saveUser(
                User("user-1", "access", "refresh", "tester", "GUEST", defaultFridgeId = "")
            ).first()
        }
        fakeUserRepository.reissueError = Resource.Error("timeout", status = Resource.STATUS_NETWORK_ERROR)

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(OnboardingState.Error, viewModel.state.value)
        assertEquals(false, viewModel.isServerConnected.value)
    }

    // --- 가입 전 단계 이벤트 (법무 2026-12-23) ---

    @Test
    fun `첫 화면이 시작되면 app_open 을, 시작 확인이 끝나면 start_check ok 를 보낸다`() = runTest {
        viewModel.start()
        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(listOf("app_open:true", "start_check:ok:null"), stepEvents.calls)
    }

    @Test
    fun `start 를 호출하기 전에는 이벤트를 보내지 않는다`() = runTest {
        mainDispatcherRule.advance()

        assertEquals(emptyList<String>(), stepEvents.calls)
    }

    @Test
    fun `저장된 로그인 정보가 없으면 app_open 의 has_user 는 false 다`() = runTest {
        fakeUserRepository.clearUser()

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(listOf("app_open:false", "start_check:ok:null"), stepEvents.calls)
        assertEquals(OnboardingState.Error, viewModel.state.value)
    }

    @Test
    fun `인터넷이 없으면 start_check offline 을 보낸다`() = runTest {
        fakeUserRepository.serverStatusError = Resource.Error("timeout", status = Resource.STATUS_NETWORK_ERROR)

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(listOf("app_open:true", "start_check:offline:-2"), stepEvents.calls)
        // 로그인해 둔 사용자는 그대로 오프라인으로 들어간다
        assertEquals(OnboardingState.Success, viewModel.state.value)
    }

    @Test
    fun `서버가 오류로 답하면 상태 코드가 든 start_check fail 을 보낸다`() = runTest {
        fakeUserRepository.serverStatusError = Resource.Error("HTTP 503", status = 503)

        viewModel.start()
        mainDispatcherRule.advance()

        assertEquals(listOf("app_open:true", "start_check:fail:503"), stepEvents.calls)
        assertEquals(OnboardingState.Error, viewModel.state.value)
        assertEquals(false, viewModel.isServerConnected.value)
    }

    @Test
    fun `다시 시도하면 start_check 만 다시 보낸다`() = runTest {
        fakeUserRepository.serverStatusError = Resource.Error("HTTP 503", status = 503)
        viewModel.start()
        mainDispatcherRule.advance()
        fakeUserRepository.serverStatusError = null

        viewModel.retryOnboarding()
        mainDispatcherRule.advance()

        assertEquals(listOf("app_open:true", "start_check:fail:503", "start_check:ok:null"), stepEvents.calls)
    }

    // --- 법무 7절 4: 이벤트 전송이 실패하거나 끝나지 않아도 시작 흐름은 같다 ---

    @Test
    fun `이벤트 전송이 실패해도 온보딩 결과는 같다`() = runTest {
        val scope = CoroutineScope(Dispatchers.IO)
        try {
            viewModel = newViewModel(realReporter(scope) { throw IOException("no network") })

            viewModel.start()
            mainDispatcherRule.advance()

            assertEquals(OnboardingState.Success, viewModel.state.value)
            assertEquals(1, fakeUserRepository.reissueCallCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `이벤트 전송이 끝나지 않아도 온보딩은 기다리지 않고 끝난다`() = runTest {
        val scope = CoroutineScope(Dispatchers.IO)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        try {
            // 응답이 오지 않는 서버: 풀어 줄 때까지 돌아오지 않는다
            viewModel = newViewModel(realReporter(scope) { entered.countDown(); release.await() })

            viewModel.start()
            mainDispatcherRule.advance()

            // 온보딩은 끝났고, 전송은 아직 붙잡혀 있다
            assertEquals(OnboardingState.Success, viewModel.state.value)
            assertEquals(true, entered.await(5, TimeUnit.SECONDS))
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
}
