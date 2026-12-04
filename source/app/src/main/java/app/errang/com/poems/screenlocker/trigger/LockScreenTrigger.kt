package app.errang.com.poems.screenlocker.trigger

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.errang.com.poems.screenlocker.activity.ScreenLockerActivity
import app.errang.com.poems.screenlocker.notification.LockScreenNotifier
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 灭屏拉起锁屏的统一入口（v257）。
 *
 * Android 10+ 对「后台启动 Activity」有 BAL 限制，实测真机（Android 16/HyperOS）
 * 服务里直接 `startActivity` 会被拒：`Background activity launch blocked! ... code=102`。
 * 这里按「两条路并行」处理，谁先成功算谁：
 *
 * 1. **全屏通知**（官方路径）：高优先级通知 + `fullScreenIntent`，灭屏时系统直接展示锁屏页；
 * 2. **悬浮窗兜底**：已授予「显示在其他应用上层」时，先挂一个 1×1 透明悬浮窗，
 *    让本 UID 具备「非 Activity 可见窗口」，再 `startActivity`（AOSP 对该情形豁免 BAL），
 *    启动后 ~2s 移除悬浮窗；
 * 3. 两者都不满足时仍尝试一次直接 `startActivity`（App 正在前台时可用）。
 *
 * 锁屏 Activity 是 `singleInstance`，多条路径重复触发不会叠多个实例。
 */
object LockScreenTrigger {

    private const val TAG = "LockTrigger"

    /** 是否已授予「显示在其他应用上层」。 */
    fun canDrawOverlay(context: Context): Boolean = try {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    } catch (ignored: Throwable) {
        false
    }

    /**
     * 灭屏入口（v293 定稿）：先发全屏通知、再做悬浮窗兜底启动。
     *
     * 实测本机只在「灭屏瞬间」投全屏通知才会被系统直接拉起；亮屏后再投只当普通通知。
     * 因此唤醒可靠性与「屏幕能熄灭」靠调用方区分：锁屏页已经在前台时（页面里的 15 秒/
     * 系统超时熄灭），`ScreenLockReceiver` 不会再调本方法，避免「熄灭→点亮」循环。
     */
    fun trigger(context: Context) {
        val notified = LockScreenNotifier.postFullScreen(context)
        AppLog.d(TAG, "trigger notify=$notified overlay=${canDrawOverlay(context)}")
        startWithOverlay(context)
    }

    private fun startWithOverlay(context: Context) {
        if (!canDrawOverlay(context)) {
            start(context)
            return
        }
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (manager == null) {
            start(context)
            return
        }
        val view = View(context).apply { setBackgroundColor(Color.TRANSPARENT) }
        val params = WindowManager.LayoutParams(
            1,
            1,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            alpha = 0.01f
        }
        val added = try {
            manager.addView(view, params)
            true
        } catch (t: Throwable) {
            AppLog.d(TAG, "add overlay fail: $t")
            false
        }
        if (!added) {
            start(context)
            return
        }
        val handler = Handler(Looper.getMainLooper())
        // 给 WMS 一点时间让窗口可见，再发起启动
        handler.postDelayed({
            start(context)
            handler.postDelayed({
                try {
                    manager.removeView(view)
                } catch (ignored: Throwable) {
                }
            }, 2000L)
        }, 120L)
    }

    private fun start(context: Context) {
        try {
            ScreenLockerActivity.start(context)
        } catch (t: Throwable) {
            AppLog.d(TAG, "start lock screen fail: $t")
        }
    }
}
