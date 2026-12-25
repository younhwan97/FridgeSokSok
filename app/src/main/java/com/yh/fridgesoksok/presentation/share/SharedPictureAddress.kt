package com.yh.fridgesoksok.presentation.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

private const val CONTENT_SCHEME = "content"

/** One picture shared from another app. Everything else that may reach the exported screen is not a share. */
internal fun Intent.isPictureShare(): Boolean =
    action == Intent.ACTION_SEND && type?.startsWith("image/") == true

/**
 * The address of the shared picture, or null when it must not be read. The intent comes from another app, so only a
 * content:// address of another app's provider is accepted; a file, or a provider of this app, would let the sender
 * have this app read its own files. Nothing else in the intent is looked at.
 */
internal fun Intent.sharedPictureAddress(isOwnProvider: (authority: String) -> Boolean): Uri? {
    val address = try {
        IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
    } catch (_: RuntimeException) {
        // Extras this app cannot unpack
        null
    } ?: return null
    // content://<user number>@<authority>/... is the same provider
    val authority = address.authority?.substringAfterLast('@')
    return address.takeIf { it.scheme == CONTENT_SCHEME && !authority.isNullOrEmpty() && !isOwnProvider(authority) }
}

/** Whether the authority is one of this app's own providers (null for apps that are not visible, so never ours). */
internal fun Context.isOwnProvider(authority: String): Boolean =
    packageManager.resolveContentProvider(authority, 0)?.packageName == packageName
