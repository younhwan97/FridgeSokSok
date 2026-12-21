package com.yh.fridgesoksok

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The installed app declares no screen of Kakao's friend picker: the app never opens the picker, and those
 * screens crash with "Picker is not set" when anything starts them without the picker's settings
 * (Crashlytics, 1.8 (20), 15 Nov 2026). See `KakaoPickerManifestTest`.
 */
@RunWith(AndroidJUnit4::class)
class KakaoPickerActivitiesTest {

    @Test
    fun noKakaoFriendPickerActivityIsDeclared() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val activities = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
            .activities.orEmpty()
            .map { it.name }

        assertEquals(emptyList<String>(), activities.filter { it.startsWith("com.kakao.sdk.friend.") })
    }
}
