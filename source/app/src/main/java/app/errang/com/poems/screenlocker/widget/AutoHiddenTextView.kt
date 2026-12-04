package app.errang.com.poems.screenlocker.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView

/**
 * 拖拽提示自动隐藏（jadx 蓝本：screenlocker/widget/AutoHiddenTextView.java）。
 * a()→scheduleHide()、b()→cancelHide()；原弱引用 Handler 保留。
 */
class AutoHiddenTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : TextView(context, attrs, defStyleAttr) {

    private var hideHandler: android.os.Handler = HandlerImpl(this)

    /** 原 a.a：what=1 隐藏自己。 */
    private class HandlerImpl(view: AutoHiddenTextView) : android.os.Handler() {
        private val viewRef = java.lang.ref.WeakReference(view)
        override fun handleMessage(msg: android.os.Message) {
            viewRef.get()?.let { target ->
                if (msg.what == 1) target.visibility = GONE
            }
        }
    }

    /** 原 a()：5 秒后自动隐藏。 */
    fun scheduleHide() {
        hideHandler.sendEmptyMessageDelayed(1, 5000L)
    }

    /** 原 b()：取消隐藏。 */
    fun cancelHide() {
        hideHandler.removeMessages(1)
    }
}
