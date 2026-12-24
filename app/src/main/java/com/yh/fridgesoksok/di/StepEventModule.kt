package com.yh.fridgesoksok.di

import android.os.Process
import android.os.SystemClock
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.common.DefaultStepEventReporter
import com.yh.fridgesoksok.common.StepEventReporter
import com.yh.fridgesoksok.common.StepEventSession
import com.yh.fridgesoksok.local.impl.AndroidStepEventDevice
import com.yh.fridgesoksok.remote.events.OkHttpStepEventSender
import com.yh.fridgesoksok.remote.events.newStepEventClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

/** 가입 전 단계 이벤트 (단위 테스트는 StepEventReporter.None 또는 가짜 구현) */
@Module
@InstallIn(SingletonComponent::class)
object StepEventModule {

    @Provides
    @Singleton
    fun provideStepEventReporter(
        device: AndroidStepEventDevice,
        @ApplicationScope scope: CoroutineScope
    ): StepEventReporter = DefaultStepEventReporter(
        // 디버그 빌드는 실서버에 연결되므로 아무것도 보내지 않는다
        enabled = !BuildConfig.DEBUG,
        // 프로세스당 하나, 메모리에만 있는 값
        session = StepEventSession(),
        device = device,
        // 토큰을 붙이는 인터셉터가 없는 전용 클라이언트
        sender = OkHttpStepEventSender(newStepEventClient(), BuildConfig.BASE_URL),
        scope = scope,
        elapsedMs = { SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() }
    )
}
