package app.errang.com.poems.screenlocker.keepalive

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import app.errang.com.poems.screenlocker.receiver.AlarmReceiver
import app.errang.com.poems.screenlocker.service.ScreenLockJobService
import app.errang.com.poems.screenlocker.service.ScreenLockService

/***
 * 锁屏保活三件套入口（jadx 蓝本：screenlocker/a.java，混淆 a → KeepAlarm）。
 *
 * 按系统版本二选一拉起常驻服务/任务；b/c 管理闹钟（AlarmReceiver 轮询）。
 * 服务存活判定用 ActivityManager（原版经由 a.h 前台检查，语义等价）。
 */
object KeepAlarm {

    /** v167：创建过 Activity 或 SDK≤25 时走 Service，否则走 JobService。 */
    fun start(context: Context) {
        if (app.errang.com.poems.core.app.ActivityStack.createdCount == 0 && Build.VERSION.SDK_INT > 25) {
            if (isServiceRunning(context, ScreenLockJobService::class.java)) return
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val info = JobInfo.Builder(
                System.currentTimeMillis().toInt(),
                ComponentName(context.packageName, ScreenLockJobService::class.java.name)
            )
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                .setPersisted(true)
                .setOverrideDeadline(5000L)
                .setRequiresCharging(false)
                .setRequiresDeviceIdle(false)
                .build()
            scheduler.schedule(info)
        } else {
            if (isServiceRunning(context, ScreenLockService::class.java)) return
            context.startService(Intent(context, ScreenLockService::class.java))
        }
    }

    /** 定时唤醒闹钟（原 b）。 */
    fun setAlarm(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT
        )
        when {
            Build.VERSION.SDK_INT >= 23 -> alarm.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime(), intent
            )
            Build.VERSION.SDK_INT >= 19 -> alarm.setExact(
                AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime(), intent
            )
            else -> alarm.setRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime(), 180000L, intent)
        }
    }

    /** 取消闹钟（原 c）。 */
    fun cancelAlarm(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_CANCEL_CURRENT
        )
        alarm.cancel(intent)
    }

    private fun isServiceRunning(context: Context, cls: Class<out Service>): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return manager.getRunningServices(Int.MAX_VALUE).any { it.service.className == cls.name }
    }
}
