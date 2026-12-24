package com.yh.fridgesoksok.data.repository

import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.ApiUsage
import com.yh.fridgesoksok.domain.model.Fridge
import com.yh.fridgesoksok.domain.model.ServerStatus
import com.yh.fridgesoksok.domain.model.Token
import com.yh.fridgesoksok.domain.model.User
import com.yh.fridgesoksok.domain.model.UserSetting
import com.yh.fridgesoksok.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID

class FakeUserRepository : UserRepository {

    private var currentUser: User? = null
    private var userSetting = UserSetting(
        receiveNotification = true,
        useAllIngredients = false,
        autoDeleteExpiredFoods = false
    )
    private var fcmToken: String = ""
    private val apiUsages = mutableListOf(
        ApiUsage(
            feature = "KAKAO",
            max = 100,
            used = 10
        ),
        ApiUsage(
            feature = "NAVER",
            max = 50,
            used = 5
        )
    )
    private val messages = mutableListOf<String>()

    // 테스트용 실패 주입 및 호출 횟수 기록
    var channelLoginError: Resource.Error<User>? = null
    // 기본 냉장고 조회 실패 주입: 앞에서부터 하나씩 꺼내 실패시키고, 비면 성공
    val defaultFridgeErrors = ArrayDeque<Resource.Error<Fridge>>()
    var channelCreateCallCount = 0
        private set
    var reissueError: Resource.Error<Token>? = null
    // 서버 상태 확인 실패 주입
    var serverStatusError: Resource.Error<ServerStatus>? = null
    var validateCallCount = 0
        private set
    var reissueCallCount = 0
        private set
    var defaultFridgeCallCount = 0
        private set
    // createUserOnServer 가 호출된 시점에 로컬에 저장돼 있던 액세스 토큰 (호출 전이면 null)
    var storedAccessTokenAtServerCreate: String? = null
        private set

    override fun getServerStatus(): Flow<Resource<ServerStatus>> {
        serverStatusError?.let { error -> return flow { emit(error) } }
        val status = ServerStatus(
            version = "1.0.0",
            status = "UP",
            time = "2025-01-01T00:00:00",
            startTime = "2025-01-01T00:00:00"
        )
        return flow { emit(Resource.Success(status)) }
    }

    override fun loadUser(): User {
        // If no user is set, return a default test user for OnboardingViewModel
        // If user was explicitly cleared, currentUser will be null and we return empty user
        return currentUser ?: if (wasCleared) {
            User(
                id = "",
                accessToken = "",
                refreshToken = "",
                username = "",
                accountType = "",
                defaultFridgeId = ""
            )
        } else {
            // Default test user for OnboardingViewModel
            User(
                id = "test-user-id",
                accessToken = "test-access-token",
                refreshToken = "test-refresh-token",
                username = "Test User",
                accountType = "GUEST",
                defaultFridgeId = "test-fridge-id"
            )
        }
    }

    private var wasCleared = false

    override fun saveUser(user: User): Flow<Resource<Boolean>> {
        currentUser = user
        wasCleared = false
        return flow { emit(Resource.Success(true)) }
    }

    override fun updateUser(user: User): Flow<Resource<Boolean>> {
        currentUser = user
        wasCleared = false
        return flow { emit(Resource.Success(true)) }
    }

    override fun clearUser(): Flow<Resource<Boolean>> {
        currentUser = null
        wasCleared = true
        return flow { emit(Resource.Success(true)) }
    }

    override fun deleteUser(): Flow<Resource<Boolean>> {
        currentUser = null
        wasCleared = true
        return flow { emit(Resource.Success(true)) }
    }

    override fun createUserOnChannel(channel: Channel): Flow<Resource<User>> {
        channelCreateCallCount++
        channelLoginError?.let { error -> return flow { emit(error) } }
        // 실제 서버처럼 게스트는 accountType "temp", 기본 냉장고 id 없이 내려주고, 어느 채널이든 로컬에는 저장하지 않는다
        val isGuest = channel == Channel.GUEST
        val user = User(
            id = UUID.randomUUID().toString(),
            accessToken = "test-access-token",
            refreshToken = "test-refresh-token",
            username = "Test User",
            accountType = if (isGuest) "temp" else channel.name,
            defaultFridgeId = if (isGuest) "" else UUID.randomUUID().toString()
        )
        return flow { emit(Resource.Success(user)) }
    }

