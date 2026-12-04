package app.errang.com.poems.screenlocker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.errang.com.poems.core.app.ActivityStack
import app.errang.com.poems.screenlocker.activity.KeepAppAliveActivity
import app.errang.com.poems.screenlocker.setting.LockScreenSettings

/** 开机/日期变更等系统事件拉起保活（jadx 蓝本：screenlocker/receiver/BootReceiver.java）。 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (LockScreenSettings.isScreenLockOn()) {
            if (ActivityStack.createdCount == 0) {
                KeepAppAliveActivity.start(context)
            }
            app.errang.com.poems.screenlocker.keepalive.KeepAlarm.start(context)
        }
    }
}
