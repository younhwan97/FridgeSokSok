package com.yh.fridgesoksok.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** 앱 프로세스가 살아 있는 동안 유지되는 CoroutineScope (화면·서비스 수명과 무관한 짧은 백그라운드 작업용) */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object CoroutineModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        // 한 작업이 실패해도 다른 작업이 취소되지 않도록 SupervisorJob 사용
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
