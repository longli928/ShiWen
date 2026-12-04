package app.zengpu.com.utilskit.widget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import app.zengpu.com.utilskit.utils.StringUtils
import com.ShiWen.R

/**
 * 自定义样式 Toast（jadx: app/zengpu/com/utilskit/widget/a/c.java）。
 */
object ToastUtils {

    /** 原 a(Context,String,boolean)：固定短时展示。 */
    @JvmStatic
    fun show(context: Context, text: String?) {
        if (StringUtils.isEmpty(text)) return
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_toast, null as ViewGroup?)
        val textView = view.findViewById<TextView>(R.id.tv_content)
        textView.text = text
        val toast = Toast(context)
        toast.setGravity(Gravity.CENTER, 0, 0)
        textView.alpha = 0.9f
        toast.duration = Toast.LENGTH_SHORT
        toast.view = view
        toast.show()
    }
}
