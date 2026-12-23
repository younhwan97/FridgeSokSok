package com.yh.fridgesoksok.remote.api

import android.content.Context
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.yh.fridgesoksok.common.UserCancelledException
import com.kakao.sdk.user.UserApiClient
import com.yh.fridgesoksok.remote.model.UserResponse
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class KakaoApiService(
    private val appContext: Context,
    // 현재 화면의 Activity (없으면 null). 카카오톡 앱 로그인은 Activity context 에서만 시작된다:
    // Application context 로는 카카오톡 인텐트가 실패해 항상 카카오계정(웹) 로그인으로 넘어간다.
    private val currentActivity: () -> Context? = { null }
) {
    suspend fun createUserOnKakao(): UserResponse = suspendCancellableCoroutine { continuation ->
        val context = currentActivity() ?: appContext

        val callback: (OAuthToken?, Throwable?) -> Unit = { token, error ->
            if (error != null) {
                // 로그인 실패 (사용자 취소는 별도 예외로 구분)
                val cause = if (error is ClientError && error.reason == ClientErrorCause.Cancelled) UserCancelledException() else error
                continuation.resumeWithException(cause)
            } else if (token != null) {
                // 로그인 성공
                UserApiClient.instance.me { user, error2 ->
                    if (error2 != null) {
                        // 사용자 정보 요청 실패
                        continuation.resumeWithException(error2)
                    } else if (user != null) {
                        // 사용자 정보 요청 성공
                        continuation.resume(
                            UserResponse(
                                id = user.id.toString(),
                                accessToken = token.accessToken,
                                refreshToken = token.refreshToken,
                                username = user.kakaoAccount?.name ?: "",
                                accountType = "KAKAO",
                                defaultFridgeId = null
                            )
                        )
                    }
                }
            }
        }

        // 카카오톡이 설치되어 있을 때
        if (UserApiClient.instance.isKakaoTalkLoginAvailable(context)) {
            // 카카오톡 로그인
            UserApiClient.instance.loginWithKakaoTalk(context) { token, error ->
                if (error != null) {
                    // 로그인 실패

                    // 사용자가 카카오톡 설치 후 디바이스 권한 요청 화면에서 로그인을 취소한 경우,
                    // 의도적인 로그인 취소로 보고 카카오계정으로 로그인 시도 없이 로그인 취소로 처리 (예: 뒤로 가기)
                    if (error is ClientError && error.reason == ClientErrorCause.Cancelled) {
                        continuation.resumeWithException(UserCancelledException())
                        return@loginWithKakaoTalk
                    }

                    // 카카오톡에 연결된 카카오계정이 없는 경우, 카카오계정으로 로그인 시도
                    UserApiClient.instance.loginWithKakaoAccount(context, callback = callback)
                } else if (token != null) {
                    // 로그인 성공
                    UserApiClient.instance.me { user, error2 ->
                        if (error2 != null) {
                            // 사용자 정보 요청 실패
                            continuation.resumeWithException(error2)
                        } else if (user != null) {
                            // 사용자 정보 요청 성공
                            continuation.resume(
                                UserResponse(
                                    id = user.id.toString(),
                                    accessToken = token.accessToken,
                                    refreshToken = token.refreshToken,
                                    username = user.kakaoAccount?.name ?: "",
                                    accountType = "KAKAO",
                                    defaultFridgeId = null
                                )
                            )
                        }
                    }
                }
            }
        } else {
            // 카카오계정 로그인
            UserApiClient.instance.loginWithKakaoAccount(context, callback = callback)
        }
    }
}