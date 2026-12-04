package app.errang.com.poems.screenlocker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.errang.com.poems.core.app.ActivityStack
import app.errang.com.poems.screenlocker.activity.KeepAppAliveActivity
import app.errang.com.poems.screenlocker.setting.LockScreenSettings
import app.zengpu.com.utilskit.utils.AppLog

/** 闹钟唤醒（jadx 蓝本：screenlocker/receiver/AlarmReceiver.java）。 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        AppLog.d(TAG, "intent ${intent.action}")
        if (LockScreenSettings.isScreenLockOn()) {
            if (ActivityStack.createdCount == 0) {
                KeepAppAliveActivity.start(context)
            }
            app.errang.com.poems.screenlocker.keepalive.KeepAlarm.start(context)
        }
    }

    companion object {
        private const val TAG = "AlarmReceiver"
    }
}
