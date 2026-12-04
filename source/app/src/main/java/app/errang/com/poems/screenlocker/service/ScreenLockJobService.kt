package app.errang.com.poems.screenlocker.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Intent
import android.content.IntentFilter
import app.errang.com.poems.screenlocker.keepalive.KeepAlarm
import app.errang.com.poems.screenlocker.receiver.HomeKeyEventReceiver
import app.errang.com.poems.screenlocker.receiver.ScreenLockReceiver
import app.errang.com.poems.screenlocker.setting.LockScreenSettings

/** 锁屏 Job 服务（jadx 蓝本：screenlocker/service/ScreenLockJobService.java；SDK>25 的保活载体）。 */
class ScreenLockJobService : JobService() {

    private var screenReceiver: ScreenLockReceiver? = null
    private var homeKeyReceiver: HomeKeyEventReceiver? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (LockScreenSettings.isScreenLockOn()) {
            registerScreenReceiver()
            registerHomeKeyReceiver()
            KeepAlarm.setAlarm(this)
            return false
        }
        unregisterReceiverQuietly(screenReceiver)
        unregisterReceiverQuietly(homeKeyReceiver)
        KeepAlarm.cancelAlarm(this)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    override fun onDestroy() {
        unregisterReceiverQuietly(screenReceiver)
        unregisterReceiverQuietly(homeKeyReceiver)
        KeepAlarm.cancelAlarm(this)
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        screenReceiver = ScreenLockReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)
    }

    private fun registerHomeKeyReceiver() {
        if (homeKeyReceiver != null) return
        homeKeyReceiver = HomeKeyEventReceiver()
        registerReceiver(homeKeyReceiver, IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
    }

    private fun unregisterReceiverQuietly(receiver: android.content.BroadcastReceiver?) {
        if (receiver == null) return
        try {
            unregisterReceiver(receiver)
        } catch (ignored: IllegalArgumentException) {
        }
    }
}
