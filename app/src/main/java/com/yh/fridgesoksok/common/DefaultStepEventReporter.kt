package com.yh.fridgesoksok.common

import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 이벤트 JSON 본문을 서버로 보냄 (토큰 없이). 실패하면 예외를 던져도 된다: 호출한 쪽이 무시한다. */
fun interface StepEventSender {
    fun send(json: String)
}

/**
 * 단계 이벤트를 앱 수준 백그라운드 스코프에서 보내고 결과는 버린다 (재시도 없음).
 * 호출은 즉시 돌아오며, 전송이 느리거나 실패해도 시작·로그인 흐름은 달라지지 않는다.
 * @param enabled false 면 아무것도 하지 않는다 (디버그 빌드: 실서버에 연결되므로 아무것도 보내지 않음)
 * @param elapsedMs 프로세스가 시작된 뒤 지난 시간(ms)
 */
class DefaultStepEventReporter(
    private val enabled: Boolean,
    private val session: StepEventSession,
    private val device: StepEventDevice,
    private val sender: StepEventSender,
    private val scope: CoroutineScope,
    private val elapsedMs: () -> Long
) : StepEventReporter {

    private val gson = Gson()

    override fun appOpen(hasUser: Boolean) = report { StepEvent.AppOpen(hasUser) }

    override fun startCheck(result: String, status: Int?) = report { StepEvent.StartCheck(result, status) }

    override fun loginShown() = report { StepEvent.LoginShown() }

    override fun loginTap(channel: Channel) = report { StepEvent.LoginTap(channel) }

    override fun loginResult(channel: Channel, outcome: String, step: String, status: Int?) =
        report { StepEvent.LoginResult(channel, outcome, step, status) }

    private fun report(event: () -> StepEvent) {
        if (!enabled) return
        // 어떤 예외도 호출한 화면으로 나가지 않도록 함
        runCatching {
            // 시간은 호출 시점에 재고, 저장소를 읽는 값(first_launch 등)과 전송은 백그라운드에서 처리
            val elapsed = elapsedMs()
            scope.launch {
                runCatching {
                    val wire = event().toWire(session.id, device, elapsed)
                    sender.send(gson.toJson(mapOf("events" to listOf(wire))))
                }
            }
        }
    }
}
