package com.yh.fridgesoksok.common

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference

/**
 * 현재 화면에 떠 있는(resumed) Activity 를 기억한다 (FridgeApplication 에서 등록).
 * 카카오톡 앱 로그인처럼 Activity context 가 있어야 시작할 수 있는 SDK 호출에 쓴다.
 */
object ResumedActivityTracker : Application.ActivityLifecycleCallbacks {

    private var resumed: WeakReference<Activity>? = null

    /** 지금 resumed 상태인 Activity (없으면 null) */
    val current: Activity?
        get() = resumed?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

    override fun onActivityResumed(activity: Activity) {
        resumed = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumed?.get() === activity) resumed = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
