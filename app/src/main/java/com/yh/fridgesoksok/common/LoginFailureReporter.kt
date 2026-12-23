package com.yh.fridgesoksok.common

/**
 * 로그인 실패를 기록 (실제 구현은 Crashlytics 비치명 오류, 단위 테스트는 [None] 또는 가짜 구현)
 * 단계 이름과 상태 코드만 받는다: 토큰, 사용자 id·이름, 서버 메시지는 넘기지 않는다.
 */
interface LoginFailureReporter {
    /**
     * @param step 실패한 단계 (guest_create, default_fridge, kakao_sdk, naver_sdk, server_login, save_user, api_usage)
     * @param status HTTP 상태 코드 또는 Resource.STATUS_* (알 수 없으면 null)
     */
    fun report(step: String, status: Int?)

    object None : LoginFailureReporter {
        override fun report(step: String, status: Int?) = Unit
    }
}
