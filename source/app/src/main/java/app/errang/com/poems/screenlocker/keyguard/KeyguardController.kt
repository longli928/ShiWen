package app.errang.com.poems.screenlocker.keyguard

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 系统 Keyguard（锁屏）适配层（v255 新增）。
 *
 * 边界说明：Android 公开 API 无法“成为系统锁屏”，本类只做两件事：
 * 1. 感知系统当前是否处于锁屏 / 是否设置了安全锁（图案/密码/指纹）；
 * 2. 用户滑完自绘锁屏后，把解锁动作交回系统：安全锁走 `requestDismissKeyguard`（弹系统验证），
 *    非安全锁直接收尾。
 *
 * 低版本（API < 26）没有 `requestDismissKeyguard`，只能 `finish()` 交还系统锁屏，
 * 与基准包行为一致（原版靠 `FLAG_DISMISS_KEYGUARD` 隐式消掉非安全锁）。
 */
class KeyguardController(private val activity: Activity) {

    private val manager: KeyguardManager? = try {
        activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    } catch (ignored: Throwable) {
        null
    }

    /** 系统是否处于锁屏状态（拿不到服务时按“已锁”处理，保证锁屏页正常显示）。 */
    fun isKeyguardLocked(): Boolean = try {
        manager?.isKeyguardLocked ?: true
    } catch (ignored: Throwable) {
        true
    }

    /** 是否设置了安全锁（图案/密码/PIN 等）。 */
    @Suppress("DEPRECATION")
    fun isDeviceSecure(): Boolean {
        try {
            val service = manager ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                service.isDeviceSecure
            } else {
                service.isKeyguardSecure
            }
        } catch (ignored: Throwable) {
            return false
        }
    }

    /**
     * 用户滑动解锁完成后的交接。
     *
     * @param onHandOff 结束后回调（用于 Activity 收尾/日志）
     */
    fun requestDismiss(onHandOff: (result: String) -> Unit) {
        if (!isKeyguardLocked()) {
            onHandOff("not-locked")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // API 21~25：无法主动发起验证，直接交还系统锁屏页。
            onHandOff("legacy")
            return
        }
        try {
            manager?.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    AppLog.d(TAG, "keyguard dismiss succeeded")
                    onHandOff("succeeded")
                }

                override fun onDismissCancelled() {
                    AppLog.d(TAG, "keyguard dismiss cancelled")
                    onHandOff("cancelled")
                }

                override fun onDismissError() {
                    AppLog.d(TAG, "keyguard dismiss error")
                    onHandOff("error")
                }
            }) ?: onHandOff("no-manager")
        } catch (t: Throwable) {
            AppLog.d(TAG, "requestDismissKeyguard fail: $t")
            onHandOff("exception")
        }
    }

    companion object {
        private const val TAG = "LockKeyguard"
    }
}
