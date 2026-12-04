package app.zengpu.com.utilskit.widget.textView

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import android.text.Layout
import android.text.Selection
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.ShiWen.R

/**
 * 可选词/句的正文控件（jadx 蓝本：
 * app/zengpu/com/utilskit/widget/textView/SelectableTextView.java）。
 *
 * 长按 300ms 进入选词，弹出自绘 ActionMenu（默认「全选 / 复制」，可被页面追加「翻译 / 分享」），
 * 选中区间按行绘制高亮块，正文行内两端对齐。
 */
class SelectableTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : EditText(context, attrs, defStyleAttr) {

    /** 原内部类 a：ActionMenu 回调。 */
    interface MenuCallback {
        /** 原 a(ActionMenu)：返回 true 表示自定义菜单已处理。 */
        fun onActionMenu(menu: ActionMenu): Boolean

        /** 原 b(String,String)：菜单项点击，action=菜单文案，selected=选中文本。 */
        fun onAction(action: String, selected: String)
    }

    /** 原内部类 ActionMenu：圆角浮层菜单。 */
    class ActionMenu @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
    ) : LinearLayout(context, attrs, defStyleAttr) {

        private var bgColor = -10066330
        private var textColor = -1
        private var actionItems: List<String>? = null
        private var itemMargin = 25

        init {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, 45)
            setPadding(25, 0, 25, 0)
            orientation = HORIZONTAL
            gravity = android.view.Gravity.CENTER
            setMenuBackground(bgColor)
        }

        private fun createItem(text: String): View {
            val tv = TextView(context)
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT)
            lp.rightMargin = itemMargin
            lp.leftMargin = itemMargin
            tv.layoutParams = lp
            tv.textSize = 14f
            tv.setTextColor(textColor)
            tv.setBackgroundColor(Color.TRANSPARENT)
            tv.gravity = android.view.Gravity.CENTER
            tv.text = text
            tv.tag = text
            return tv
        }

        /** 原 b()：默认菜单「全选 / 复制」。 */
        fun addDefaultItems() {
            addView(createItem("全选"))
            addView(createItem("复制"))
            invalidate()
        }

        /** 原 c()：把 setActionList 设置的菜单项去重后加入。 */
        fun addCustomItems() {
            val list = actionItems ?: return
            val unique = ArrayList<String>()
            for (item in list) if (!unique.contains(item)) unique.add(item)
            for (item in unique) addView(createItem(item))
            invalidate()
        }

        private fun setMenuBackground(color: Int) {
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = 8f
            }
        }

        /** 原 a(List<String>)：设置菜单项。 */
        fun setActionList(list: List<String>?) {
            actionItems = list
        }

        /** 原 setActionMenuBgColor(int)。 */
        fun setActionMenuBgColor(color: Int) {
            bgColor = color
            setMenuBackground(bgColor)
        }

        /** 原 setMenuItemTextColor(int)。 */
        fun setMenuItemTextColor(color: Int) {
            textColor = color
        }
    }

    private val contextRef: Context = context

    private var highlightColor = 1627384635

    private var downX = 0f
    private var downY = 0f
    private var longPressing = false
    private var vibrated = false
    private var justify = true
    private var forbiddenMenu = false
    private var contentWidth = 0
    private var swallowClick = false

    private var vibrator: Vibrator? = null
    private var clickListener: View.OnClickListener? = null
    private var menuCallback: MenuCallback? = null

    /**
     * v209：单指长按由 Handler 计时触发（原实现只在 ACTION_MOVE 且已过 300ms 时判定，
     * 手指不动就没有 MOVE，单指永远触发不了；双指会产生 MOVE 所以看起来“双指才行”）。
     */
    private val pressHandler = Handler(Looper.getMainLooper())
    private val longPressRunnable = Runnable { startLongPress() }

    private val selectionMenuCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            val target = menu ?: return true
            customLabels().forEachIndexed { index, label ->
                target.add(Menu.NONE, MENU_ACTION_BASE + index, MENU_ACTION_BASE + index, label)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            }
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean = false

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            val label = item?.title?.toString() ?: return false
            menuCallback?.onAction(label, selectedText())
            mode?.finish()
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            postInvalidate()
        }
    }

    /** 原生选择菜单只保留业务扩展项（「全选/复制」用系统自带的）。 */
    private fun customLabels(): List<String> {
        val menu = ActionMenu(contextRef)
        if (!(menuCallback?.onActionMenu(menu) ?: false)) menu.addDefaultItems()
        menu.addCustomItems()
        val labels = ArrayList<String>()
        for (i in 0 until menu.childCount) {
            val tag = menu.getChildAt(i).tag as? String ?: continue
            if (tag == "全选" || tag == "复制") continue
            labels.add(tag)
        }
        return labels
    }

    private fun selectedText(): String {
        val start = selectionStart
        val end = selectionEnd
        if (start < 0 || end <= start) return ""
        return text.toString().substring(start, end)
    }

    /** 长按触发：选中按下位置的一个字，并进入系统选区模式（抬手后出原生摇杆与菜单）。 */
    private fun startLongPress() {
        if (forbiddenMenu) return
        val lay = layout ?: return
        if (longPressing) return
        val len = text.length
        if (len == 0) return
        val line = lay.getLineForVertical(scrollY + downY.toInt())
        var start = lay.getOffsetForHorizontal(line, downX)
        if (start >= len) start = len - 1
        var end = start + 1
        if (end > len) {
            end = len
            start = len - 1
        }
        if (end <= start) return
        longPressing = true
        if (!vibrated) {
            vibrator?.vibrate(30L)
            vibrated = true
        }
        requestFocus()
        // 先选区再 performLongClick：hasSelection() 为真时系统保留该选区并直接进入拖动选字，
        // 抬手后 startSelectionActionModeAsync 会显示原生左右摇杆和系统菜单。
        Selection.setSelection(editableText, start, end)
        invalidate()
        performLongClick()
    }

    init {
        val styled = context.obtainStyledAttributes(
            attrs,
            intArrayOf(R.attr.textJustify, R.attr.forbiddenActionMenu, R.attr.textHeightColor)
        )
        justify = styled.getBoolean(0, true)
        forbiddenMenu = styled.getBoolean(1, false)
        highlightColor = styled.getColor(2, 1627384635)
        styled.recycle()
        initView()
    }

    private fun initView() {
        vibrator = contextRef.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (justify) gravity = android.view.Gravity.TOP
        setTextIsSelectable(true)
        isCursorVisible = false
        // v209：长按由自带 Handler 计时；关掉系统长按与输入法，避免重复触发/弹键盘。
        isLongClickable = false
        showSoftInputOnFocus = false
        // 自绘正文按 Layout 基线排布，关掉字体上下留白后 Layout 行高与之一致，
        // 系统选字摇杆/高亮才不会随行数越多偏移越大。
        if (justify) includeFontPadding = false
        setCustomSelectionActionModeCallback(selectionMenuCallback)
        setTextHighlightColor(highlightColor)
    }

    /** 原 a(Canvas)：逐行绘制（两端对齐）。 */
    private fun drawContent(canvas: Canvas) {
        val paint: TextPaint = paint
        paint.color = currentTextColor
        paint.drawableState = drawableState
        val content = text.toString()
        val layout: Layout = layout ?: return
        // 用 Layout 的真实基线绘制，和测量/系统选区坐标保持一致（原先按 lineHeight 累加会偏移）。
        for (i in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(i)
            val lineEnd = layout.getLineEnd(i)
            val line = content.substring(lineStart, lineEnd)
            val desiredWidth = StaticLayout.getDesiredWidth(content, lineStart, lineEnd, paint)
            val baseline = paddingTop + layout.getLineBaseline(i)
            if (!hasContent(line) || i == layout.lineCount - 1) {
                canvas.drawText(line, paddingLeft.toFloat(), baseline.toFloat(), paint)
            } else {
                drawJustifiedLine(canvas, line, desiredWidth, baseline)
            }
        }
    }

    private fun drawJustifiedLine(canvas: Canvas, text: String, desiredWidth: Float, y: Int) {
        var line = text
        var x = paddingLeft.toFloat()
        if (line.length > 3 && line[0] == ' ' && line[1] == ' ') {
            canvas.drawText("  ", x, y.toFloat(), paint)
            x += StaticLayout.getDesiredWidth("  ", paint)
            line = line.substring(3)
        }
        if (!containsEnglish(line)) {
            val gap = (contentWidth - desiredWidth) / (line.length - 1)
            for (i in line.indices) {
                val ch = line[i].toString()
                val chWidth = StaticLayout.getDesiredWidth(ch, paint)
                canvas.drawText(ch, x, y.toFloat(), paint)
                x += chWidth + gap
            }
            return
        }
        val parts = line.split(" ")
        var gap = contentWidth - desiredWidth
        if (parts.size > 1) gap = (contentWidth - desiredWidth) / (parts.size - 1)
        for (i in parts.indices) {
            val part = parts[i] + " "
            if (parts.size == 1 || (containsChinese(part) && i < parts.size - 1)) {
                val charGap = if (part.length > 1) gap / (part.length - 1) else gap
                for (j in part.indices) {
                    val ch = part[j].toString()
                    val chWidth = StaticLayout.getDesiredWidth(ch, paint)
                    canvas.drawText(ch, x, y.toFloat(), paint)
                    x += chWidth + charGap
                }
            } else {
                val partWidth = StaticLayout.getDesiredWidth(part, paint)
                canvas.drawText(part, x, y.toFloat(), paint)
                x += partWidth + gap
            }
        }
    }

    /** 原 b(int,int)：某行某偏移的 x 坐标。 */
    private fun offsetX(line: Int, offset: Int): Float {
        val content = text.toString()
        val layout: Layout = layout ?: return paddingLeft.toFloat()
        val lineStart = layout.getLineStart(line)
        val lineEnd = layout.getLineEnd(line)
        return if (content.substring(lineStart, lineEnd) == "\n" || lineStart == offset) {
            paddingLeft.toFloat()
        } else if (offset != lineEnd - 1) {
            val lineText = content.substring(lineStart, lineEnd)
            ((contentWidth - StaticLayout.getDesiredWidth(content, lineStart, lineEnd, paint)) /
                (lineText.length - 1) * (offset - lineStart)) +
                StaticLayout.getDesiredWidth(content.substring(lineStart, offset), paint) +
                paddingLeft
        } else {
            contentWidth + paddingLeft.toFloat()
        }
    }

    /**
     * 原 b(Canvas)：绘制选区高亮块。
     *
     * v209：选区改由系统维护（selectionStart/selectionEnd），纵向用 Layout 的真实行边界，
     * 横向仍用自绘两端对齐的坐标，保证高亮与文字、摇杆位置一致。
     */
    private fun drawSelection(canvas: Canvas) {
        val lay = layout ?: return
        val start = selectionStart
        val end = selectionEnd
        if (start < 0 || end <= start) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = highlightColor
            alpha = 60
        }
        val left = paddingLeft.toFloat()
        val right = left + contentWidth
        val top = paddingTop.toFloat()
        val startLine = lay.getLineForOffset(start)
        val endLine = lay.getLineForOffset(end)
        val startX = offsetX(startLine, start)
        val endX = offsetX(endLine, end)
        if (startLine == endLine) {
            canvas.drawRect(
                Math.min(startX, endX), top + lay.getLineTop(startLine),
                Math.max(startX, endX), top + lay.getLineBottom(startLine), paint
            )
            return
        }
        canvas.drawRect(
            startX, top + lay.getLineTop(startLine),
            right, top + lay.getLineBottom(startLine), paint
        )
        for (line in startLine + 1 until endLine) {
            canvas.drawRect(
                left, top + lay.getLineTop(line),
                right, top + lay.getLineBottom(line), paint
            )
        }
        canvas.drawRect(
            left, top + lay.getLineTop(endLine),
            endX, top + lay.getLineBottom(endLine), paint
        )
    }

    private fun hasContent(str: String): Boolean =
        !(str.isEmpty() || str[str.length - 1] == '\n')

    private fun containsEnglish(str: String): Boolean = Regex(".*[a-zA-Z]+.*").matches(str)

    private fun containsChinese(str: String): Boolean = Regex(".*[\\u4e00-\\u9fa5]+.*").matches(str)

    override fun getDefaultEditable(): Boolean = false

    override fun performClick(): Boolean {
        // 长按抬手后系统会向 View 补一次 performClick，这里吞掉，避免误触翻页/呼出工具栏。
        if (swallowClick) {
            swallowClick = false
            return true
        }
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        if (!justify) {
            super.onDraw(canvas)
            return
        }
        contentWidth = measuredWidth - paddingLeft - paddingRight
        drawContent(canvas)
        drawSelection(canvas)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        // 自绘正文按 Layout 逐行排布，而 TextView 的默认高度可能含额外留白；
        // 把高度收敛到实际绘制高度，避免章尾多出可下拉的空白。
        if (!justify) return
        val lines = layout?.lineCount ?: return
        if (lines <= 0) return
        val wanted = (layout?.getLineBottom(lines - 1) ?: 0) + paddingTop + paddingBottom
        if (wanted <= 0) return
        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            MeasureSpec.AT_MOST -> minOf(wanted, MeasureSpec.getSize(heightMeasureSpec))
            else -> wanted
        }
        setMeasuredDimension(measuredWidth, height)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (layout == null) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                longPressing = false
                vibrated = false
                swallowClick = false
                // 先交给系统：记录触点（原生选词/摇杆坐标都依赖这次 ACTION_DOWN）。
                super.onTouchEvent(event)
                pressHandler.removeCallbacks(longPressRunnable)
                pressHandler.postDelayed(longPressRunnable, LONG_PRESS_TIMEOUT)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (longPressing) {
                    // 已进入系统选字拖动：交给系统拉伸选区并维护摇杆。
                    super.onTouchEvent(event)
                    return true
                }
                val slop = ViewConfiguration.get(contextRef).scaledTouchSlop
                if (Math.abs(event.x - downX) > slop || Math.abs(event.y - downY) > slop) {
                    pressHandler.removeCallbacks(longPressRunnable)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                pressHandler.removeCallbacks(longPressRunnable)
                if (longPressing) {
                    // 抬手后由系统启动选区 ActionMode（原生左右摇杆 + 系统菜单）。
                    swallowClick = true
                    super.onTouchEvent(event)
                    longPressing = false
                    invalidate()
                } else if (event.eventTime - event.downTime < LONG_PRESS_TIMEOUT) {
                    swallowClick = true
                    super.onTouchEvent(event)
                    clickListener?.onClick(this)
                } else {
                    super.onTouchEvent(event)
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressHandler.removeCallbacks(longPressRunnable)
                if (longPressing) {
                    super.onTouchEvent(event)
                    longPressing = false
                    invalidate()
                }
                return true
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        pressHandler.removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }

    /** 原 setCustomActionMenuCallBack(a)。 */
    fun setCustomActionMenuCallBack(callback: MenuCallback?) {
        menuCallback = callback
    }

    /** 原 setForbiddenActionMenu(boolean)。 */
    fun setForbiddenActionMenu(forbidden: Boolean) {
        forbiddenMenu = forbidden
    }

    override fun setOnClickListener(listener: View.OnClickListener?) {
        super.setOnClickListener(listener)
        if (listener != null) clickListener = listener
    }

    /** 原 setTextHighlightColor(int)。 */
    fun setTextHighlightColor(color: Int) {
        highlightColor = color
        setHighlightColor(Color.parseColor("#40" + String.format("%08X", color).substring(2)))
    }

    /** 原 setTextJustify(boolean)。 */
    fun setTextJustify(value: Boolean) {
        justify = value
    }

    /** 原 a(Context,float)：dp→px。 */
    fun dpToPx(context: Context, dp: Float): Int =
        (dp * context.resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        /** 单指长按判定时长（与蓝本一致）。 */
        private const val LONG_PRESS_TIMEOUT = 300L

        /** 注入系统选区菜单的业务项 id 起始值。 */
        private const val MENU_ACTION_BASE = 1000

        /** 原 a(Context,String)：复制到剪贴板。 */
        @JvmStatic
        fun copyToClipboard(context: Context, text: String) {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            manager?.text = text.trim()
        }
    }
}
