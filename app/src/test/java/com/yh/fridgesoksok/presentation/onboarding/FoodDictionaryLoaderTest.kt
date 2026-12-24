package com.yh.fridgesoksok.presentation.onboarding

import androidx.lifecycle.ViewModelStore
import com.yh.fridgesoksok.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class FoodDictionaryLoaderTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var seedCount = 0
    private var seededCount = 0
    private var gate = CompletableDeferred<Unit>()
    private var failure: Exception? = null

    // Stands for the application scope: no screen or ViewModel can cancel it.
    // The handler keeps an exception that escapes the loader inside this test.
    private val appScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> })
    }
    private val loader by lazy {
        FoodDictionaryLoader(appScope) { onProgress ->
            seedCount++
            onProgress(50, "1 / 2")
            gate.await()
            failure?.let { throw it }
            seededCount++
        }
    }

    @Test
    fun `loading goes on after the splash is gone`() {
        val splash = ViewModelStore()
        val viewModel = AppInitializerViewModel(loader)
        splash.put("splash", viewModel)
        viewModel.start()
        mainDispatcherRule.advance()

        splash.clear()
        gate.complete(Unit)
        mainDispatcherRule.advance()

        // Ran to its end, not merely stopped
        assertEquals(1, seededCount)
        assertTrue(loader.isFinished.value)
        assertEquals(100, loader.progress.value)
    }

    @Test
    fun `a second splash joins the running load instead of starting another`() {
        AppInitializerViewModel(loader).start()
        mainDispatcherRule.advance()
        val second = AppInitializerViewModel(loader)
        second.start()
        mainDispatcherRule.advance()

        assertEquals(1, seedCount)
        assertFalse(second.isInitializationCompleted.value)

        gate.complete(Unit)
        mainDispatcherRule.advance()

        assertEquals(1, seedCount)
        assertTrue(second.isInitializationCompleted.value)
    }

    @Test
    fun `a failed load counts as finished and is tried again on the next start`() {
        failure = IOException("disk full")
        AppInitializerViewModel(loader).start()
        gate.complete(Unit)
        mainDispatcherRule.advance()

        assertTrue(loader.isFinished.value)

        failure = null
        gate = CompletableDeferred()
        AppInitializerViewModel(loader).start()
        mainDispatcherRule.advance()

        assertEquals(2, seedCount)
        assertFalse(loader.isFinished.value)

        gate.complete(Unit)
        mainDispatcherRule.advance()
        assertTrue(loader.isFinished.value)
    }
}
