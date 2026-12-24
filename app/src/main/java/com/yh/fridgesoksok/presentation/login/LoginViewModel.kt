package com.yh.fridgesoksok.presentation.login

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.common.LoginFailureReporter
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.StepEventReporter
import com.yh.fridgesoksok.domain.model.ApiUsage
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
import com.yh.fridgesoksok.presentation.common.constants.HttpConstants.HTTP_TOO_MANY_REQUESTS
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.LOGIN_FAILED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.LOGIN_TOO_MANY_REQUESTS
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.NETWORK_ERROR
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.SERVER_ERROR
import com.yh.fridgesoksok.presentation.model.UserModel
import com.yh.fridgesoksok.presentation.model.toDomain
import com.yh.fridgesoksok.presentation.model.toPresentation
import com.yh.fridgesoksok.presentation.onboarding.FoodDictionaryLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "Login"

// 서버가 게스트(임시) 계정에 붙이는 accountType
private const val GUEST_ACCOUNT_TYPE = "temp"

// 실패 기록용 단계 이름 (LoginFailureReporter)
internal const val STEP_GUEST_CREATE = "guest_create"
internal const val STEP_KAKAO_SDK = "kakao_sdk"
internal const val STEP_NAVER_SDK = "naver_sdk"
internal const val STEP_SERVER_LOGIN = "server_login"
internal const val STEP_DEFAULT_FRIDGE = "default_fridge"
internal const val STEP_SAVE_USER = "save_user"
internal const val STEP_API_USAGE = "api_usage"

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val createUserOnChannelUseCase: CreateUserOnChannelUseCase,
    private val saveUserUseCase: SaveUserUseCase,
    private val createUserOnServerUseCase: CreateUserOnServerUseCase,
    private val getUserDefaultFridgeUseCase: GetUserDefaultFridgeUseCase,
    private val getLocalUserFcmTokenUseCase: GetLocalUserFcmTokenUseCase,
    private val updateUserFcmTokenUseCase: UpdateUserFcmTokenUseCase,
    private val getApiUsageUseCase: GetApiUsageUseCase,
    private val updateApiUsageUseCase: UpdateApiUsageUseCase,
    private val loadUserUseCase: LoadUserUseCase,
    private val clearUserUseCase: ClearUserUseCase,
    private val foodDictionaryLoader: FoodDictionaryLoader,
    private val failureReporter: LoginFailureReporter = LoginFailureReporter.None,
    private val stepEvents: StepEventReporter = StepEventReporter.None
) : ViewModel() {

    // 진행 중인 로그인 시도의 채널 (단계 이벤트 login_result 용)
    private var attemptChannel: Channel? = null

    /**
     * 로그인 화면이 보일 때 (단계 이벤트 login_shown)
     */
    fun onLoginShown() = stepEvents.loginShown()

    private val _state = MutableStateFlow<LoginState>(LoginState.Loading)
    val state = _state.asStateFlow()

    private val _errorMessage = MutableSharedFlow<Int>() // @StringRes
    val errorMessage = _errorMessage.asSharedFlow()

    // 로그인 진행 중 여부 (화면은 진행 표시를 띄우고, 버튼 연타로 로그인 흐름이 두 번 실행되는 것을 막는다)
    private val _isLoginInProgress = MutableStateFlow(false)
    val isLoginInProgress = _isLoginInProgress.asStateFlow()

    /**
     * 소셜 로그인 (카카오, 네이버) 또는 게스트 로그인
     */
    fun createUserOnChannel(channel: Channel) {
        if (_isLoginInProgress.value || _state.value is LoginState.Success) {
            Logger.d(TAG, "로그인 진행 중 → 중복 요청 무시: $channel")
            return
        }
        _isLoginInProgress.value = true
        Logger.i(TAG, "로그인 시도: $channel")
        attemptChannel = channel
        stepEvents.loginTap(channel)

        // 게스트 계정을 만든 뒤 다음 단계에서 실패했다면 계정을 새로 만들지 않고 저장해 둔 토큰으로 이어서 진행
        if (channel == Channel.GUEST) {
            val pendingGuest = pendingGuest()
            if (pendingGuest != null) {
                Logger.i(TAG, "미완료 게스트 계정으로 이어서 진행")
                getUserDefaultFridge(pendingGuest, resumedGuest = true)
                return
            }
        }

        val channelStep = when (channel) {
            Channel.KAKAO -> STEP_KAKAO_SDK
            Channel.NAVER -> STEP_NAVER_SDK
            Channel.GUEST -> STEP_GUEST_CREATE
        }

        createUserOnChannelUseCase(channel).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val userModel = result.data?.let(UserModel::fromLocal)
                    if (userModel == null || !userModel.isValid()) {
                        fail(channelStep, "로그인 정보를 가져올 수 없습니다")
                        return@onEach
                    }

                    Logger.d(TAG, "채널 로그인 성공: ${userModel.accountType}")

                    // 게스트 계정은 서버 생성 단계를 건너뛰고, 토큰을 먼저 저장한 뒤 냉장고 조회
                    if (userModel.accountType == GUEST_ACCOUNT_TYPE) {
                        savePendingGuest(userModel)
                    } else {
                        // 저장해 둔 미완료 게스트의 토큰이 소셜 로그인 요청의 재시도에 쓰이지 않도록 먼저 지움
                        if (pendingGuest() != null) clearStoredUser()
                        createUserOnServer(userModel)
                    }
                }

                is Resource.Error -> fail(channelStep, "${channel.name} 로그인 실패: ${result.message}", result.status)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 로컬에 저장된, 가입이 끝나지 않은 게스트 계정 (토큰은 있고 기본 냉장고 id 는 없음). 없으면 null
     */
    private fun pendingGuest(): UserModel? =
        UserModel.fromLocal(loadUserUseCase()).takeIf {
            it.isValid() && it.accountType == GUEST_ACCOUNT_TYPE && it.defaultFridgeId.isBlank()
        }

    /**
     * 로컬에 저장된 사용자 정보를 지움 (더 쓸 수 없는 미완료 게스트 계정을 버릴 때)
     */
    private suspend fun clearStoredUser() {
        clearUserUseCase().collect { result ->
            if (result is Resource.Error) Logger.e(TAG, "저장된 사용자 정보 삭제 실패")
        }
    }

    /**
     * 게스트 계정은 생성 직후 토큰을 로컬에 저장 (기본 냉장고 id 는 비워 둠 = 가입 미완료)
     * 다음 단계가 실패해도 만든 계정을 잃지 않고, 다시 시도하면 [pendingGuest] 로 이어서 진행한다.
     * 온보딩은 기본 냉장고 id 가 없는 사용자를 완료된 세션으로 보지 않고 냉장고부터 다시 조회한다.
     * 여기서 저장에 실패해도 로그인은 계속 진행 (마지막 단계에서 다시 저장)
     */
    private fun savePendingGuest(user: UserModel) {
        val pendingUser = user.withDefaultFridgeId("")
        saveUserUseCase(pendingUser.toDomain()).onEach { result ->
            when (result) {
                is Resource.Success, is Resource.Error -> {
                    if (result.data != true) Logger.e(TAG, "게스트 계정 임시 저장 실패 (계속 진행)")
                    getUserDefaultFridge(pendingUser)
                }

                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 서버에 사용자 정보 생성 및 토큰 발급
     */
    private fun createUserOnServer(user: UserModel) {
        createUserOnServerUseCase(user = user.toDomain()).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val userModel = result.data?.let(UserModel::fromLocal)
                    if (userModel == null || !userModel.isValid()) {
                        fail(STEP_SERVER_LOGIN, "서버 인증 실패")
                        return@onEach
                    }

                    Logger.d(TAG, "서버 유저 생성 성공: ${userModel.username}")

                    // 서버로부터 받은 토큰 정보로 업데이트
                    val updatedUser = user.withUpdatedUserInfo(
                        newAccess = userModel.accessToken,
                        newRefresh = userModel.refreshToken,
                        newName = userModel.username,
                        newAccountType = userModel.accountType
                    )
                    getUserDefaultFridge(updatedUser)
                }

                is Resource.Error -> fail(STEP_SERVER_LOGIN, "서버 인증 실패: ${result.message}", result.status)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 사용자의 기본 냉장고 정보 조회
     * @param resumedGuest 저장해 둔 미완료 게스트 계정([pendingGuest])으로 이어서 진행하는 경우
     */
    private fun getUserDefaultFridge(user: UserModel, resumedGuest: Boolean = false) {
        getUserDefaultFridgeUseCase(user.accessToken).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val fridgeModel = result.data?.toPresentation()
                    if (fridgeModel == null || !fridgeModel.isValid()) {
                        fail(STEP_DEFAULT_FRIDGE, "냉장고 정보를 가져올 수 없습니다")
                        return@onEach
                    }

                    Logger.d(TAG, "기본 냉장고 조회 성공: ${fridgeModel.id}")

                    // 저장해 둔 게스트는 조회 도중 토큰이 재발급됐을 수 있으므로 저장된 최신 토큰을 사용
                    val latestUser = if (user.accountType == GUEST_ACCOUNT_TYPE) pendingGuest() ?: user else user
                    val updatedUser = latestUser.withDefaultFridgeId(fridgeModel.id)
                    saveUser(updatedUser)
                }

                is Resource.Error -> {
                    // 이어서 진행한 게스트 계정을 서버가 거부하면(HTTP 상태 코드) 저장해 둔 계정을 지워 다음 시도는 새로 시작
                    // 네트워크 오류는 계정이 살아 있으므로 그대로 두고 다시 이어서 진행
                    val status = result.status
                    if (resumedGuest && status != null && status > 0) clearStoredUser()
                    fail(STEP_DEFAULT_FRIDGE, "냉장고 정보 조회 실패: ${result.message}", status)
                }

                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 로컬에 사용자 정보 저장
     */
    private fun saveUser(user: UserModel) {
        saveUserUseCase(user.toDomain()).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val isUserSaved = result.data ?: false
                    if (!isUserSaved) {
                        fail(STEP_SAVE_USER, "사용자 정보 저장 실패")
                        return@onEach
                    }

                    Logger.d(TAG, "유저 로컬 저장 성공: ${user.username}")
                    getApiUsage()
                }

                is Resource.Error -> fail(STEP_SAVE_USER, "사용자 정보 저장 실패: ${result.message}", result.status)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * API 사용량 및 호출 제한 정보 조회
     */
    private fun getApiUsage() {
        getApiUsageUseCase().onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val usages = result.data
                    if (usages.isNullOrEmpty()) {
                        fail(STEP_API_USAGE, "API 정보를 가져올 수 없습니다")
                        return@onEach
                    }

                    Logger.d(TAG, "API 사용량 정보 조회 성공")
                    updateApiUsage(usages)
                }

                is Resource.Error -> fail(STEP_API_USAGE, "API 정보 조회 실패: ${result.message}", result.status)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * API 사용량 및 호출 제한 정보를 로컬에 저장
     */
    private fun updateApiUsage(usages: List<ApiUsage>) {
        updateApiUsageUseCase(usages).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val success = result.data ?: false
                    if (!success) {
                        fail(STEP_API_USAGE, "API 정보 저장 실패")
                        return@onEach
                    }

                    Logger.d(TAG, "API 사용량 정보 저장 성공")
                    updateUserFcmToken()
                }

                is Resource.Error -> fail(STEP_API_USAGE, "API 정보 저장 실패: ${result.message}", result.status)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * FCM 토큰 서버 동기화 (선택)
     * 토큰이 아직 없거나 동기화에 실패해도 로그인은 성공 처리 (다음 실행 시 온보딩에서 다시 동기화)
     */
    private fun updateUserFcmToken() {
        val fcmToken = getLocalUserFcmTokenUseCase()

        if (fcmToken.isBlank()) {
            Logger.d(TAG, "FCM 토큰 없음 (선택적 단계 스킵)")
            success()
            return
        }

        updateUserFcmTokenUseCase(fcmToken).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    Logger.d(TAG, "FCM 토큰 갱신 완료")
                    success()
                }

                is Resource.Error -> {
                    Logger.d(TAG, "FCM 토큰 갱신 실패 (선택적 단계): ${result.message}")
                    success()
                }

                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    /**
     * 로그인 프로세스 성공 처리
     * 첫 실행에서는 음식 사전을 아직 준비하는 중일 수 있으므로, 진행 표시를 둔 채 끝나기를 기다렸다가 홈으로 보냄
     * (준비가 실패해도 끝난 것으로 보고 들어감). 로그인 결과 이벤트는 기다리지 않고 바로 보냄
     */
    private fun success() {
        Logger.i(TAG, "로그인 성공")
        reportLoginResult(StepEventReporter.OUTCOME_OK, step = "", status = null)
        viewModelScope.launch {
            foodDictionaryLoader.isFinished.first { it }
            _isLoginInProgress.value = false
            _state.value = LoginState.Success
        }
    }

    // 단계 이벤트 login_result: 시도 하나에 한 번 (채널, 결과, 단계, 상태 코드만)
    private fun reportLoginResult(outcome: String, step: String, status: Int?) {
        val channel = attemptChannel ?: return
        attemptChannel = null
        stepEvents.loginResult(channel, outcome, step, status)
    }

    /**
     * 로그인 프로세스 실패 처리
     * @param step 실패한 단계 (STEP_*, 실패 기록용)
     * @param reason 로그용 상세 사유 (사용자에게 노출하지 않음)
     * @param status Resource.Error 의 상태 코드 (HTTP 코드 또는 Resource.STATUS_*)
     */
    private fun fail(step: String, reason: String, status: Int? = null) {
        Logger.e(TAG, "$reason → 로그인 실패")
        _isLoginInProgress.value = false
        _state.value = LoginState.Error
        reportLoginResult(
            outcome = when (status) {
                Resource.STATUS_CANCELLED -> StepEventReporter.OUTCOME_CANCEL
                HTTP_TOO_MANY_REQUESTS -> StepEventReporter.OUTCOME_LIMIT
                else -> StepEventReporter.OUTCOME_FAIL
            },
            step = step,
            status = status
        )

        // 사용자가 직접 취소한 것과 요청 한도 초과(429)는 예상된 결과이므로 기록하지 않음 (단계와 상태 코드만 기록)
        if (status != Resource.STATUS_CANCELLED && status != HTTP_TOO_MANY_REQUESTS) {
            failureReporter.report(step, status)
        }

        val message = loginErrorMessage(status) ?: return
        viewModelScope.launch {
            _errorMessage.emit(message)
        }
    }
}

/**
 * 로그인 실패 시 사용자에게 보여줄 안내 문구 (사용자가 직접 취소한 경우는 null)
 */
@StringRes
internal fun loginErrorMessage(status: Int?): Int? = when {
    status == Resource.STATUS_CANCELLED -> null
    status == HTTP_TOO_MANY_REQUESTS -> LOGIN_TOO_MANY_REQUESTS
    status == Resource.STATUS_NETWORK_ERROR -> NETWORK_ERROR
    status != null && status >= 500 -> SERVER_ERROR
    else -> LOGIN_FAILED
}
