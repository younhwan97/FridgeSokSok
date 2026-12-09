package com.yh.fridgesoksok.local.di

import android.content.Context
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.local.freshfood.FreshFoodCatalog
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private const val TAG = "FreshFoodCatalog"
private const val FRESH_FOODS_FILE = "fresh_foods.tsv"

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
}
