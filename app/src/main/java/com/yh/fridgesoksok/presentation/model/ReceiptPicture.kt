package com.yh.fridgesoksok.presentation.model

import android.graphics.Bitmap

/** Where a picture to scan came from. It decides what the screen offers when the scan fails. */
enum class ReceiptSource {
    // Taken with the app's camera
    CAMERA,

    // Chosen in the photo picker
    GALLERY,

    // Handed over by another app
    SHARE
}

/**
 * A picture to scan, together with where it came from (camera, home screen or another app -> upload screen).
 * [bitmap] is null when the picture could not be opened: the upload screen then says so instead of scanning.
 */
class ReceiptPicture(val bitmap: Bitmap?, val source: ReceiptSource)
