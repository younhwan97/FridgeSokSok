package com.yh.fridgesoksok.presentation.onboarding

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * 온보딩 화면에서 로컬 음식 사전 준비를 시작하고 진행률을 보여주는 ViewModel
 * 실제 작업은 화면이 사라져도 계속되도록 [FoodDictionaryLoader] 가 맡음
 */
@HiltViewModel
class AppInitializerViewModel @Inject constructor(
    private val foodDictionaryLoader: FoodDictionaryLoader
) : ViewModel() {

    val isInitializationCompleted = foodDictionaryLoader.isFinished
    val initializationProgress = foodDictionaryLoader.progress
    val processingStatus = foodDictionaryLoader.status

    private var started = false

    /**
     * 로컬 데이터 초기화 시작 (화면당 한 번만 실행)
     */
    fun start() {
        if (started) return
        started = true
        foodDictionaryLoader.start()
    }
}
