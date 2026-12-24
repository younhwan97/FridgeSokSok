package com.yh.fridgesoksok.remote.events

import com.yh.fridgesoksok.common.StepEventSender
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private const val TIME_OUT_SECONDS = 5L
private val JSON = "application/json".toMediaType()

/**
 * 단계 이벤트 전용 클라이언트: 인터셉터도 Authenticator 도 없다.
 * 저장된 토큰을 붙이는 RequestHeaderInterceptor 와 TokenAuthenticator 를 거치지 않으므로
 * 로그인한 사용자가 있어도 Authorization 헤더가 붙지 않는다. 짧은 타임아웃, 재시도 없음.
 */
fun newStepEventClient(): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(TIME_OUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIME_OUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIME_OUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(TIME_OUT_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

/** POST {baseUrl}events. 응답(204, 400, 413, 429)은 읽지 않고 닫는다. */
class OkHttpStepEventSender(
    private val client: OkHttpClient,
    baseUrl: String
) : StepEventSender {

    private val url = baseUrl.trimEnd('/') + "/events"

    override fun send(json: String) {
        val request = Request.Builder().url(url).post(json.toRequestBody(JSON)).build()
        client.newCall(request).execute().close()
    }
}
