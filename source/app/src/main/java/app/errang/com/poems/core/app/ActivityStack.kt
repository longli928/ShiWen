package app.errang.com.poems.core.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log

/**
 * Activity 生命周期跟踪器（jadx: app/c/a.java）。
 * 原版在 onResume/onPause 里附带友盟打点（app.c.c）——已随 D-003 去除，
 * 计数/活动列表逻辑直译保真。
 */
class ActivityStack {

    private var startedCount = 0
    private val activities = ArrayList<Activity>()
    private var callbacks: Application.ActivityLifecycleCallbacks? = null

    /** 原 a(Application)：注册生命周期回调。 */
    fun install(app: Application) {
        if (callbacks == null) {
            callbacks = object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                    createdCount++
                    activities.add(activity)
                }

                override fun onActivityStarted(activity: Activity) {}

                override fun onActivityResumed(activity: Activity) {
                    startedCount++
                    if (startedCount == 1) {
                        Log.d("Application", ">>>>>>>>>>>>>>>>> app foreground <<<<<<<<<<<<<<<<")
                    }
                }

                override fun onActivityPaused(activity: Activity) {
                    startedCount--
                    if (startedCount == 0) {
                        Log.d("Application", ">>>>>>>>>>>>>>>>> app background <<<<<<<<<<<<<<<<")
                    }
                }

                override fun onActivityStopped(activity: Activity) {}

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

                override fun onActivityDestroyed(activity: Activity) {
                    activities.remove(activity)
                }
            }
            app.registerActivityLifecycleCallbacks(callbacks)
        }
    }

    companion object {
        /** 原静态 int a：累计创建的 Activity 数。 */
        @JvmField
        var createdCount: Int = 0
    }
}
