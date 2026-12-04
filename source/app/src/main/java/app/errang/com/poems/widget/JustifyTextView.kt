package app.errang.com.poems.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.text.Layout
import android.text.StaticLayout
import android.text.method.MovementMethod
import android.util.AttributeSet
import android.view.ContextMenu
import android.widget.TextView

/**
 * 两端对齐文本（jadx 蓝本：app/errang/com/poems/widget/JustifyTextView.java）。
 * 用于竖排/横排详情页的正文行内均分。
 */
class JustifyTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : TextView(context, attrs, defStyleAttr) {

    private var viewWidth = 0
    private var baseline = 0

    override fun getDefaultMovementMethod(): MovementMethod? = null

    override fun onCreateContextMenu(menu: ContextMenu) = Unit

    override fun onDraw(canvas: Canvas) {
        val paint = paint
        paint.color = currentTextColor
        paint.drawableState = drawableState
        viewWidth = measuredWidth
        val text = text.toString()
        baseline = 0
        baseline += textSize.toInt()
        val layout: Layout = layout ?: return
        for (i in 0 until layout.lineCount) {
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i)
            val line = text.substring(start, end)
            val desiredWidth = StaticLayout.getDesiredWidth(text, start, end, paint)
            if (!hasContent(line)) {
                canvas.drawText(line, 0f, baseline.toFloat(), paint)
                setHintTextColor(Color.parseColor("#26CEAD53"))
            } else if (i == layout.lineCount - 1) {
                canvas.drawText(line, 0f, baseline.toFloat(), paint)
            } else {
                drawJustified(canvas, line, desiredWidth)
            }
            baseline += lineHeight
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // 与 SelectableTextView 一致：自绘行距按 getLineHeight()，而 Layout 的行高含
        // 字体留白更大，不收敛高度会在长文末尾留下十几行可下拉的空白。
        val lines = layout?.lineCount ?: return
        val wanted = lines * lineHeight + paddingTop + paddingBottom
        if (wanted <= 0) return
        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            MeasureSpec.AT_MOST -> minOf(wanted, MeasureSpec.getSize(heightMeasureSpec))
            else -> wanted
        }
        setMeasuredDimension(measuredWidth, height)
    }

    private fun drawJustified(canvas: Canvas, text: String, desiredWidth: Float) {
        var line = text
        var x = 0f
        if (line.length > 3 && line[0] == ' ' && line[1] == ' ') {
            canvas.drawText("  ", 0f, baseline.toFloat(), paint)
            x += StaticLayout.getDesiredWidth("  ", paint)
            line = line.substring(3)
        }
        val gap = (viewWidth - desiredWidth) / (line.length - 1)
        for (i in line.indices) {
            val ch = line[i].toString()
            val chWidth = StaticLayout.getDesiredWidth(ch, paint)
            canvas.drawText(ch, x, baseline.toFloat(), paint)
            x += chWidth + gap
        }
    }

    private fun hasContent(str: String): Boolean =
        !(str.isEmpty() || str[str.length - 1] == '\n')
}
