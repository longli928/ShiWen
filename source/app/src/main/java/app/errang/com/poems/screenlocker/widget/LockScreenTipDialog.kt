package app.errang.com.poems.screenlocker.widget

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import app.errang.com.poems.gateway.LoginEntry

/**
 * 锁屏提示弹窗（v262 重写）。
 *
 * 样式对齐「设置 → 关于 → 问题反馈」弹窗：80% 屏宽、14dip 圆角、同款日夜配色与应用字体，
 * 单行/双行按钮在底部居中；对外 API（`create(message, oneButton)` + `onConfirm` / `onReject`）不变。
 */
class LockScreenTipDialog : DialogFragment() {

    var onConfirm: (() -> Unit)? = null
    var onReject: (() -> Unit)? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        val oneButton = args.getBoolean("oneButton", true)
        val centered = args.getBoolean("center", true)
        val message = args.getString("msg").orEmpty()
        val context = requireContext()
        val density = resources.displayMetrics.density
        val night = LoginEntry.nightBackground(context) == 0xff000000.toInt()
        val bgColor = if (night) 0xff111111.toInt() else 0xffFDFBF8.toInt()
        val textColor = if (night) 0xffb9b9b9.toInt() else 0xff3b3a36.toInt()
        val accentColor = if (night) 0xff8C7A55.toInt() else 0xffA8814D.toInt()

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val rounded = GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = Math.round(14 * density).toFloat()
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded
            val pad = Math.round(16 * density)
            setPadding(pad, pad, pad, pad / 2)
        }

        // 长文案（特别声明）可滚动，高度最多占一屏 45%，短文案自动收缩
        val scroll = MaxHeightScrollView(context, (resources.displayMetrics.heightPixels * 0.45f).toInt())
        scroll.isFillViewport = false
        scroll.addView(contentView(context, message, textColor, centered), ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        if (!oneButton) {
            buttons.addView(buttonView(context, "取消", accentColor) {
                onReject?.invoke()
                dialog.dismiss()
            }, buttonParams())
        }
        buttons.addView(buttonView(context, "明了", accentColor) {
            onConfirm?.invoke()
            dialog.dismiss()
        }, buttonParams())
        root.addView(buttons, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        dialog.setContentView(root)
        dialog.setOnCancelListener { if (!oneButton) onReject?.invoke() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = Math.round(14 * density).toFloat()
            })
            val dm = resources.displayMetrics
            setLayout(
                (dm.widthPixels * 0.8f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return dialog
    }

    /** 高度上限可变的 ScrollView：短文案按内容收缩，超长时滚动。 */
    private class MaxHeightScrollView(context: Context, private val maxHeight: Int) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(
                widthMeasureSpec,
                android.view.View.MeasureSpec.makeMeasureSpec(
                    maxHeight,
                    android.view.View.MeasureSpec.AT_MOST
                )
            )
        }
    }

    private fun contentView(
        context: Context,
        message: String,
        color: Int,
        centered: Boolean
    ): TextView = TextView(context).apply {
        text = message
        typeface = LoginEntry.appFont(context)
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18f)
        gravity = if (centered) Gravity.CENTER else Gravity.START
        val density = context.resources.displayMetrics.density
        setLineSpacing(Math.round(7 * density).toFloat(), 1f)
        setTextIsSelectable(true)
        val pad = Math.round(12 * density)
        setPadding(0, pad, 0, pad)
    }

    private fun buttonView(
        context: Context,
        label: String,
        color: Int,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        typeface = LoginEntry.appFont(context)
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        gravity = Gravity.CENTER
        val pad = Math.round(12 * context.resources.displayMetrics.density)
        setPadding(pad, pad, pad, pad)
        setOnClickListener { onClick() }
    }

    private fun buttonParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        0,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        1f
    )

    companion object {
        /**
         * @param centered 长文案（特别声明、开启成功）传 false 左对齐；开关确认等短文案保持居中。
         */
        fun create(message: String, oneButton: Boolean, centered: Boolean = true) =
            LockScreenTipDialog().apply {
                arguments = Bundle().apply {
                    putString("msg", message)
                    putBoolean("oneButton", oneButton)
                    putBoolean("center", centered)
                }
            }
    }
}
