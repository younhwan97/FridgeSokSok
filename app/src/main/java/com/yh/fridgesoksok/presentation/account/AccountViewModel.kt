package com.yh.fridgesoksok.presentation.account

import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.LOGOUT_FAILED
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.WITHDRAW_FAILED
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.usecase.ClearUserUseCase
import com.yh.fridgesoksok.domain.usecase.DeleteUserUseCase
import com.yh.fridgesoksok.domain.usecase.GetUserSettingUseCase
import com.yh.fridgesoksok.domain.usecase.LoadUserUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateAutoDeleteExpiredUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateReceiveNotificationUseCase
import com.yh.fridgesoksok.domain.usecase.UpdateUseAllIngredientsUseCase
import com.yh.fridgesoksok.presentation.model.UserModel
import com.yh.fridgesoksok.presentation.model.UserSettingModel
import com.yh.fridgesoksok.presentation.model.toPresentation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val clearUserUseCase: ClearUserUseCase,
    private val deleteUserUseCase: DeleteUserUseCase,
    private val getUserSettingUseCase: GetUserSettingUseCase,
    private val updateReceiveNotificationUseCase: UpdateReceiveNotificationUseCase,
    private val updateAutoDeleteExpiredUseCase: UpdateAutoDeleteExpiredUseCase,
    private val updateUseAllIngredientsUseCase: UpdateUseAllIngredientsUseCase,
    loadUserUseCase: LoadUserUseCase,
) : ViewModel() {

    // 게스트(임시) 계정이면 로그아웃 전에 냉장고를 다시 볼 수 없다고 알린다
    val isGuest: Boolean = UserModel.fromLocal(loadUserUseCase()).isGuest

    private val _userSetting = MutableStateFlow<UserSettingModel?>(null)
    val userSetting = _userSetting.asStateFlow()

    private val _errorMessage = MutableSharedFlow<Int>() // @StringRes
    val errorMessage = _errorMessage.asSharedFlow()

    private val _successServerRequest = MutableSharedFlow<Unit>()
    val successServerRequest = _successServerRequest.asSharedFlow()

    init {
        // 유저 개인 설정값 추출
        getUserSetting()
    }

    private fun getUserSetting() {
        getUserSettingUseCase().onEach { result ->
            when (result) {
                is Resource.Success -> {
                    val userSetting = result.data?.toPresentation()
                    if (userSetting != null) {
                        _userSetting.value = userSetting
                    }
                }

                is Resource.Error -> _userSetting.value = null
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    fun updateReceiveNotification(enabled: Boolean?) {
        updateUserSettingToggle(
            enabled = enabled,
            useCase = { updateReceiveNotificationUseCase(it) },
            updateState = { data -> _userSetting.value?.copy(receiveNotification = data) }
        )
    }

    fun updateAutoDeleteExpired(enabled: Boolean?) {
        updateUserSettingToggle(
            enabled = enabled,
            useCase = { updateAutoDeleteExpiredUseCase(it) },
            updateState = { data -> _userSetting.value?.copy(autoDeleteExpiredFoods = data) }
        )
    }

    fun updateUseAllIngredients(enabled: Boolean?) {
        updateUserSettingToggle(
            enabled = enabled,
            useCase = { updateUseAllIngredientsUseCase(it) },
            updateState = { data -> _userSetting.value?.copy(useAllIngredients = data) }
        )
    }

    /**
     * 유저 설정 토글을 업데이트하는 공통 헬퍼 함수
     */
    private fun updateUserSettingToggle(
        enabled: Boolean?,
        useCase: (Boolean) -> Flow<Resource<Boolean>>,
        updateState: (Boolean) -> UserSettingModel?
    ) {
        if (enabled == null) return

        useCase(!enabled).onEach { result ->
            when (result) {
                is Resource.Success -> {
                    result.data?.let { data ->
                        _userSetting.value = updateState(data)
                    }
                }
                is Resource.Loading -> Unit
                is Resource.Error -> Unit
            }
        }.launchIn(viewModelScope)
    }

    fun clearUser() {
        clearUserUseCase().onEach { result ->
            when (result) {
                is Resource.Success -> {
                    if (result.data == true) {
                        _successServerRequest.emit(Unit)
                    } else {
                        _errorMessage.emit(LOGOUT_FAILED)
                    }
                }

                is Resource.Error -> _errorMessage.emit(LOGOUT_FAILED)
                is Resource.Loading -> Unit
            }
        }.launchIn(viewModelScope)
    }

    // 회원탈퇴 진행 중 여부 (연타로 탈퇴 요청이 두 번 가는 것 방지, 메인 스레드에서만 접근)
    private var deleteInProgress = false

    fun deleteUser() {
        if (deleteInProgress) return
        deleteInProgress = true
        viewModelScope.launch {
            try {
                runDeleteUser()
            } finally {
                deleteInProgress = false
            }
        }
    }

    private suspend fun runDeleteUser() {
        deleteUserUseCase().collect { result ->
            when (result) {
                is Resource.Success -> {
                    if (result.data == true) {
                        // 회원탈퇴 성공 후 순차적으로 로그아웃 처리
                        clearUserUseCase().collect {
                            // 로그아웃 성공여부와 상관없이, 서버에서 회원탈퇴 처리가 완료됐다면 true 셋팅
                            if (it !is Resource.Loading) {
                                _successServerRequest.emit(Unit)
                            }
                        }
                    } else {
                        _errorMessage.emit(WITHDRAW_FAILED)
                    }
                }

                is Resource.Error -> _errorMessage.emit(WITHDRAW_FAILED)
                is Resource.Loading -> Unit
            }
        }
    }
}