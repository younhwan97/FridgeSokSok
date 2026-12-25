package com.yh.fridgesoksok.local.impl

import android.content.Context
import android.content.SharedPreferences
import com.yh.fridgesoksok.data.local.LocalUserDataSource
import com.yh.fridgesoksok.data.model.ApiUsageEntity
import com.yh.fridgesoksok.data.model.UserEntity
import com.yh.fridgesoksok.local.security.TokenCipher
import javax.inject.Inject

class LocalUserDataSourceImpl @Inject constructor(
    private val context: Context,
    private val tokenCipher: TokenCipher
) : LocalUserDataSource {

    companion object {
        private const val PREF_NAME = "user_info"

        private const val KEY_ID = "id"
        private const val KEY_ACCESS_TOKEN = "accessToken"
        private const val KEY_REFRESH_TOKEN = "refreshToken"
        private const val KEY_USERNAME = "username"
        private const val KEY_ACCOUNT_TYPE = "accountType"
        private const val KEY_DEFAULT_FRIDGE_ID = "defaultFridgeId"

        private const val KEY_FCM_TOKEN = "fcmToken"

        // Not removed by clearUser(): each text of the scan notice is shown once per install.
        // A changed text gets a new key, so people who confirmed the old one see it once more
        // ("receiptNoticeSeen" was the first text, about paper receipts only).
        private const val KEY_RECEIPT_NOTICE_SEEN = "receiptOrOrderNoticeSeen"
    }

    private fun getPreferences(): SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // 저장 성공 여부가 필요해 commit 결과를 돌려준다 (KTX edit(commit = true) 는 결과를 돌려주지 않음)
    @Suppress("UseKtx")
    private inline fun editAndCommit(block: SharedPreferences.Editor.() -> Unit): Boolean {
        return getPreferences().edit().apply {
            block()
        }.commit()
    }

    override fun loadUser(): UserEntity {
        val prefs = getPreferences()
        val storedAccess = prefs.getString(KEY_ACCESS_TOKEN, null).orEmpty()
        val storedRefresh = prefs.getString(KEY_REFRESH_TOKEN, null).orEmpty()
        // 복호화 실패(키 분실 등)는 빈 토큰 → 온보딩에서 재로그인으로 이어진다
        val accessToken = tokenCipher.decrypt(storedAccess).orEmpty()
        val refreshToken = tokenCipher.decrypt(storedRefresh).orEmpty()

        // 암호화 이전 버전이 평문으로 저장한 토큰은 읽은 김에 암호화해 다시 저장 (로그인 유지)
        if (tokenCipher.isLegacyPlain(storedAccess) || tokenCipher.isLegacyPlain(storedRefresh)) {
            updateTokens(accessToken, refreshToken)
        }

        return UserEntity(
            id = prefs.getString(KEY_ID, null).orEmpty(),
            accessToken = accessToken,
            refreshToken = refreshToken,
            username = prefs.getString(KEY_USERNAME, null).orEmpty(),
            accountType = prefs.getString(KEY_ACCOUNT_TYPE, null).orEmpty(),
            defaultFridgeId = prefs.getString(KEY_DEFAULT_FRIDGE_ID, null).orEmpty()
        )
    }

    override suspend fun saveUser(userEntity: UserEntity): Boolean =
        putUser(userEntity)

    override suspend fun updateUser(userEntity: UserEntity): Boolean =
        putUser(userEntity)

    private fun putUser(userEntity: UserEntity): Boolean =
        editAndCommit {
            putString(KEY_ID, userEntity.id)
            putString(KEY_ACCESS_TOKEN, tokenCipher.encrypt(userEntity.accessToken))
            putString(KEY_REFRESH_TOKEN, tokenCipher.encrypt(userEntity.refreshToken))
            putString(KEY_USERNAME, userEntity.username)
            putString(KEY_ACCOUNT_TYPE, userEntity.accountType)
            putString(KEY_DEFAULT_FRIDGE_ID, userEntity.defaultFridgeId)
        }

    override suspend fun clearUser(): Boolean =
        editAndCommit {
            remove(KEY_ID)
            remove(KEY_ACCESS_TOKEN)
            remove(KEY_REFRESH_TOKEN)
            remove(KEY_USERNAME)
            remove(KEY_ACCOUNT_TYPE)
            remove(KEY_DEFAULT_FRIDGE_ID)
        }

    override fun updateTokens(accessToken: String, refreshToken: String): Boolean =
        editAndCommit {
            putString(KEY_ACCESS_TOKEN, tokenCipher.encrypt(accessToken))
            putString(KEY_REFRESH_TOKEN, tokenCipher.encrypt(refreshToken))
        }

    override suspend fun updateUserFcmToken(fcmToken: String): Boolean =
        editAndCommit {
            putString(KEY_FCM_TOKEN, fcmToken)
        }

    override fun getUserFcmToken(): String {
        val prefs = getPreferences()
        return prefs.getString(KEY_FCM_TOKEN, null).orEmpty()
    }

    override suspend fun updateApiUsage(apiUsages: List<ApiUsageEntity>): Boolean {
        return editAndCommit {
            apiUsages.forEach { usage ->
                putInt("${usage.feature}_MAX", usage.max)
                putInt("${usage.feature}_USED", usage.used)
            }
        }
    }

    override fun getApiUsage(feature: String): ApiUsageEntity {
        val prefs = getPreferences()
        return ApiUsageEntity(
            feature = feature,
            max = prefs.getInt("${feature}_MAX", 0),
            used = prefs.getInt("${feature}_USED", 0),
        )
    }

    override fun isReceiptNoticeSeen(): Boolean =
        getPreferences().getBoolean(KEY_RECEIPT_NOTICE_SEEN, false)

    override suspend fun setReceiptNoticeSeen(): Boolean =
        editAndCommit {
            putBoolean(KEY_RECEIPT_NOTICE_SEEN, true)
        }
}
