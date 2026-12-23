package com.yh.fridgesoksok.presentation.common.extension

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri

fun Context.isNotificationPermissionGranted(): Boolean {
    return NotificationManagerCompat.from(this).areNotificationsEnabled()
}

fun launchNotificationSettings(context: Context) {
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.also {
        context.startActivity(it)
    }
}

/**
 * Opens this app's page in the system settings (permissions are changed there).
 */
fun launchAppSettings(context: Context) {
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.also {
        // A phone without that settings page must not crash the app
        runCatching { context.startActivity(it) }
    }
}

/**
 * Opens [url] in the user's browser with a plain ACTION_VIEW intent.
 * Returns false when no app on the phone can open it.
 */
fun launchUrl(context: Context, url: String): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }