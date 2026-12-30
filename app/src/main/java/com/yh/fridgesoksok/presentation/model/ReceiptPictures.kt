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

/** How many pictures one scan takes, as the server does. */
const val MAX_SCAN_PICTURES = 3

/**
 * The pictures of one scan, together with where they came from (camera, home screen or another app -> upload screen).
 * [bitmaps] holds the ones that could be opened, at most [MAX_SCAN_PICTURES]. With none the upload screen says so
 * instead of scanning. [notOpened] counts the others, and [isCut] is true when more than the limit were handed over.
 */
class ReceiptPictures(
    val bitmaps: List<Bitmap>,
    val source: ReceiptSource,
    val notOpened: Int = 0,
    val isCut: Boolean = false
)
