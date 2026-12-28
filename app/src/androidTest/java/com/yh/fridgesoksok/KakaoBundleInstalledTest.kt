package com.yh.fridgesoksok

import android.content.pm.PackageManager
import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** The merged manifest of the installed app. See `KakaoBundleManifestTest`. */
@RunWith(AndroidJUnit4::class)
class KakaoBundleInstalledTest {

    @Test
    fun plainHttpIsNotAllowed() {
        assertFalse(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted)
    }

    @Test
    fun noKakaoCertificateScreenIsDeclared() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val activities = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
            .activities.orEmpty()
            .map { it.name }

        assertEquals(emptyList<String>(), activities.filter { it.startsWith("com.kakao.sdk.cert.") })
    }
}
