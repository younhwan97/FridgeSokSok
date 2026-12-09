package com.yh.fridgesoksok.data.impl

import com.yh.fridgesoksok.common.Channel
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.common.flowWithResource
import com.yh.fridgesoksok.data.local.LocalFoodCacheDataSource
import com.yh.fridgesoksok.data.local.LocalUserDataSource
import com.yh.fridgesoksok.data.model.toDomain
import com.yh.fridgesoksok.data.model.toEntity
import com.yh.fridgesoksok.data.remote.RemoteUserDataSource
import com.yh.fridgesoksok.domain.model.ApiUsage
import com.yh.fridgesoksok.domain.model.Fridge
import com.yh.fridgesoksok.domain.model.ServerStatus
import com.yh.fridgesoksok.domain.model.Token
import com.yh.fridgesoksok.domain.model.User
import com.yh.fridgesoksok.domain.model.UserSetting
import com.yh.fridgesoksok.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class UserRepositoryImpl @Inject constructor(
    private val localUserDataSource: LocalUserDataSource,
    private val remoteUserDataSource: RemoteUserDataSource,
    private val foodCache: LocalFoodCacheDataSource = LocalFoodCacheDataSource.None
) : UserRepository {

    override fun getServerStatus(): Flow<Resource<ServerStatus>> =
        flowWithResource {
            remoteUserDataSource.getServerStatus().toDomain()
        }

    override fun loadUser() =
        localUserDataSource.loadUser().toDomain()

    override fun saveUser(user: User): Flow<Resource<Boolean>> =
        flowWithResource<Boolean> {
            localUserDataSource.saveUser(user.toEntity())
        }

    override fun updateUser(user: User): Flow<Resource<Boolean>> =
        flowWithResource<Boolean> {
            localUserDataSource.updateUser(user.toEntity())
        }

    override fun clearUser(): Flow<Resource<Boolean>> =
        flowWithResource<Boolean> {
            // 로그아웃·탈퇴 시 오프라인용 식품 목록도 함께 지운다
            foodCache.clear()
            localUserDataSource.clearUser()
        }

    override fun deleteUser(): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteUserDataSource.deleteUser()
        }

    override fun createUserOnChannel(channel: Channel): Flow<Resource<User>> =
        flowWithResource {
            remoteUserDataSource.createUserOnChannel(channel).toDomain()
        }

    override fun createUserOnServer(user: User): Flow<Resource<User>> =
        flowWithResource {
            remoteUserDataSource.createUserOnServer(user = user.toEntity()).toDomain()
        }

    override fun validateUserToken(refreshToken: String): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteUserDataSource.validateUserToken(refreshToken = refreshToken)
        }

    override fun reissueUserToken(refreshToken: String): Flow<Resource<Token>> =
        flowWithResource {
            // 회전된 토큰은 RequestHeaderInterceptor 가 응답 수신 즉시 저장
            remoteUserDataSource.reissueUserToken(refreshToken = refreshToken).toDomain()
        }

    override fun getUserDefaultFridge(accessToken: String): Flow<Resource<Fridge>> =
        flowWithResource {
            remoteUserDataSource.getUserDefaultFridge(accessToken).toDomain()
        }

    override fun updateReceiveNotification(enabled: Boolean): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteUserDataSource.updateReceiveNotification(enabled)
        }

    override fun updateAutoDeleteExpired(enabled: Boolean): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteUserDataSource.updateAutoDeleteExpired(enabled)
        }

    override fun updateUseAllIngredients(enabled: Boolean): Flow<Resource<Boolean>> =
        flowWithResource {
            remoteUserDataSource.updateUseAllIngredients(enabled)
        }

    override fun getUserSetting(): Flow<Resource<UserSetting>> =
        flowWithResource {
            remoteUserDataSource.getUserSettings().toDomain()
        }

    override fun updateUserFcmToken(fcmToken: String): Flow<Resource<String>> =
        flowWithResource {
            remoteUserDataSource.updateUserFcmToken(fcmToken)
        }

    override fun updateLocalUserFcmToken(fcmToken: String): Flow<Resource<Boolean>> =
        flowWithResource<Boolean> {
            localUserDataSource.updateUserFcmToken(fcmToken)
        }

    override fun getLocalUserFcmToken(): String =
        localUserDataSource.getUserFcmToken()

    override fun sendMessage(message: String): Flow<Resource<String>> =
        flowWithResource {
            remoteUserDataSource.sendMessage(message)
        }

    override fun getApiUsage(): Flow<Resource<List<ApiUsage>>> =
        flowWithResource {
            remoteUserDataSource.getApiUsage().map { it.toDomain() }
        }

    override fun getLocalApiUsage(feature: String): ApiUsage =
        localUserDataSource.getApiUsage(feature).toDomain()

    override fun updateApiUsage(apiUsages: List<ApiUsage>): Flow<Resource<Boolean>> =
        flowWithResource {
            localUserDataSource.updateApiUsage(apiUsages.map { it.toEntity() })
        }

    override fun isReceiptNoticeSeen(): Boolean =
        localUserDataSource.isReceiptNoticeSeen()

    override fun markReceiptNoticeSeen(): Flow<Resource<Boolean>> =
        flowWithResource<Boolean> {
            localUserDataSource.setReceiptNoticeSeen()
        }
}
