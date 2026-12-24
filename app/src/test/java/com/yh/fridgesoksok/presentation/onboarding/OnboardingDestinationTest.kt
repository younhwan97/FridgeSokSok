package com.yh.fridgesoksok.presentation.onboarding

import com.yh.fridgesoksok.presentation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingDestinationTest {

    private fun destination(state: OnboardingState, connected: Boolean = true, ready: Boolean) =
        onboardingDestination(state, isServerConnected = connected, isFoodDictionaryReady = ready)

    @Test
    fun `not signed in goes to login while the food list is still loading`() {
        assertEquals(Screen.LoginScreen.route, destination(OnboardingState.Error, ready = false))
        assertEquals(Screen.LoginScreen.route, destination(OnboardingState.Error, ready = true))
    }

    @Test
    fun `signed in stays on the splash until the food list has finished`() {
        assertNull(destination(OnboardingState.Success, ready = false))
        assertEquals(Screen.HomeScreen.route, destination(OnboardingState.Success, ready = true))
    }

    @Test
    fun `nobody leaves the splash before the server has answered or without it`() {
        for (ready in listOf(false, true)) {
            assertNull(destination(OnboardingState.Loading, ready = ready))
            assertNull(destination(OnboardingState.Error, connected = false, ready = ready))
        }
    }
}
