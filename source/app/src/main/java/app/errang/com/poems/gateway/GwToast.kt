package app.errang.com.poems.gateway

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import com.ShiWen.R

/**
 * App 统一 Toast：复用 App 自带 dialog_toast 布局（黑底白字，与「再按一次退出古诗文」
 * 完全同款），文字统一 App 字体，位置统一为距屏幕底部 20% 屏高。
 *
 * gateway 内所有提示一律走本类，不直接 new 裸 Toast。
 */
object GwToast {

    @JvmStatic
    fun show(context: Context, message: String?) {
        show(context, message, Toast.LENGTH_SHORT)
    }

    @JvmStatic
    fun show(context: Context, message: String?, duration: Int) {
        if (message == null || message.isEmpty()) return
        try {
            val view = LayoutInflater.from(context).inflate(R.layout.dialog_toast, null as ViewGroup?)
            val text = view.findViewById<TextView>(R.id.tv_content)
            text.text = message
            text.typeface = LoginEntry.appFont(context)
            text.alpha = 0.9f
            val toast = Toast(context)
            val lift = Math.round(
                context.resources.displayMetrics.heightPixels * 0.20f
            )
            toast.setGravity(Gravity.BOTTOM, 0, lift)
            toast.duration = duration
            toast.view = view
            toast.show()
        } catch (ignored: Throwable) {
            // 布局与预期不符时退回系统样式，保证提示不丢。
            try {
                Toast.makeText(context, message, duration).show()
            } catch (ignoredToo: Throwable) {
            }
        }
    }
}
