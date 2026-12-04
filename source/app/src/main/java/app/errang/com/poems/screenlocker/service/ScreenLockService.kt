package app.errang.com.poems.screenlocker.service

import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import app.errang.com.poems.screenlocker.keepalive.KeepAlarm
import app.errang.com.poems.screenlocker.receiver.HomeKeyEventReceiver
import app.errang.com.poems.screenlocker.receiver.ScreenLockReceiver
import app.errang.com.poems.screenlocker.setting.LockScreenSettings

/** 锁屏常驻服务（jadx 蓝本：screenlocker/service/ScreenLockService.java）。 */
class ScreenLockService : Service() {

    private var screenReceiver: ScreenLockReceiver? = null
    private var homeKeyReceiver: HomeKeyEventReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (LockScreenSettings.isScreenLockOn()) {
            registerScreenReceiver()
            registerHomeKeyReceiver()
            KeepAlarm.setAlarm(this)
        } else {
            unregisterReceiverQuietly(screenReceiver)
            unregisterReceiverQuietly(homeKeyReceiver)
            KeepAlarm.cancelAlarm(this)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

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
