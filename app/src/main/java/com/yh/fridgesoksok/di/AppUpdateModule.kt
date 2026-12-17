package com.yh.fridgesoksok.di

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.yh.fridgesoksok.domain.repository.AppUpdatePromptRepository
import com.yh.fridgesoksok.local.impl.AppUpdatePromptRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Google Play In-App Updates (flexible flow), used by presentation/update/AppUpdateViewModel. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppUpdateModule {

    @Binds
    @Singleton
    abstract fun bindAppUpdatePromptRepository(impl: AppUpdatePromptRepositoryImpl): AppUpdatePromptRepository

    companion object {
        // Creating it talks to nobody; every call fails quietly when Play is missing (see AppUpdateViewModel)
        @Provides
        @Singleton
        fun provideAppUpdateManager(@ApplicationContext context: Context): AppUpdateManager =
            AppUpdateManagerFactory.create(context)
    }
}
