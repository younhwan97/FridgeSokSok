package com.yh.fridgesoksok.presentation.upload

import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/**
 * Records a failed receipt scan so failures can be counted by cause.
 * Only the outcome and the HTTP status are sent: never the picture, item names, tokens or user ids.
 */
interface ScanFailureReporter {
    /**
     * @param outcome one of [OUTCOME_EMPTY], [OUTCOME_NETWORK], [OUTCOME_HTTP]
     * @param httpStatus the response's status code, null when no response arrived
     */
    fun report(outcome: String, httpStatus: Int?)

    companion object {
        // The scan answered but read no food
        const val OUTCOME_EMPTY = "empty"

        // No connection or a timeout (no HTTP response)
        const val OUTCOME_NETWORK = "network"

        // The server answered with an error status
        const val OUTCOME_HTTP = "http"
    }
}

/** A non-fatal Crashlytics report with the outcome and the HTTP status as custom keys. */
class CrashlyticsScanFailureReporter @Inject constructor() : ScanFailureReporter {

    override fun report(outcome: String, httpStatus: Int?) {
        val keys = CustomKeysAndValues.Builder()
            .putString(KEY_OUTCOME, outcome)
            .putInt(KEY_HTTP_STATUS, httpStatus ?: NO_HTTP_STATUS)
            .build()
        // A report must never break the scan screen (e.g. Firebase not initialised)
        runCatching {
            FirebaseCrashlytics.getInstance().recordException(ReceiptScanFailedException(outcome), keys)
        }
    }

    private class ReceiptScanFailedException(outcome: String) : Exception("Receipt scan failed: $outcome")

    private companion object {
        const val KEY_OUTCOME = "scan_outcome"
        const val KEY_HTTP_STATUS = "scan_http_status"
        const val NO_HTTP_STATUS = -1
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ScanFailureReporterModule {

    @Binds
    abstract fun bindScanFailureReporter(impl: CrashlyticsScanFailureReporter): ScanFailureReporter
}
