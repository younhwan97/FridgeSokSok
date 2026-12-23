package com.yh.fridgesoksok.service

import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.yh.fridgesoksok.common.LoginFailureReporter
import javax.inject.Inject

private const val KEY_LOGIN_STEP = "login_step"
private const val KEY_LOGIN_STATUS = "login_status"

/**
 * 로그인 실패를 Crashlytics 비치명 오류로 기록 (단계와 상태 코드만, 개인정보·토큰·서버 메시지 없음)
 */
class CrashlyticsLoginFailureReporter @Inject constructor() : LoginFailureReporter {

    override fun report(step: String, status: Int?) {
        // 기록 실패가 로그인 흐름에 영향을 주지 않도록 함
        runCatching {
            // 키를 이 기록에만 붙임 (setCustomKey 는 세션 전체에 남아 이후의 다른 오류 기록에도 붙음)
            val keys = CustomKeysAndValues.Builder()
                .putString(KEY_LOGIN_STEP, step)
                .putInt(KEY_LOGIN_STATUS, status ?: -1)
                .build()
            FirebaseCrashlytics.getInstance().recordException(LoginFailureException(step, status), keys)
        }
    }
}

private class LoginFailureException(step: String, status: Int?) :
    RuntimeException("Login failed at $step (status=${status ?: -1})")
