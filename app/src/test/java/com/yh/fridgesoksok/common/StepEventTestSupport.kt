package com.yh.fridgesoksok.common

import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** 식별자 없는 고정 값 */
class FakeStepEventDevice(
    override val firstLaunch: Boolean = true,
    override val fromPlay: Boolean = true,
    override val appVersionCode: Int = 27,
    override val osApi: Int = 34
) : StepEventDevice

/** 보낸 본문을 모아 두는 가짜 전송기 */
class RecordingStepEventSender : StepEventSender {
    val bodies = mutableListOf<String>()

    @Synchronized
    override fun send(json: String) {
        bodies += json
    }

    /** 보낸 이벤트 객체들 (순서대로) */
    @Synchronized
    fun events(): List<JsonObject> = bodies.flatMap { body ->
        JsonParser.parseString(body).asJsonObject.getAsJsonArray("events").map { it.asJsonObject }
    }
}

/** ViewModel 테스트용: 호출을 그대로 기록 */
class FakeStepEventReporter : StepEventReporter {
    val calls = mutableListOf<String>()
    override fun appOpen(hasUser: Boolean) { calls += "app_open:$hasUser" }
    override fun startCheck(result: String, status: Int?) { calls += "start_check:$result:$status" }
    override fun loginShown() { calls += "login_shown" }
    override fun loginTap(channel: Channel) { calls += "login_tap:$channel" }
    override fun loginResult(channel: Channel, outcome: String, step: String, status: Int?) {
        calls += "login_result:$channel:$outcome:$step:$status"
    }
}
