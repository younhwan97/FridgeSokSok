package com.yh.fridgesoksok.local.impl

import android.content.Context
import android.os.Build
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.common.FirstLaunch
import com.yh.fridgesoksok.common.LaunchedFlagStore
import com.yh.fridgesoksok.common.StepEventDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS = "step_events"
private const val KEY_LAUNCHED = "launched"
private const val PLAY_STORE = "com.android.vending"

/**
 * 단계 이벤트의 공통 값. 기기에 저장하는 것은 '실행한 적 있음' 표시 하나뿐이다 (식별자 없음).
 * 값은 프로세스당 한 번만 읽는다 (백그라운드 스레드에서 처음 쓰일 때).
 */
@Singleton
class AndroidStepEventDevice @Inject constructor(
    @ApplicationContext private val context: Context
) : StepEventDevice {

    private val first = FirstLaunch(
        store = object : LaunchedFlagStore {
            private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
            override fun wasLaunched(): Boolean = prefs.contains(KEY_LAUNCHED)
            override fun markLaunched() = prefs.edit().putBoolean(KEY_LAUNCHED, true).apply()
        },
        // The two times are only compared here; they are never stored or sent
        neverUpdated = {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.firstInstallTime == info.lastUpdateTime
        }
    )

    override val firstLaunch: Boolean get() = first.value

    override val fromPlay: Boolean by lazy {
        runCatching { installerPackage() == PLAY_STORE }.getOrDefault(false)
    }

    override val appVersionCode: Int = BuildConfig.VERSION_CODE

    override val osApi: Int = Build.VERSION.SDK_INT

    private fun installerPackage(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
}
