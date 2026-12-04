package app.errang.com.poems.screenlocker.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.errang.com.poems.screenlocker.activity.ScreenLockerActivity
import com.ShiWen.R

/**
 * 锁屏「全屏通知」拉起通道（v257 新增）。
 *
 * 背景：Android 10+ 的后台启动限制（BAL）会拒绝服务/广播直接 `startActivity`，
 * 真机日志为 `Background activity launch blocked! ... result code=102`。
 * 全屏通知（fullScreenIntent）是官方给「闹钟/来电类」界面的合法入口：
 * 灭屏时系统会直接展示该通知对应的 Activity，因此锁屏页可以被拉起。
 *
 * 前提：通知权限可用（Android 13+ 需用户允许）。拿不到权限时本类返回 false，
 * 由 [app.errang.com.poems.screenlocker.trigger.LockScreenTrigger] 走悬浮窗兜底。
 */
object LockScreenNotifier {

    private const val CHANNEL_ID = "lockscreen_trigger"
    private const val CHANNEL_NAME = "锁屏显示"
    private const val NOTIFICATION_ID = 0x5C10
    private const val REQUEST_CODE = 0x5C11

    /** 通知是否可用（含用户关闭渠道的情况）。 */
    fun canNotify(context: Context): Boolean = try {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    } catch (ignored: Throwable) {
        false
    }

    /** 建渠道（幂等）；IMPORTANCE_HIGH 才能触发全屏。 */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "灭屏时显示诗文锁屏"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    /** 发全屏通知；返回是否成功投递。 */
    fun postFullScreen(context: Context): Boolean {
        if (!canNotify(context)) return false
        ensureChannel(context)
        val intent = Intent(context, ScreenLockerActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pending = PendingIntent.getActivity(context, REQUEST_CODE, intent, flags)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("诗文锁屏")
            .setContentText("灭屏显示")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setShowWhen(false)
            // 8 秒没被系统用掉就自动消失，避免常驻通知栏
            .setTimeoutAfter(8000L)
            .setFullScreenIntent(pending, true)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (t: Throwable) {
            false
        }
    }

    /** 锁屏页起来后清掉通知，避免留在通知栏。 */
    fun cancel(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (ignored: Throwable) {
        }
    }
}
