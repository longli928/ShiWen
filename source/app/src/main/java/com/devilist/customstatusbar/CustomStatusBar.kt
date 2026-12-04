package com.devilist.customstatusbar

import android.app.Activity
import android.content.Context
import android.util.AttributeSet
import android.view.View

/**
 * 自定义状态栏（vendor：com.devilist.customstatusbar.CustomStatusBar，jadx 混淆库）。
 *
 * 【M1 骨架桩】原版仅在 SDK<=19 路径使用（BaseActivity 低版本自绘状态栏，
 * 本体是 View 子类），现代 Android 16 设备不走该路径。
 * M7 vendor 里程碑按蓝本 Kotlin 重写充实。
 */
class CustomStatusBar(
    @Suppress("unused") private val activity: Activity,
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    fun setLightMode() {
        // M7: 浅色模式（深色图标）
    }

    fun setDarkMode() {
        // M7: 深色模式
    }

    /** 原混淆 a()：重挂状态栏视图。 */
    fun reattach() {
        // M7
    }

    /** 原混淆 b()：卸载状态栏视图。 */
    fun detach() {
        // M7
    }
}
