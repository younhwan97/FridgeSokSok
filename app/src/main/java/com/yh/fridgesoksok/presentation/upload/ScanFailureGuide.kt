package com.yh.fridgesoksok.presentation.upload

import androidx.annotation.StringRes
import com.yh.fridgesoksok.R
import com.yh.fridgesoksok.presentation.common.constants.StringResources.ErrorMessages.PICTURE_RECOGNITION_FAILED
import com.yh.fridgesoksok.presentation.model.ReceiptSource

/** What a button on the scan failure screen does. */
enum class ScanFailureAction(@StringRes val label: Int) {
    // Send the same picture again
    RETRY(R.string.button_retry),

    // Back to the camera
    RETAKE(R.string.button_receipt_retake),

    // Open the photo picker
    PICK_ANOTHER(R.string.button_receipt_pick_another)
}

/**
 * What the scan failure screen shows: a line, the big button and, when there is one, a small button under it.
 */
data class ScanFailureGuide(
    @StringRes val message: Int,
    val primary: ScanFailureAction,
    val secondary: ScanFailureAction? = null
)

/**
 * The guide for a failure, by where the picture came from.
 * A picture that read nothing will not read better a second time, so the big button asks for another one:
 * a new photo, or another picture when it was not photographed here (a brighter place does not help a screenshot).
 * Without the picture ([canRetry] false: it could not be opened or prepared) nothing can be sent again.
 * Without a connection or with a server fault the picture is not to blame, so it is sent again.
 */
fun ScanFailure.guide(source: ReceiptSource, canRetry: Boolean = true): ScanFailureGuide = when (this) {
    ScanFailure.EMPTY -> when (source) {
        ReceiptSource.CAMERA ->
            ScanFailureGuide(message, ScanFailureAction.RETAKE, ScanFailureAction.RETRY.takeIf { canRetry })
        ReceiptSource.GALLERY, ReceiptSource.SHARE ->
            ScanFailureGuide(PICTURE_RECOGNITION_FAILED, ScanFailureAction.PICK_ANOTHER)
    }

    ScanFailure.NETWORK, ScanFailure.SERVER -> ScanFailureGuide(message, ScanFailureAction.RETRY)
}

/** A failure line or message as this screen shows it: the second sentence starts on a new line. */
internal fun String.withSentenceBreak(): String = replaceFirst(". ", ".\n")
