package com.yh.fridgesoksok.presentation.onboarding

import com.yh.fridgesoksok.presentation.Screen

/**
 * Where the splash goes next, or null while it stays. Home waits for the food dictionary; login does not
 * (the wait moves behind the sign-in, see LoginViewModel), so a new user sees it as soon as the server answered.
 */
internal fun onboardingDestination(
    state: OnboardingState,
    isServerConnected: Boolean,
    isFoodDictionaryReady: Boolean
): String? = when {
    !isServerConnected -> null
    state is OnboardingState.Error -> Screen.LoginScreen.route
    state is OnboardingState.Success && isFoodDictionaryReady -> Screen.HomeScreen.route
    else -> null
}
