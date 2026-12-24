package com.yh.fridgesoksok.di

import com.yh.fridgesoksok.presentation.onboarding.CsvFoodDictionarySeeder
import com.yh.fridgesoksok.presentation.onboarding.FoodDictionarySeeder
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class FoodDictionaryModule {

    @Binds
    abstract fun bindFoodDictionarySeeder(seeder: CsvFoodDictionarySeeder): FoodDictionarySeeder
}