    override fun createUserOnServer(user: User): Flow<Resource<User>> {
        storedAccessTokenAtServerCreate = loadUser().accessToken
        currentUser = user
        return flow { emit(Resource.Success(user)) }
    }

    override fun validateUserToken(refreshToken: String): Flow<Resource<Boolean>> {
        validateCallCount++
        val isValid = refreshToken.isNotEmpty()
        return flow { emit(Resource.Success(isValid)) }
    }

    override fun reissueUserToken(refreshToken: String): Flow<Resource<Token>> {
        reissueCallCount++
        reissueError?.let { error -> return flow { emit(error) } }
        val token = Token(
            accessToken = "new-access-token",
            refreshToken = "new-refresh-token"
        )
        return flow { emit(Resource.Success(token)) }
    }

    override fun getUserDefaultFridge(accessToken: String): Flow<Resource<Fridge>> {
        defaultFridgeCallCount++
        defaultFridgeErrors.removeFirstOrNull()?.let { error -> return flow { emit(error) } }
        val fridge = Fridge(
            id = "fridge-1",
            fridgeName = "My Fridge",
            createdAt = "2025-01-01",
            foodProducts = emptyList()
        )
        return flow { emit(Resource.Success(fridge)) }
    }

    override fun getUserSetting(): Flow<Resource<UserSetting>> {
        return flow { emit(Resource.Success(userSetting)) }
    }

    override fun updateReceiveNotification(enabled: Boolean): Flow<Resource<Boolean>> {
        userSetting = userSetting.copy(receiveNotification = enabled)
        return flow { emit(Resource.Success(true)) }
    }

    override fun updateAutoDeleteExpired(enabled: Boolean): Flow<Resource<Boolean>> {
        userSetting = userSetting.copy(autoDeleteExpiredFoods = enabled)
        return flow { emit(Resource.Success(true)) }
    }

    override fun updateUseAllIngredients(enabled: Boolean): Flow<Resource<Boolean>> {
        userSetting = userSetting.copy(useAllIngredients = enabled)
        return flow { emit(Resource.Success(true)) }
    }

    override fun updateUserFcmToken(fcmToken: String): Flow<Resource<String>> {
        this.fcmToken = fcmToken
        return flow { emit(Resource.Success(fcmToken)) }
    }

    override fun updateLocalUserFcmToken(fcmToken: String): Flow<Resource<Boolean>> {
        this.fcmToken = fcmToken
        return flow { emit(Resource.Success(true)) }
    }

    override fun getLocalUserFcmToken(): String {
        return fcmToken
    }

    override fun sendMessage(message: String): Flow<Resource<String>> {
        messages.add(message)
        return flow { emit(Resource.Success("Message sent: $message")) }
    }

    override fun getApiUsage(): Flow<Resource<List<ApiUsage>>> {
        return flow { emit(Resource.Success(apiUsages.toList())) }
    }

    override fun getLocalApiUsage(feature: String): ApiUsage {
        return apiUsages.find { it.feature == feature } ?: ApiUsage(
            feature = feature,
            max = 100,
            used = 0
        )
    }

    override fun updateApiUsage(apiUsages: List<ApiUsage>): Flow<Resource<Boolean>> {
        this.apiUsages.clear()
        this.apiUsages.addAll(apiUsages)
        return flow { emit(Resource.Success(true)) }
    }

    private var receiptNoticeSeen = false

    override fun isReceiptNoticeSeen(): Boolean = receiptNoticeSeen

    override fun markReceiptNoticeSeen(): Flow<Resource<Boolean>> = flow {
        receiptNoticeSeen = true
        emit(Resource.Success(true))
    }
}
