package com.yh.fridgesoksok.presentation.onboarding

import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.Screen
import com.yh.fridgesoksok.presentation.common.comp.ConfirmDialog

@Composable
fun OnboardingScreen(
    navController: NavController,
    onboardingViewModel: OnboardingViewModel = hiltViewModel(),
    appInitializerViewModel: AppInitializerViewModel = hiltViewModel(),
) {
    val systemUiController = rememberSystemUiController()
    val barColor = MaterialTheme.colorScheme.primary
    val onboardingState by onboardingViewModel.state.collectAsStateWithLifecycle()
    val isInitDone by appInitializerViewModel.isInitializationCompleted.collectAsStateWithLifecycle()
    val isServerConnected by onboardingViewModel.isServerConnected.collectAsStateWithLifecycle()
    val initProgress by appInitializerViewModel.initializationProgress.collectAsStateWithLifecycle()
    val onboardingProgress by onboardingViewModel.onboardingProgress.collectAsStateWithLifecycle()
    val processingStatus by appInitializerViewModel.processingStatus.collectAsStateWithLifecycle()

    // 온보딩/초기화 시작 (종료 중인 Activity 에서는 시작하지 않아 중복 실행 방지)
    val activity = LocalActivity.current
    LaunchedEffect(Unit) {
        if (activity?.isFinishing == true) return@LaunchedEffect
        appInitializerViewModel.start()
        onboardingViewModel.start()
    }

    // 하단 바 색상 설정
    SideEffect {
        systemUiController.setNavigationBarColor(barColor)
    }

    // 온보딩 완료 후 네비게이션 처리
    LaunchedEffect(isInitDone, isServerConnected, onboardingState) {
        // 앱 초기화 대기
        if (!isInitDone) return@LaunchedEffect

        // 서버 연결 실패 시 대기
        if (!isServerConnected) return@LaunchedEffect

        // 온보딩 결과에 따른 네비게이션
        val targetRoute = when (onboardingState) {
            is OnboardingState.Success -> Screen.HomeScreen.route
            is OnboardingState.Error -> Screen.LoginScreen.route
            is OnboardingState.Loading -> return@LaunchedEffect
        }

        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    // UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 앱 로고
            Image(
                painter = painterResource(R.drawable.logo01),
                contentDescription = "App Logo",
                contentScale = ContentScale.None,
            )
        }

        // 로딩 상태 표시
        if (isServerConnected && (!isInitDone || onboardingState is OnboardingState.Loading)) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 128.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 진행 상태 텍스트
                Text(
                    text = if (!isInitDone) {
                        stringResource(R.string.onboarding_initializing)
                    } else {
                        stringResource(R.string.onboarding_checking_login)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )

                // 진행률 바
                val currentProgress = if (!isInitDone) initProgress else onboardingProgress
                LinearProgressIndicator(
                    progress = { currentProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onPrimary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                )

                // 퍼센티지
                Text(
                    text = "$currentProgress%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                )
            }
        }
    }

    // 서버 연결 실패 다이얼로그
    if (!isServerConnected) {
        val context = LocalContext.current
        ConfirmDialog(
            message = stringResource(R.string.error_server_connection),
            confirmText = stringResource(R.string.button_retry_short),
            confirmTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            confirmTextVisibility = true,
            confirmContainerColor = MaterialTheme.colorScheme.primaryContainer,
            onConfirm = {
                onboardingViewModel.retryOnboarding()
            },
            dismissTextVisibility = true,
            dismissText = stringResource(R.string.button_exit),
            onDismiss = {
                (context as? Activity)?.finishAffinity()
            }
        )
    }
}