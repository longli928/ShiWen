package app.errang.com.poems.screenlocker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.zengpu.com.utilskit.utils.AppLog

/** Home 键/系统弹窗事件（jadx 蓝本：screenlocker/receiver/HomeKeyEventReceiver.java；原版仅日志）。 */
class HomeKeyEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        AppLog.d(TAG, "onReceive: action: $action")
        if (action == Intent.ACTION_CLOSE_SYSTEM_DIALOGS) {
            val reason = intent.getStringExtra("reason")
            AppLog.d(TAG, "reason: $action")
            if (reason == "homekey" || reason == "recentapps" || reason == "lock") return
            reason == "assist"
        }
    }

    companion object {
        private const val TAG = "HomeKeyEventReceiver"
    }
}
