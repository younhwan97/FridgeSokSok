package com.yh.fridgesoksok.common

import java.security.SecureRandom

/** elapsed_ms 상한 (10분) */
const val STEP_EVENT_MAX_ELAPSED_MS = 600_000L

private const val STATUS_MIN = -9999
private const val STATUS_MAX = 999

/**
 * 이 프로세스의 단계 이벤트를 하나로 묶는 임의의 128비트 값 (소문자 16진수 32자)
 * 프로세스가 시작될 때 한 번 만들고 메모리에만 둔다. 저장소(DataStore, Room, SharedPreferences, 파일)에 절대 쓰지 않는다:
 * 그래서 생성자 인자가 없고, 다음 실행에서는 다른 값이 된다 (기기를 실행 간에 따라갈 수 없음).
 */
class StepEventSession {
    val id: String = ByteArray(16).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }
}

/** 모든 이벤트에 붙는 기기 쪽 값 (식별자 없음) */
interface StepEventDevice {
    /** 설치 후 첫 프로세스 실행이면 true (그 프로세스 내내 true) */
    val firstLaunch: Boolean

    /** 설치한 곳이 Play 스토어(com.android.vending)이면 true */
    val fromPlay: Boolean
    val appVersionCode: Int
    val osApi: Int
}

/** '실행한 적 있음' 표시 하나를 기기에 저장 (SharedPreferences) */
interface LaunchedFlagStore {
    fun wasLaunched(): Boolean
    fun markLaunched()
}

/**
 * Whether this process is the install's first launch: the flag is absent and the app was never updated.
 * The flag is new in 1.13, so an app updated from an older version has none although it was opened before;
 * [neverUpdated] tells the two apart. The flag is set either way.
 * If [neverUpdated] throws, the answer is false: a missed first launch is better than one counted wrongly.
 * Read once per process, so it stays true throughout the first process.
 */
class FirstLaunch(private val store: LaunchedFlagStore, private val neverUpdated: () -> Boolean) {
    val value: Boolean by lazy {
        if (store.wasLaunched()) return@lazy false
        store.markLaunched()
        runCatching(neverUpdated).getOrDefault(false)
    }
}

/**
 * 단계 이벤트 하나. [own] 은 그 이벤트만의 키이며, 여기 적힌 키 외에는 어떤 것도 전송되지 않는다.
 * 서버는 모르는 키·값이 있으면 요청 전체를 400 으로 거부한다. null 인 값은 없다 (Gson 은 null 을 빼 버림).
 */
sealed class StepEvent(val name: String, val own: Map<String, Any>) {
    class AppOpen(hasUser: Boolean) : StepEvent("app_open", mapOf("has_user" to hasUser))

    class StartCheck(result: String, status: Int?) :
        StepEvent("start_check", mapOf("result" to result, "status" to wireStatus(status)))

    class LoginShown : StepEvent("login_shown", emptyMap())

    class LoginTap(channel: Channel) : StepEvent("login_tap", mapOf("channel" to channel.wireName()))

    class LoginResult(channel: Channel, outcome: String, step: String, status: Int?) : StepEvent(
        "login_result",
        mapOf(
            "channel" to channel.wireName(),
            "outcome" to outcome,
            // 성공이면 단계는 반드시 빈 문자열
            "step" to if (outcome == StepEventReporter.OUTCOME_OK) "" else step,
            "status" to wireStatus(status)
        )
    )

    /** 전송할 JSON 객체의 내용: 공통 키 7개 + 이벤트만의 키 */
    fun toWire(session: String, device: StepEventDevice, elapsedMs: Long): Map<String, Any> =
        linkedMapOf<String, Any>(
            "event" to name,
            "session" to session,
            "first_launch" to device.firstLaunch,
            "from_play" to device.fromPlay,
            "app_version_code" to device.appVersionCode,
            "os_api" to device.osApi,
            "elapsed_ms" to elapsedMs.coerceIn(0L, STEP_EVENT_MAX_ELAPSED_MS).toInt()
        ).apply { putAll(own) }
}

private fun Channel.wireName(): String = when (this) {
    Channel.KAKAO -> "kakao"
    Channel.NAVER -> "naver"
    Channel.GUEST -> "guest"
}

// 상태 코드가 없으면 0, 서버가 받는 범위(-9999..999)로 제한
private fun wireStatus(status: Int?): Int = (status ?: 0).coerceIn(STATUS_MIN, STATUS_MAX)
