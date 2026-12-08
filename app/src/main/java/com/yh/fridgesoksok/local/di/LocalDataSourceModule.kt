package com.yh.fridgesoksok.local.di

import com.yh.fridgesoksok.data.local.LocalFoodCacheDataSource
import com.yh.fridgesoksok.data.local.LocalFoodDataSource
import com.yh.fridgesoksok.local.impl.LocalFoodCacheDataSourceImpl
import com.yh.fridgesoksok.data.local.LocalUserDataSource
import com.yh.fridgesoksok.local.impl.LocalFoodDataSourceImpl
import com.yh.fridgesoksok.local.impl.LocalUserDataSourceImpl
import com.yh.fridgesoksok.local.security.KeystoreTokenCipher
import com.yh.fridgesoksok.local.security.TokenCipher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LocalDataSourceModule {

    @Binds
    @Singleton
    abstract fun bindLocalUserDataSource(source: LocalUserDataSourceImpl): LocalUserDataSource

    @Binds
    @Singleton
    abstract fun bindLocalFoodDataSource(source: LocalFoodDataSourceImpl): LocalFoodDataSource

    @Binds
    @Singleton
    abstract fun bindLocalFoodCacheDataSource(source: LocalFoodCacheDataSourceImpl): LocalFoodCacheDataSource

    @Binds
    @Singleton
    abstract fun bindTokenCipher(cipher: KeystoreTokenCipher): TokenCipher
}