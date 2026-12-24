package com.yh.fridgesoksok.common

import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

/**
 * 가입 전 단계 이벤트 (법무 2026-12-23, 3절·7절): 정해진 키만 전송, 세션 값은 메모리에만, 디버그 빌드는 전송 없음
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StepEventTest {

    private val sender = RecordingStepEventSender()

    private fun reporter(
        enabled: Boolean = true,
        device: StepEventDevice = FakeStepEventDevice(),
        sender: StepEventSender = this.sender,
        scope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
        elapsedMs: () -> Long = { 1234L }
    ) = DefaultStepEventReporter(enabled, StepEventSession(), device, sender, scope, elapsedMs)

    private fun single(): JsonObject = sender.events().single()

    // --- 7절 1: 이벤트마다 정해진 키만 ---

    @Test
    fun `app_open 은 공통 키와 has_user 만 보낸다`() {
        reporter().appOpen(hasUser = true)

        assertEquals(COMMON + "has_user", single().keySet())
        assertEquals("app_open", single()["event"].asString)
        assertTrue(single()["has_user"].asBoolean)
    }

    @Test
    fun `start_check 는 공통 키와 result, status 만 보낸다`() {
        reporter().startCheck(StepEventReporter.RESULT_OFFLINE, Resource.STATUS_NETWORK_ERROR)

        assertEquals(COMMON + setOf("result", "status"), single().keySet())
        assertEquals("start_check", single()["event"].asString)
        assertEquals("offline", single()["result"].asString)
        assertEquals(-2, single()["status"].asInt)
    }

    @Test
    fun `login_shown 은 공통 키만 보낸다`() {
        reporter().loginShown()

        assertEquals(COMMON, single().keySet())
        assertEquals("login_shown", single()["event"].asString)
    }

    @Test
    fun `login_tap 은 공통 키와 channel 만 보낸다`() {
        val reporter = reporter()
        Channel.entries.forEach(reporter::loginTap)

        sender.events().forEach { assertEquals(COMMON + "channel", it.keySet()) }
        assertEquals(listOf("kakao", "naver", "guest"), sender.events().map { it["channel"].asString })
    }

    @Test
    fun `login_result 는 공통 키와 channel, outcome, step, status 만 보낸다`() {
        reporter().loginResult(Channel.KAKAO, StepEventReporter.OUTCOME_FAIL, "server_login", 503)

        assertEquals(COMMON + setOf("channel", "outcome", "step", "status"), single().keySet())
        assertEquals("login_result", single()["event"].asString)
        assertEquals("kakao", single()["channel"].asString)
        assertEquals("fail", single()["outcome"].asString)
        assertEquals("server_login", single()["step"].asString)
        assertEquals(503, single()["status"].asInt)
    }

    @Test
    fun `상태 코드가 없으면 0 을, 성공이면 빈 단계를 보낸다 (빠지는 키 없음)`() {
        val reporter = reporter()
        reporter.startCheck(StepEventReporter.RESULT_OK, null)
        // 성공인데 단계가 넘어와도 빈 문자열
        reporter.loginResult(Channel.GUEST, StepEventReporter.OUTCOME_OK, "api_usage", null)

        val (check, result) = sender.events()
        assertEquals(0, check["status"].asInt)
        assertEquals(COMMON + setOf("channel", "outcome", "step", "status"), result.keySet())
        assertEquals("", result["step"].asString)
        assertEquals(0, result["status"].asInt)
    }

    @Test
    fun `상태 코드는 서버가 받는 범위로 제한한다`() {
        val reporter = reporter()
        reporter.startCheck(StepEventReporter.RESULT_FAIL, 100_000)
        reporter.startCheck(StepEventReporter.RESULT_FAIL, -100_000)

        assertEquals(listOf(999, -9999), sender.events().map { it["status"].asInt })
    }

    @Test
    fun `공통 값은 정해진 형식으로, 본문은 events 배열 하나로 보낸다`() {
        reporter(device = FakeStepEventDevice(firstLaunch = true, fromPlay = false, appVersionCode = 27, osApi = 34))
            .loginShown()

        assertEquals(1, sender.bodies.size)
        val body = com.google.gson.JsonParser.parseString(sender.bodies.single()).asJsonObject
        assertEquals(setOf("events"), body.keySet())
        val event = single()
        assertTrue(event["session"].asString.matches(Regex("[0-9a-f]{32}")))
        assertTrue(event["first_launch"].asBoolean)
        assertFalse(event["from_play"].asBoolean)
        assertEquals(27, event["app_version_code"].asInt)
        assertEquals(34, event["os_api"].asInt)
        // 정수로 직렬화 (1234.0 이 아님)
        assertEquals("1234", event["elapsed_ms"].toString())
    }

    @Test
    fun `elapsed_ms 는 0 이상 600000 이하다`() {
        reporter(elapsedMs = { 3_600_000L }).loginShown()
        reporter(elapsedMs = { -5L }).loginShown()

        assertEquals(listOf(600_000, 0), sender.events().map { it["elapsed_ms"].asInt })
    }

    // --- 7절 3: 세션 값 ---

    @Test
    fun `세션 값은 실행마다 다르고 한 실행 안에서는 같다`() {
        val first = StepEventSession()
        val second = StepEventSession()

        assertNotEquals(first.id, second.id)
        assertEquals(first.id, first.id)
        assertTrue(first.id.matches(Regex("[0-9a-f]{32}")))

        val reporter = reporter()
        reporter.loginShown()
        reporter.loginTap(Channel.GUEST)
        assertEquals(1, sender.events().map { it["session"].asString }.toSet().size)
    }

    @Test
    fun `세션 값은 저장소에 쓸 방법이 없다 (생성자 인자 없음, 소스에 저장소 참조 없음)`() {
        val constructors = StepEventSession::class.java.declaredConstructors
        assertEquals(1, constructors.size)
        assertEquals(0, constructors.single().parameterCount)
        // 값 하나만 가진다
        // (Compose 컴파일러가 붙이는 static 필드는 제외)
        assertEquals(
            listOf("id"),
            StepEventSession::class.java.declaredFields
                .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }.map { it.name }
        )

        // Gradle 은 단위 테스트를 app 모듈 디렉터리에서 실행한다
        val main = File("src/main/java/com/yh/fridgesoksok")
        // 세션을 다루는 소스 (모델, 전송) 에는 저장소 API 가 없다
        listOf("common/StepEvent.kt", "common/DefaultStepEventReporter.kt", "remote/events/StepEventHttp.kt").forEach {
            // 주석은 빼고 코드만 본다
            val source = File(main, it).readText()
                .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
                .replace(Regex("//[^\n]*"), "")
            STORAGE_APIS.forEach { api -> assertFalse("$it: $api", source.contains(api)) }
        }
        // 세션을 만드는 곳은 DI 모듈 한 곳뿐이고, 기기에 저장하는 쪽은 세션을 모른다
        val users = main.walkTopDown().filter { it.isFile && it.readText().contains("StepEventSession") }
            .map { it.name }.toSet()
        assertEquals(setOf("StepEvent.kt", "DefaultStepEventReporter.kt", "StepEventModule.kt"), users)
        assertFalse(File(main, "local/impl/AndroidStepEventDevice.kt").readText().contains("session", ignoreCase = true))
    }

    // --- first_launch ---

    @Test
    fun `표시가 없으면 첫 실행이고 표시를 저장하며, 그 프로세스 내내 true 다`() {
        val store = FakeLaunchedFlagStore()
        val firstProcess = FirstLaunch(store) { true }

        assertTrue(firstProcess.value)
        assertTrue(store.launched)
        assertTrue(firstProcess.value)
        assertEquals(1, store.reads)

        // 다음 프로세스
        assertFalse(FirstLaunch(store) { true }.value)
    }

    // --- 7절 6: 디버그 빌드 ---

    @Test
    fun `디버그 빌드는 아무것도 보내지 않는다`() {
        val store = FakeLaunchedFlagStore()
        val device = object : StepEventDevice by FakeStepEventDevice() {
            override val firstLaunch: Boolean get() = FirstLaunch(store) { true }.value
        }
        val reporter = reporter(enabled = false, device = device)

        reporter.appOpen(hasUser = false)
        reporter.startCheck(StepEventReporter.RESULT_OK, null)
        reporter.loginShown()
        reporter.loginTap(Channel.KAKAO)
        reporter.loginResult(Channel.KAKAO, StepEventReporter.OUTCOME_OK, "", null)

        assertTrue(sender.bodies.isEmpty())
        assertEquals(0, store.reads)
    }

    @Test
    fun `전송 여부는 BuildConfig DEBUG 로 정한다`() {
        val module = File("src/main/java/com/yh/fridgesoksok/di/StepEventModule.kt").readText()

        assertTrue(module.contains("enabled = !BuildConfig.DEBUG"))
    }

    // --- 7절 4: 실패해도 호출한 쪽은 모른다 ---

    @Test
    fun `전송기나 값 읽기가 예외를 던져도 호출은 예외 없이 끝난다`() {
        val throwingSender = StepEventSender { throw IOException("no network") }
        val throwingDevice = object : StepEventDevice by FakeStepEventDevice() {
            override val firstLaunch: Boolean get() = throw IllegalStateException("prefs")
        }

        reporter(sender = throwingSender).appOpen(hasUser = false)
        reporter(device = throwingDevice).loginShown()
        reporter(elapsedMs = { throw IllegalStateException("clock") }).loginShown()
        // Dispatchers.IO 의 실제 스레드에서도 잡히지 않은 예외가 없어야 한다
        reporter(sender = throwingSender, scope = CoroutineScope(Dispatchers.IO)).loginShown()

        assertTrue(sender.bodies.isEmpty())
    }

    private class FakeLaunchedFlagStore : LaunchedFlagStore {
        var launched = false
        var reads = 0
        override fun wasLaunched(): Boolean {
            reads++
            return launched
        }

        override fun markLaunched() {
            launched = true
        }
    }

    companion object {
        val COMMON = setOf(
            "event", "session", "first_launch", "from_play", "app_version_code", "os_api", "elapsed_ms"
        )
        private val STORAGE_APIS = listOf(
            "SharedPreferences", "DataStore", "androidx.room", "java.io.File", "FileOutputStream", "Context"
        )
    }
}
