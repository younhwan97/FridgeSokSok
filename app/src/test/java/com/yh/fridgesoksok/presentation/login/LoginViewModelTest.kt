package com.yh.fridgesoksok.presentation.login

import com.yh.fridgesoksok.MainDispatcherRule
import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.LoginFailureReporter
import com.yh.fridgesoksok.common.Resource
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: LoginViewModel
    private lateinit var fakeUserRepository: FakeUserRepository
    private lateinit var failureReporter: FakeLoginFailureReporter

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
        viewModel = LoginViewModel(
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
            failureReporter = failureReporter
        )
    }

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
}
