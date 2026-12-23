package com.yh.fridgesoksok.di

import com.yh.fridgesoksok.common.LoginFailureReporter
import com.yh.fridgesoksok.service.CrashlyticsLoginFailureReporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Records sign-in failures as Crashlytics non-fatals (unit tests use LoginFailureReporter.None or a fake). */
@Module
@InstallIn(SingletonComponent::class)
abstract class FailureReporterModule {

    @Binds
    abstract fun bindLoginFailureReporter(impl: CrashlyticsLoginFailureReporter): LoginFailureReporter
}
