package com.yh.fridgesoksok.common

/**
 * 가입 전 단계 이벤트 기록 (법무 2026-12-23 결정: 고정된 이벤트 5개, 고정된 값만. 서버 POST /api/events)
 * 계정 id, 토큰, 기기·설치 식별자, 입력한 내용은 받지 않는다. 이벤트나 필드를 더하려면 법무 확인과 /privacy 개정이 먼저다.
 * 실제 구현은 [DefaultStepEventReporter], 단위 테스트는 [None] 또는 가짜 구현.
 * 모든 호출은 즉시 돌아오고, 전송 실패는 앱 흐름에 영향을 주지 않는다.
 */
interface StepEventReporter {
    /** 앱의 첫 화면이 시작될 때 (서버 상태 확인을 호출하는 시점) */
    fun appOpen(hasUser: Boolean)

    /** 시작 확인(서버 상태 확인)이 끝났을 때. [result] 는 RESULT_*, [status] 는 HTTP 코드 또는 Resource.STATUS_* (없으면 null) */
    fun startCheck(result: String, status: Int?)

    /** 로그인 화면이 보일 때 */
    fun loginShown()

    /** 로그인 버튼을 눌렀을 때 */
    fun loginTap(channel: Channel)

    /** 그 로그인 시도가 끝났을 때. [outcome] 은 OUTCOME_*, [step] 은 실패한 단계(성공이면 빈 문자열), [status] 는 없으면 null */
    fun loginResult(channel: Channel, outcome: String, step: String, status: Int?)

    object None : StepEventReporter {
        override fun appOpen(hasUser: Boolean) = Unit
        override fun startCheck(result: String, status: Int?) = Unit
        override fun loginShown() = Unit
        override fun loginTap(channel: Channel) = Unit
        override fun loginResult(channel: Channel, outcome: String, step: String, status: Int?) = Unit
    }

    companion object {
        const val RESULT_OK = "ok"
        const val RESULT_FAIL = "fail"
        const val RESULT_OFFLINE = "offline"

        const val OUTCOME_OK = "ok"
        const val OUTCOME_FAIL = "fail"
        const val OUTCOME_CANCEL = "cancel"
        const val OUTCOME_LIMIT = "limit"
    }
}
