package com.yh.fridgesoksok.local.di

import android.content.Context
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.local.freshfood.FreshFoodCatalog
import com.yh.fridgesoksok.local.freshfood.FrozenFoodTimes
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private const val TAG = "FreshFoodCatalog"
private const val FRESH_FOODS_FILE = "fresh_foods.tsv"
private const val FROZEN_HOURS_FILE = "frozen_hours.tsv"
private const val FROZEN_ENDINGS_FILE = "frozen_name_endings.tsv"

@Module
@InstallIn(SingletonComponent::class)
internal object LocalFreshFoodModule {

    // LocalFoodDataSourceImpl takes it as dagger.Lazy, so the asset is read on the IO thread at the first search
    @Provides
    @Singleton
    fun provideFreshFoodCatalog(@ApplicationContext context: Context): FreshFoodCatalog =
        try {
            val tsv = context.assets.open(FRESH_FOODS_FILE).bufferedReader().use { it.readText() }
            FreshFoodCatalog.parse(tsv, extendedCategories = BuildConfig.EXTENDED_CATEGORIES)
        } catch (e: Exception) {
            // Dictionary suggestions keep working without the table
            Logger.e(TAG, "Cannot read $FRESH_FOODS_FILE: ${e.message}", e)
            FreshFoodCatalog.EMPTY
        }

    // Also taken as dagger.Lazy and read at the first search
    @Provides
    @Singleton
    fun provideFrozenFoodTimes(@ApplicationContext context: Context): FrozenFoodTimes =
        try {
            val hours = context.assets.open(FROZEN_HOURS_FILE).bufferedReader().use { it.readText() }
            val endings = context.assets.open(FROZEN_ENDINGS_FILE).bufferedReader().use { it.readText() }
            FrozenFoodTimes.parse(hours, endings)
        } catch (e: Exception) {
            // Suggestions keep working without freezer times (the storage switch then keeps the date)
            Logger.e(TAG, "Cannot read $FROZEN_HOURS_FILE: ${e.message}", e)
            FrozenFoodTimes.EMPTY
        }
}
