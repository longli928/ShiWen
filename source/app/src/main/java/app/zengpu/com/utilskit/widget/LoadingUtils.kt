package app.zengpu.com.utilskit.widget

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Window
import android.view.WindowManager
import android.widget.TextView
import com.ShiWen.R
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 全局加载对话框（jadx 蓝本：app/zengpu/com/utilskit/widget/a/a.java + b.java）。
 * 单例复用，避免连续操作时窗口泄漏。
 */
object LoadingUtils {

    private var dialog: ProgressDialog? = null

    /** 原 b.a(Context)。 */
    @JvmStatic
    fun show(context: Context) {
        val current = dialog
        if (current != null && current.context !== context) {
            AppLog.d("dialog", "there is a leaked window here,orign context: ${current.context} now: $context")
            dismiss()
        }
        val target = dialog ?: ProgressDialog(context).also { dialog = it }
        target.setCancelable(false)
        if (!target.isShowing) target.show()
    }

    /** 原 b.a()。 */
    @JvmStatic
    fun dismiss() {
        val current = dialog ?: return
        if (current.isShowing) {
            try {
                current.dismiss()
            } catch (ignored: Exception) {
            }
        }
        dialog = null
    }

    /** 原 a.java：全屏透明加载框。 */
    class ProgressDialog(context: Context) : Dialog(context, 0) {
        private var message: String? = null
        private var textView: TextView? = null

        init {
            window?.let { window ->
                val attributes: WindowManager.LayoutParams = window.attributes
                attributes.width = WindowManager.LayoutParams.MATCH_PARENT
                attributes.height = WindowManager.LayoutParams.MATCH_PARENT
                window.attributes = attributes
                window.setBackgroundDrawable(ColorDrawable(Color.parseColor("#00000000")))
            }
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.dialog_progress)
            textView = findViewById(R.id.easy_progress_dialog_message)
            applyMessage()
        }

        private fun applyMessage() {
            val tv = textView ?: return
            val msg = message ?: return
            if (TextUtils.isEmpty(msg)) return
            tv.visibility = TextView.VISIBLE
            tv.text = msg
        }
    }
}
