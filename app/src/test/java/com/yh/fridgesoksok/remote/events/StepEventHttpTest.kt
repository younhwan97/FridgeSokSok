package com.yh.fridgesoksok.remote.events

import com.yh.fridgesoksok.data.model.UserEntity
import com.yh.fridgesoksok.remote.api.FakeLocalUserDataSource
import com.yh.fridgesoksok.remote.api.RequestHeaderInterceptor
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 단계 이벤트 호출에는 Authorization 헤더가 없다, 로그인한 사용자가 저장되어 있어도 (법무 7절 2)
 */
class StepEventHttpTest {

    // 네트워크로 나가기 직전의 요청을 잡고 204 로 답하는 인터셉터 (맨 뒤에 붙임)
    private class Capture : Interceptor {
        var request: Request? = null
        override fun intercept(chain: Interceptor.Chain): Response {
            request = chain.request()
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(204)
                .message("No Content")
                .body("".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private val signedIn = FakeLocalUserDataSource().apply {
        user = UserEntity("user-1", "access", "refresh", "tester", "KAKAO", "fridge-1")
    }

    @Test
    fun `전용 클라이언트에는 인터셉터도 Authenticator 도 없고, 재시도하지 않으며 5초 안에 끝낸다`() {
        val client = newStepEventClient()

        assertTrue(client.interceptors.isEmpty())
        assertTrue(client.networkInterceptors.isEmpty())
        assertEquals(Authenticator.NONE, client.authenticator)
        assertFalse(client.retryOnConnectionFailure)
        assertEquals(5_000, client.connectTimeoutMillis)
        assertEquals(5_000, client.readTimeoutMillis)
        assertEquals(5_000, client.callTimeoutMillis)
    }

    @Test
    fun `이벤트 호출은 로그인한 사용자가 있어도 Authorization 없이 POST events 로 나간다`() {
        val capture = Capture()
        val client = newStepEventClient().newBuilder().addInterceptor(capture).build()

        OkHttpStepEventSender(client, "https://soksok.io/api/").send("""{"events":[]}""")

        val request = capture.request!!
        assertEquals("POST", request.method)
        assertEquals("https://soksok.io/api/events", request.url.toString())
        assertNull(request.header("Authorization"))
        assertEquals(emptySet<String>(), request.headers.names())
        assertEquals("application", request.body!!.contentType()!!.type)
        assertEquals("json", request.body!!.contentType()!!.subtype)
        assertEquals("""{"events":[]}""", Buffer().also { request.body!!.writeTo(it) }.readUtf8())
    }

    @Test
    fun `토큰을 붙이는 클라이언트로 보내더라도 events 경로에는 Authorization 이 붙지 않는다`() {
        val capture = Capture()
        // 일반 API 용 클라이언트와 같은 구성: 토큰 주입 인터셉터가 앞에 있음
        val client = OkHttpClient.Builder()
            .addInterceptor(RequestHeaderInterceptor(signedIn))
            .addInterceptor(capture)
            .build()

        OkHttpStepEventSender(client, "https://soksok.io/api/").send("""{"events":[]}""")

        assertNull(capture.request!!.header("Authorization"))
    }

    @Test
    fun `전송기는 DI 에서 전용 클라이언트로만 만든다`() {
        // Gradle 은 단위 테스트를 app 모듈 디렉터리에서 실행한다
        val module = File("src/main/java/com/yh/fridgesoksok/di/StepEventModule.kt").readText()

        assertTrue(module.contains("OkHttpStepEventSender(newStepEventClient(), BuildConfig.BASE_URL)"))
    }
}
