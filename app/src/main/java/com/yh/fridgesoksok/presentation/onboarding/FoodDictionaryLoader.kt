package com.yh.fridgesoksok.presentation.onboarding

import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.di.ApplicationScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FoodDictionary"

/** Fills the local food dictionary when it needs filling. Returns at once when it is up to date. */
fun interface FoodDictionarySeeder {
    suspend fun seed(onProgress: (percent: Int, status: String) -> Unit)
}

/**
 * Loads the food dictionary once for the whole process. It runs on the application scope, so it goes on
 * when the splash gives way to the login screen, and every screen sees the same [isFinished].
 */
@Singleton
class FoodDictionaryLoader @Inject constructor(
    @ApplicationScope private val scope: CoroutineScope,
    private val seeder: FoodDictionarySeeder,
) {
    private val _isFinished = MutableStateFlow(false)

    /** True once the last load has ended, well or badly. Home must not open before. */
    val isFinished = _isFinished.asStateFlow()

    private val _progress = MutableStateFlow(0)
    val progress = _progress.asStateFlow()

    private val _status = MutableStateFlow("")
    val status = _status.asStateFlow()

    private val running = AtomicBoolean(false)

    /**
     * Starts loading unless a load is already running. After a failed load the next call tries again;
     * after a good one the seeder finds its record and returns at once.
     */
    fun start() {
        if (!running.compareAndSet(false, true)) return
        _isFinished.value = false
        _progress.value = 0
        scope.launch {
            try {
                seeder.seed { percent, status ->
                    _progress.value = percent
                    _status.value = status
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The list only feeds the name suggestions, so the user still gets in
                Logger.e(TAG, "food dictionary load failed: ${e.message}", e)
            } finally {
                _progress.value = 100
                _status.value = ""
                // In this order: a start() in between is ignored instead of being marked finished too early
                _isFinished.value = true
                running.set(false)
            }
        }
    }
}
