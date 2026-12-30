package com.yh.fridgesoksok.presentation.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.yh.fridgesoksok.presentation.model.MAX_SCAN_PICTURES

private const val CONTENT_SCHEME = "content"

/** One or several pictures shared from another app. Everything else that may reach the exported screen is not a share. */
internal fun Intent.isPictureShare(): Boolean =
    (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) && type?.startsWith("image/") == true

/**
 * The addresses of the shared pictures in their order, null for one that must not be read; a share without any is one
 * null. The intent comes from another app, so only a content:// address of another app's provider is accepted; a file,
 * or a provider of this app, would let the sender have this app read its own files. Nothing else in the intent is
 * looked at, and of a list only as many as tell whether it is longer than one scan takes.
 */
internal fun Intent.sharedPictureAddresses(isOwnProvider: (authority: String) -> Boolean): List<Uri?> {
    // A list from another app can hold anything
    val shared: List<Any?>? = try {
        if (action == Intent.ACTION_SEND_MULTIPLE) {
            IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            listOf(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
        }
    } catch (_: RuntimeException) {
        // Extras this app cannot unpack
        null
    }
    return shared.orEmpty().ifEmpty { listOf(null) }
        .take(MAX_SCAN_PICTURES + 1)
        .map { address -> (address as? Uri)?.takeIf { it.isOfAnotherApp(isOwnProvider) } }
}

private fun Uri.isOfAnotherApp(isOwnProvider: (authority: String) -> Boolean): Boolean {
    // content://<user number>@<authority>/... is the same provider
    val provider = authority?.substringAfterLast('@')
    return scheme == CONTENT_SCHEME && !provider.isNullOrEmpty() && !isOwnProvider(provider)
}

/** Whether the authority is one of this app's own providers (null for apps that are not visible, so never ours). */
internal fun Context.isOwnProvider(authority: String): Boolean =
    packageManager.resolveContentProvider(authority, 0)?.packageName == packageName
