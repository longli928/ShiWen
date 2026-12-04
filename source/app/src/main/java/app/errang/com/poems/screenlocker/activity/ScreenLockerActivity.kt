package app.errang.com.poems.screenlocker.activity

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.screenlocker.keyguard.KeyguardController
import app.errang.com.poems.screenlocker.notification.LockScreenNotifier
import app.errang.com.poems.screenlocker.ui.LockScreenRoute
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 锁屏主界面（v255：Kotlin + Jetpack Compose + 系统 Keyguard 重写）。
 *
 * 与基准包的对应关系：
 * - 窗口参数逐项保留（show when locked / dismiss keyguard / dim 0.8 / 半透明导航 / 4870 后 r()）；
 * - 界面与交互改为 `LockScreenRoute`（Compose），壁纸只读系统壁纸；
 * - 解锁完成后不再直接 `finish()`，而是交给 [KeyguardController]：
 *   安全锁弹系统验证，非安全锁直接收尾；VERIFY/CANCEL 时留在本页可再试。
 *
 * 类名、包名、singleInstance、showOnLockScreen、启动方式（[start]）全部不变，
 * 保证 Manifest / 快捷方式 / 厂商白名单兼容。
 */
class ScreenLockerActivity : BaseActivity() {

    private var keyguard: KeyguardController? = null
    private var unlockRequested = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // 原 onCreate：4718592 = SHOW_WHEN_LOCKED|DISMISS_KEYGUARD，2 = DIM_BEHIND，
        // 134217728 = TRANSLUCENT_NAVIGATION，4870 后接 r() 处理沉浸位。
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.attributes.dimAmount = 0.8f
        window.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
        window.addFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        // v292：锁屏窗口必须真正铺满物理屏。实测即使带 LAYOUT_FULLSCREEN，
        // 系统仍按「状态栏高度」把窗口算成 y=138 起（黑条就来自这条缝），
        // 加 LAYOUT_NO_LIMITS 让窗口直接取物理屏边界（锁屏页无输入法，无副作用）。
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        // v294：本机实测窗口仍被按状态栏高度(138px)下移，appBounds=Rect(0,138…)。
        // 显式声明「不贴合任何系统栏 insets」+ 允许进入刘海区，窗口才取满物理屏。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        // 只保留「布局延伸」三位；FULLSCREEN/HIDE_NAVIGATION/IMMERSIVE 交给
        // WindowInsetsController 处理，避免旧新两套系统栏接口互相覆盖。
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            // API 27+ 官方推荐写法，与上面的 flag 等价，双保险。
            setShowWhenLocked(true)
        }
        keyguard = KeyguardController(this)
        // 全屏通知只是拉起手段，页面起来后清掉，避免留在通知栏
        LockScreenNotifier.cancel(this)
        AppLog.d(
            TAG,
            "onCreate locked=${keyguard?.isKeyguardLocked()} secure=${keyguard?.isDeviceSecure()}"
        )

        setContent {
            LockScreenRoute(
                onDim = { setDim(it) },
                onUnlock = { onCancelled -> requestUnlock(onCancelled) }
            )
        }
        applyImmersive()
    }

    /** v290/v291：内容真正 edge-to-edge + 系统栏透明并隐去。 */
    private fun applyImmersive() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply { fitInsetsTypes = 0 }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.apply {
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    /** 原 a(float)：每 5% 才写一次 dimAmount，避免每帧改窗口属性。 */
    private fun setDim(amount: Float) {
        if ((100 * amount).toInt() % 5 != 0) return
        val attributes = window.attributes
        if (attributes.dimAmount == amount) return
        attributes.dimAmount = amount
        window.attributes = attributes
    }

    /** 滑动完成：安全锁交系统验证，非安全锁直接收尾。 */
    private fun requestUnlock(onCancelled: () -> Unit) {
        if (unlockRequested) return
        unlockRequested = true
        val controller = keyguard
        if (controller == null) {
            finish()
            return
        }
        AppLog.d(TAG, "requestUnlock locked=${controller.isKeyguardLocked()} secure=${controller.isDeviceSecure()}")
        controller.requestDismiss { result ->
            AppLog.d(TAG, "requestUnlock result=$result")
            when (result) {
                "cancelled", "error", "exception", "no-manager" -> {
                    // 用户取消验证 / 系统拒绝：留在锁屏页，界面回弹后可重新滑动。
                    unlockRequested = false
                    onCancelled()
                }
                else -> finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isShowing = true
    }

    override fun onPause() {
        super.onPause()
        isShowing = false
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // singleInstance：全屏通知把已存在实例拉到前台时不会走 onCreate
        LockScreenNotifier.cancel(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        closeDatabase()
        keyguard = null
    }

    /** 原 p()：锁屏不使用低版本自绘状态栏。 */
    override fun useCustomStatusBar(): Boolean = false

    companion object {
        private const val TAG = "ScreenLockerActivity"

        /**
         * 锁屏页是否在前台（v293）。
         *
         * 灭屏广播据此决定要不要重新拉起：页面本身在屏上时说明这次熄灭是超时/自动熄屏，
         * 再拉起会把屏幕重新点亮，形成「永不熄屏」。
         */
        @Volatile
        var isShowing = false
            private set

        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, ScreenLockerActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
