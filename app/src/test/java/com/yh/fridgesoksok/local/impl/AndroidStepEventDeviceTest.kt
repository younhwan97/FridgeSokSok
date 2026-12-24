package com.yh.fridgesoksok.local.impl

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * first_launch on a real PackageManager and SharedPreferences (Robolectric): a new install counts once,
 * an app updated from a version without the flag (1.12 or older) never does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, manifest = Config.NONE)
class AndroidStepEventDeviceTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    private val stored get() = context.getSharedPreferences("step_events", Context.MODE_PRIVATE).all

    private fun install(firstInstall: Long, lastUpdate: Long) {
        shadowOf(context.packageManager).installPackage(PackageInfo().apply {
            packageName = context.packageName
            firstInstallTime = firstInstall
            lastUpdateTime = lastUpdate
        })
    }

    @Test
    fun `a new install is a first launch in its first process only`() {
        install(firstInstall = 1_000L, lastUpdate = 1_000L)

        val firstProcess = AndroidStepEventDevice(context)
        assertTrue(firstProcess.firstLaunch)
        assertTrue(firstProcess.firstLaunch)
        assertFalse(AndroidStepEventDevice(context).firstLaunch)
    }

    @Test
    fun `an app updated from a version without the flag is not a first launch`() {
        install(firstInstall = 1_000L, lastUpdate = 2_000L)

        assertFalse(AndroidStepEventDevice(context).firstLaunch)
    }

    @Test
    fun `the flag is set after an update too, and it is the only thing stored`() {
        install(firstInstall = 1_000L, lastUpdate = 2_000L)

        AndroidStepEventDevice(context).firstLaunch

        assertEquals(mapOf("launched" to true), stored)
    }

    @Test
    fun `unreadable install times are not counted, and the flag is still set`() {
        // A package the PackageManager does not know: getPackageInfo throws NameNotFoundException
        val unknown = object : ContextWrapper(context) {
            override fun getPackageName(): String = "not.installed"
        }

        assertFalse(AndroidStepEventDevice(unknown).firstLaunch)
        assertEquals(mapOf("launched" to true), stored)
    }
}
