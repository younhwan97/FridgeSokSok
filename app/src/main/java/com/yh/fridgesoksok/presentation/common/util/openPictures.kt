package com.yh.fridgesoksok.presentation.common.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.yh.fridgesoksok.presentation.common.extension.RECEIPT_UPLOAD_MAX_SIDE
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES
import com.yh.fridgesoksok.presentation.model.ReceiptPictures
import com.yh.fridgesoksok.presentation.model.ReceiptSource

/**
 * Opens the pictures of one scan (an address that must not be read is null). One of several is made as small as it is
 * sent right away, before the next one is opened, so that three large photos fit into the memory of a small phone.
 */
fun openPictures(
    context: Context,
    addresses: List<Uri?>,
    source: ReceiptSource,
    isWanted: () -> Boolean = { true }
): ReceiptPictures {
    val maxSide = if (addresses.size > 1) RECEIPT_UPLOAD_MAX_SIDE else GALLERY_MAX_SIDE
    return openPictures(addresses, source, isWanted) { address -> address?.let { uriToBitmap(context, it, maxSide) } }
}

/**
 * The first [MAX_SCAN_PICTURES] pictures, opened one after another. The result says when there were more, and how many
 * could not be opened. Stops in between once [isWanted] is false: the result is then of no use.
 */
internal fun <T> openPictures(
    addresses: List<T>,
    source: ReceiptSource,
    isWanted: () -> Boolean = { true },
    open: (T) -> Bitmap?
): ReceiptPictures {
    val taken = addresses.take(MAX_SCAN_PICTURES)
    val bitmaps = taken.mapNotNull { if (isWanted()) open(it) else null }
    return ReceiptPictures(
        bitmaps = bitmaps,
        source = source,
        notOpened = taken.size - bitmaps.size,
        isCut = addresses.size > taken.size
    )
}
