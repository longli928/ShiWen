package app.zengpu.com.utilskit.utils

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.Window
import android.view.WindowManager
import java.lang.reflect.Field

/**
 * 系统栏（状态栏）适配工具（jadx: app/zengpu/com/utilskit/utils/f.java）。
 *
 * 原版覆盖三条路径：MIUI setExtraFlags、MEIZU meizuFlags 反射、
 * 标准 6.0 SystemUiVisibility；全部直译保行为。
 */
@Suppress("DEPRECATION")
object SystemBarHelper {

    /** 原 f.a(Activity)：沉浸状态栏，返回命中路径（1=MIUI,2=MEIZU,3=标准,0=未处理）。 */
    @JvmStatic
    fun applyImmersive(activity: Activity): Int {
        if (Build.VERSION.SDK_INT >= 19) {
            if (setMiuiDarkStatusBar(activity.window, true)) return 1
            if (setMeizuDarkStatusBar(activity.window, true)) return 2
            if (Build.VERSION.SDK_INT >= 23) {
                activity.window.decorView.systemUiVisibility = 9216
                return 3
            }
            if (Build.VERSION.SDK_INT >= 21) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            }
        }
        return 0
    }

    /** 状态栏高度：优先 resources 标识（Android 11+ 内部 R 反射已不可用），再退回内部反射与 24dp。 */
    @JvmStatic
    fun getStatusBarHeight(context: Context): Int {
        try {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId != 0) return context.resources.getDimensionPixelSize(resId)
        } catch (_: Exception) {
        }
        val reflected = try {
            val field = Class.forName("com.android.internal.R\$dimen").getField("status_bar_height")
            val resId = field.get(null) as Int
            context.resources.getDimensionPixelSize(resId)
        } catch (e: Exception) {
            0
        }
        if (reflected > 0) return reflected
        return Math.round(24 * context.resources.displayMetrics.density)
    }

    /** 原 f.a(Window,boolean)：MEIZU 深色状态栏图标反射。 */
    @JvmStatic
    fun setMeizuDarkStatusBar(window: Window?, darkIcon: Boolean): Boolean {
        if (window != null) {
            try {
                val attrs = window.attributes
                val flagField: Field = WindowManager.LayoutParams::class.java.getDeclaredField("MEIZU_FLAG_DARK_STATUS_BAR_ICON")
                val flagsField: Field = WindowManager.LayoutParams::class.java.getDeclaredField("meizuFlags")
                flagField.isAccessible = true
                flagsField.isAccessible = true
                val flag = flagField.getInt(null)
                val cur = flagsField.getInt(attrs)
                flagsField.setInt(attrs, if (darkIcon) cur or flag else cur and flag.inv())
                window.attributes = attrs
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    /** 原 f.b(Window,boolean)：MIUI setExtraFlags 深色状态栏。 */
    @JvmStatic
    fun setMiuiDarkStatusBar(window: Window?, darkIcon: Boolean): Boolean {
        if (window != null) {
            try {
                val miuiCls = Class.forName("android.view.MiuiWindowManager\$LayoutParams")
                val flag = miuiCls.getField("EXTRA_FLAG_STATUS_BAR_DARK_MODE").getInt(miuiCls)
                window.javaClass.getMethod("setExtraFlags", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .invoke(window, if (darkIcon) flag else 0, flag)
                try {
                    if (Build.VERSION.SDK_INT >= 23) {
                        if (darkIcon) {
                            window.decorView.systemUiVisibility = 9216
                            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
                        } else {
                            window.decorView.systemUiVisibility = 0
                        }
                    }
                } catch (_: Exception) {
                }
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }
}
