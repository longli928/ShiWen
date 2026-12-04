package app.errang.com.poems.screenlocker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.errang.com.poems.screenlocker.activity.ScreenLockerActivity
import app.errang.com.poems.screenlocker.setting.LockScreenSettings
import app.errang.com.poems.screenlocker.trigger.LockScreenTrigger
import app.zengpu.com.utilskit.utils.AppLog

/** 灭屏拉起锁屏界面（jadx 蓝本：screenlocker/receiver/ScreenLockReceiver.java）。 */
class ScreenLockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_SCREEN_OFF) {
            val enabled = LockScreenSettings.isScreenLockOn()
            val showing = ScreenLockerActivity.isShowing
            AppLog.d(TAG, "屏幕熄灭 开关=$enabled 锁屏页在前台=$showing")
            // v293：锁屏页已在前台时（它自己到点或系统超时熄灭），不再拉起——
            // 否则全屏通知会把屏幕重新点亮，「熄灭→点亮」变成永不熄屏。
            if (enabled && !showing) {
                LockScreenTrigger.trigger(context)
            }
        } else if (action == Intent.ACTION_SCREEN_ON) {
            AppLog.d(TAG, "屏幕亮了")
        }
    }

    companion object {
        private const val TAG = "ScreenLockReceiver"
    }
}
