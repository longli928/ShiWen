package app.zengpu.com.utilskit.widget.textView

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Vibrator
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.util.Log
import android.util.SparseArray
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import app.zengpu.com.utilskit.utils.SystemBarHelper
import com.ShiWen.R
import java.util.regex.Pattern
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 竖排正文 TextView（jadx 蓝本：app/zengpu/com/utilskit/widget/textView/VerticalTextView.java）。
 *
 * 自绘竖排文字：按列从右往左（或从左往右）排布，支持行距/字距、下划线、长按选字、
 * 自定义操作菜单（全选/复制/翻译）以及行内行高亮。
 *
 * 混淆成员「原名 → 新名」对照：
 * - 字段 b/c → 常量 LONG_PRESS_MILLIS / TOUCH_SLOP；d → contextRef；e/f → screenWidth/screenHeight；
 *   g → textLeftToRight；h → lineSpacingExtra；i → charSpacingExtra；j → underLineText；
 *   k → underLineColor；l → underLineWidth；m → underlineOffset；n → showActionMenu；
 *   o → textHeightLightColor；p → roughSize；q → linePositions；r → lineRanges；s → maxTextLine；
 *   t → statusBarHeight；u → menuHeight；v → selectedText；w/x/y → downX/downY/downRawY；
 *   z → longPressing；A → redrawSelection；B → vibrated；C → redrawAfterMenu；
 *   D/E/F/G → selectionStartLine/selectionEndLine/selectionStartY/selectionEndY；
 *   H → vibrator；I → popupWindow；J → actionMenu；K → clickListener；L → menuCallback；M → menuItemClickListener
 * - 方法 a(String, Paint) → charHeight(...)；a(float,int,float,boolean) → indexAtY(...)；
 *   a(float,int,float,boolean,boolean) → lineTopAtY(...)；a(float,boolean) → lineAtX(...)；
 *   a(int,int) → menuTop(...)；a(Context) → statusBarHeight 初始化（改用 SystemBarHelper）；
 *   a(String) → leadingSpaces(...)；a() → initView()；a(float,float,int,int,float,boolean) → computeSelectedText(...)；
 *   a(int, ActionMenu) → showMenuAt(...)；a(Context, String) → copyToClipboard(...)；
 *   a(Canvas,float,float,boolean) → drawVerticalText(...)；
 *   a(Canvas,int,int,float,float,float,float,boolean) → drawSelection(...)；
 *   a(Canvas,boolean,float,float) → drawUnderline(...)；
 *   a(int,float,float) → measureRoughSize(...)；b() → buildMenu()；b(String) → isPunctuationTail(...)；
 *   c() → dismissMenu()；c(String) → isPunctuationHead(...)；d() → resetSelection()；
 *   d(String) → isVerticalPunctuation(...)；d(boolean) → textBounds(...)；getTextPaint() → obtainTextPaint()；
 *   a(Context,float) → dpToPx(...)；
 *   Builder：a(float)→setLineSpacingExtraDp；a(int)→setUnderLineColor；a(boolean)→setTextLeftToRight；
 *   b(float)→setCharSpacingExtraDp；b(int)→setTextHeightLightColor；b(boolean)→setUnderLine；
 *   c(float)→setUnderLineWidth；c(boolean)→setShowActionMenu；d(float)→setUnderLineOffsetDp
 * - 内部类 ActionMenu（原 ActionMenu）：a() → initMenu()；a(String) → createItem(...)；
 *   b() → addDefaultItems()；c() → addCustomItems()；a(List) → setActionList(...)；
 *   a(int) → setActionMenuBgColor(...)；b(int) → setMenuItemTextColor(...)
 * - 接口 a → MenuCallback（a(ActionMenu) → onActionMenu(menu)；c(String,String) → onAction(action, selected)）
 *
 * 注：原实现里 `C`（redrawAfterMenu）从未被置 true，此处保留该状态位以保持绘制条件一致。
 */
class VerticalTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : TextView(context, attrs, defStyleAttr) {

    /** 原接口 a：自定义操作菜单回调。 */
    interface MenuCallback {
        /** 原 a(ActionMenu)：返回 true 表示自行处理菜单项，false 则追加默认的「全选/复制」。 */
        fun onActionMenu(menu: ActionMenu): Boolean

        /** 原 c(String, String)：非「全选/复制」菜单项的回调。 */
        fun onAction(action: String, selected: String)
    }

    private val contextRef: Context = context
    private var screenWidth: Int = 0
    private var screenHeight: Int = 0
    private var textLeftToRight: Boolean = false
    private var lineSpacingExtra: Float = 0f
    private var charSpacingExtra: Float = 0f
    private var underLineText: Boolean = false
    private var underLineColor: Int = 0
    private var underLineWidth: Float = 0f
    private var underlineOffset: Float = 0f
    private var showActionMenu: Boolean = false
    private var textHeightLightColor: Int = 0

    /** 原 p：粗测的文案宽高 [宽, 高]。 */
    private var roughSize: IntArray = intArrayOf(0, 0)

    /** 原 q：每列（1 基）的 [列起始 x, 列末尾 baseline y]。 */
    private var linePositions: SparseArray<FloatArray> = SparseArray()

    /** 原 r：每列（1 基）的字符区间 [start, end)。 */
    private var lineRanges: SparseArray<IntArray> = SparseArray()

    /** 原 s：总列数。 */
    private var maxTextLine: Int = 0
    private var statusBarHeight: Int = 0
    private var menuHeight: Int = 0
    private var selectedText: String = ""
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var downRawY: Float = 0f
    private var longPressing: Boolean = false
    private var redrawSelection: Boolean = false
    private var vibrated: Boolean = false
    private var redrawAfterMenu: Boolean = false
    private var selectionStartLine: Int = 0
    private var selectionEndLine: Int = 0
    private var selectionStartY: Float = 0f
    private var selectionEndY: Float = 0f
    private var vibrator: Vibrator? = null
    private var popupWindow: PopupWindow? = null
    private var actionMenu: ActionMenu? = null
    private var clickListener: View.OnClickListener? = null
    private var menuCallback: MenuCallback? = null

    init {
        val typedArray = context.obtainStyledAttributes(attrs, ATTRS)
        lineSpacingExtra = typedArray.getDimension(0, 6f)
        charSpacingExtra = typedArray.getDimension(1, 6f)
        textLeftToRight = typedArray.getBoolean(2, false)
        underLineText = typedArray.getBoolean(3, false)
        underLineColor = typedArray.getColor(4, -65536)
        underLineWidth = typedArray.getFloat(5, 1.5f)
        underlineOffset = typedArray.getDimension(6, 3f)
        textHeightLightColor = typedArray.getColor(7, 1627384635)
        showActionMenu = typedArray.getBoolean(8, false)
        typedArray.recycle()
        lineSpacingExtra = max(6f, lineSpacingExtra)
        charSpacingExtra = max(6f, charSpacingExtra)
        if (underLineText) {
            underLineWidth = abs(underLineWidth)
            underlineOffset = min(abs(underlineOffset), abs(lineSpacingExtra) / 2f)
        }
        initView()
    }

    /** 原 a()：初始化屏幕尺寸、选择状态、状态栏高度与菜单高度。 */
    @Suppress("DEPRECATION")
    private fun initView() {
        val windowManager = contextRef.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height
        setTextIsSelectable(false)
        linePositions = SparseArray()
        lineRanges = SparseArray()
        roughSize = intArrayOf(0, 0)
        statusBarHeight = SystemBarHelper.getStatusBarHeight(contextRef)
        menuHeight = dpToPx(contextRef, 45f)
        vibrator = contextRef.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun content(): String = text?.toString() ?: ""

    /** 原 getTextPaint()：正文画笔（颜色取当前文字色）。 */
    private fun obtainTextPaint(): TextPaint {
        val textPaint = paint
        textPaint.color = currentTextColor
        return textPaint
    }

    /** 原 a(String, Paint)：单字高度。 */
    private fun charHeight(str: String, paint: Paint): Float {
        val rect = Rect()
        paint.getTextBounds(str, 0, 1, rect)
        return rect.height().toFloat()
    }

    /**
     * 原 a(float, int, float, boolean)：给定列内 y 坐标对应的字符下标。
     */
    private fun indexAtY(y: Float, line: Int, spacing: Float, leftToRight: Boolean): Int {
        val bounds = textBounds(leftToRight)
        val range = lineRanges.get(line) ?: return bounds[1]
        val textPaint = obtainTextPaint()
        var result = range[1]
        var currentY = bounds[1].toFloat()
        if (y < bounds[1].toFloat()) {
            return range[0]
        }
        if (y > (height - bounds[3]).toFloat()) {
            return range[1]
        }
        var index = range[0]
        while (true) {
            if (index >= range[1]) {
                break
            }
            val ch = content()[index].toString()
            currentY = if (ch == "\n") {
                bounds[1].toFloat()
            } else {
                currentY + (if (isPunctuationTail(ch)) charHeight(ch, textPaint) * 1.4f else textSize) + spacing
            }
            if (currentY >= y) {
                result = index
                break
            }
            index++
        }
        return result
    }

    /**
     * 原 a(float, int, float, boolean, boolean)：给定列内 y 坐标对应的列顶/列底 y。
     * （原参数 z 未参与计算，保留以保持签名一致。）
     */
    @Suppress("UNUSED_PARAMETER")
    private fun lineTopAtY(
        y: Float,
        line: Int,
        spacing: Float,
        top: Boolean,
        leftToRight: Boolean
    ): Int {
        val bounds = textBounds(leftToRight)
        val range = lineRanges.get(line) ?: return bounds[1]
        val textPaint = obtainTextPaint()
        var result = bounds[1]
        var currentY = bounds[1].toFloat()
        if (y < bounds[1].toFloat()) {
            return bounds[1]
        }
        if (y > (height - bounds[3]).toFloat()) {
            return height - bounds[3]
        }
        for (index in range[0] until range[1]) {
            val ch = content()[index].toString()
            if (ch == "\n") {
                currentY = bounds[1].toFloat()
            } else {
                val add = if (isPunctuationTail(ch)) charHeight(ch, textPaint) * 1.4f else textSize
                currentY += add + spacing
            }
            if (currentY <= y) {
                result = currentY.toInt()
            }
            if (currentY > y) {
                break
            }
        }
        return max(result, bounds[1])
    }

    /** 原 a(float, boolean)：x 坐标对应的列号（1 基，越界收敛到 [1, maxTextLine]）。 */
    private fun lineAtX(x: Float, leftToRight: Boolean): Int {
        val bounds = textBounds(leftToRight)
        val columnWidth = textSize + lineSpacingExtra
        var line: Int
        if (leftToRight) {
            line = if (x < (width - bounds[2]).toFloat()) {
                ceil(((x - bounds[0]) / columnWidth)).toInt()
            } else {
                maxTextLine
            }
        } else {
            line = if (x > bounds[0].toFloat()) {
                ceil((((width - x) - bounds[2]) / columnWidth)).toInt()
            } else {
                maxTextLine
            }
        }
        if (line <= 0) {
            line = 1
        } else if (line > maxTextLine) {
            line = maxTextLine
        }
        return line
    }

    /** 原 a(int, int)：菜单弹出的 y 坐标。 */
    private fun menuTop(startY: Int, endY: Int): Int {
        var top = startY
        var bottom = endY
        if (top > bottom) {
            val temp = top
            top = bottom
            bottom = temp
        }
        return when {
            top >= (menuHeight * 3) / 2 + statusBarHeight -> top - (menuHeight * 3) / 2
            bottom <= screenHeight - (menuHeight * 3) / 2 -> menuHeight / 2 + bottom
            else -> screenHeight / 2 - menuHeight / 2
        }
    }

    /** 原 a(String)：行首空格缩进数量（4 个半角/3 个全角等，最多 4）。 */
    private fun leadingSpaces(str: String): Int {
        if (str.startsWith("    ")) {
            return 4
        }
        if (str.startsWith("\u3000\u3000\u3000") || str.startsWith("   ")) {
            return 3
        }
        if (str.startsWith("\u3000\u3000") || str.startsWith("  ")) {
            return 2
        }
        return if (str.startsWith("\u3000") || str.startsWith(" ")) 1 else 0
    }

    /**
     * 原 a(float, float, int, int, float, boolean)：根据起止点计算选中文字。
     */
    private fun computeSelectedText(
        startY: Float,
        endY: Float,
        startLine: Int,
        endLine: Int,
        spacing: Float,
        leftToRight: Boolean
    ) {
        val start = indexAtY(startY, startLine, spacing, leftToRight)
        val end = indexAtY(endY, endLine, spacing, leftToRight)
        var result = ""
        if (start != end) {
            val text = content()
            if (!TextUtils.isEmpty(text)) {
                result = text.substring(min(start, end), max(start, end))
            }
        }
        selectedText = result
        Log.d(TAG, "mSelectedText  $result")
    }

    /** 原 a(int, ActionMenu)：在指定 y 处显示操作菜单。 */
    private fun showMenuAt(y: Int, menu: ActionMenu?) {
        val target = menu ?: return
        popupWindow = PopupWindow(target, ViewGroup.LayoutParams.WRAP_CONTENT, menuHeight, true)
        popupWindow?.isFocusable = true
        popupWindow?.isOutsideTouchable = false
        popupWindow?.setBackgroundDrawable(ColorDrawable(0))
        popupWindow?.showAtLocation(this, Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, y)
        popupWindow?.setOnDismissListener { resetSelection() }
    }

    /** 原 a(Canvas, float, float, boolean)：竖排逐字绘制，并记录每列位置/区间。 */
    private fun drawVerticalText(
        canvas: Canvas,
        lineSpacing: Float,
        charSpacing: Float,
        leftToRight: Boolean
    ) {
        val textPaint = obtainTextPaint()
        val content = content()
        val length = content.length
        if (length == 0) {
            return
        }
        maxTextLine = 1
        linePositions.clear()
        lineRanges.clear()
        val bounds = textBounds(leftToRight)
        var columnX = if (leftToRight) {
            bounds[0].toFloat()
        } else {
            (width - bounds[2] - textSize).toFloat()
        }
        var baselineY = bounds[1] + textSize
        var lineStart = 0
        var index = 0
        while (index < length) {
            val ch = content[index].toString()
            val isNewline = ch == "\n"
            val wrap = baselineY > (height - bounds[3]).toFloat() &&
                (!isPunctuationTail(ch) || (isPunctuationTail(ch) &&
                    charHeight(ch, textPaint) + baselineY > (height - bounds[3]).toFloat() + textSize))
            if (isNewline || wrap) {
                linePositions.put(maxTextLine, floatArrayOf(columnX, baselineY))
                lineRanges.put(maxTextLine, intArrayOf(lineStart, index))
                columnX = if (leftToRight) {
                    columnX + textSize + lineSpacing
                } else {
                    (columnX - textSize) - lineSpacing
                }
                baselineY = bounds[1] + textSize
                maxTextLine++
            }
            if (baselineY == bounds[1] + textSize) {
                lineStart = index
            }
            if (!isNewline) {
                if (isPunctuationTail(ch)) {
                    val drawX = if (!leftToRight || isVerticalPunctuation(ch)) {
                        columnX
                    } else {
                        (textSize / 2f) + columnX
                    }
                    val drawY = if (isPunctuationHead(ch)) {
                        baselineY - (textSize - (charHeight(ch, textPaint) * 1.4f))
                    } else {
                        baselineY
                    }
                    canvas.drawText(ch, drawX, drawY, textPaint)
                    baselineY += charHeight(ch, textPaint) * 1.4f + charSpacing
                } else {
                    canvas.drawText(ch, columnX, baselineY, textPaint)
                    baselineY += textSize + charSpacing
                }
            }
            if (index == length - 1) {
                linePositions.put(maxTextLine, floatArrayOf(columnX, baselineY))
                lineRanges.put(maxTextLine, intArrayOf(lineStart, length))
            }
            index++
        }
        Log.d(TAG, "mMaxTextLine is : $maxTextLine")
    }

    /** 原 a(Canvas, int, int, float, float, float, float, boolean)：绘制选字高亮路径。 */
    private fun drawSelection(
        canvas: Canvas,
        startLine: Int,
        endLine: Int,
        startY: Float,
        endY: Float,
        lineSpacing: Float,
        charSpacing: Float,
        leftToRight: Boolean
    ) {
        if (startLine == endLine && Math.abs(endY - startY) == 0f) {
            return
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL
        paint.color = textHeightLightColor
        paint.alpha = 60
        val bounds = textBounds(leftToRight)
        val minLine: Int
        val maxLine: Int
        val minY: Float
        val maxY: Float
        if (startLine > endLine) {
            minLine = endLine
            maxLine = startLine
            minY = endY
            maxY = startY
        } else {
            minLine = startLine
            maxLine = endLine
            minY = startY
            maxY = endY
        }
        val columnWidth = (textSize + lineSpacing).toInt()
        val lineTop = lineTopAtY(minY, minLine, charSpacing, true, leftToRight).toFloat()
        val lineBottom = lineTopAtY(maxY, maxLine, charSpacing, false, leftToRight).toFloat()
        val path = Path()
        val firstX: Float
        if (leftToRight) {
            val baseX = (bounds[0] - (lineSpacing / 2f)).toInt()
            firstX = ((minLine - 1) * columnWidth + baseX).toFloat()
            path.moveTo(firstX, lineTop)
            val innerLeft = (minLine * columnWidth + baseX).toFloat()
            path.lineTo(innerLeft, lineTop)
            path.lineTo(innerLeft, bounds[1].toFloat())
            val innerRight = (maxLine * columnWidth + baseX).toFloat()
            path.lineTo(innerRight, bounds[1].toFloat())
            path.lineTo(innerRight, lineBottom)
            val lastX = (baseX + (maxLine - 1) * columnWidth).toFloat()
            path.lineTo(lastX, lineBottom)
            path.lineTo(lastX, (height - bounds[3]).toFloat() + charSpacing)
            path.lineTo(firstX, (height - bounds[3]).toFloat() + charSpacing)
        } else {
            val baseX = ((width - bounds[2]) + (lineSpacing / 2f)).toInt()
            firstX = (baseX - (minLine - 1) * columnWidth).toFloat()
            path.moveTo(firstX, lineTop)
            val innerLeft = (baseX - minLine * columnWidth).toFloat()
            path.lineTo(innerLeft, lineTop)
            path.lineTo(innerLeft, bounds[1].toFloat())
            val innerRight = (baseX - maxLine * columnWidth).toFloat()
            path.lineTo(innerRight, bounds[1].toFloat())
            path.lineTo(innerRight, lineBottom)
            val lastX = (baseX - (maxLine - 1) * columnWidth).toFloat()
            path.lineTo(lastX, lineBottom)
            path.lineTo(lastX, (height - bounds[3]).toFloat() + charSpacing)
            path.lineTo(firstX, (height - bounds[3]).toFloat() + charSpacing)
        }
        path.close()
        canvas.drawPath(path, paint)
        canvas.save()
        canvas.restore()
    }

    /** 原 a(Canvas, boolean, float, float)：绘制竖排文字旁的整列下划线。 */
    private fun drawUnderline(
        canvas: Canvas,
        leftToRight: Boolean,
        offset: Float,
        charSpacing: Float
    ) {
        if (!underLineText || underLineWidth == 0f) {
            return
        }
        val paint = Paint()
        paint.color = underLineColor
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        paint.strokeWidth = underLineWidth
        val bounds = textBounds(leftToRight)
        var index = 0
        while (index < maxTextLine) {
            var top = bounds[1].toFloat()
            val line = index + 1
            val position = linePositions.get(line) ?: break
            val range = lineRanges.get(line) ?: break
            var bottom = position[1] - textSize
            val sub = content().substring(range[0], range[1])
            if (bottom > top && sub != "\n") {
                if (bottom > (height - bounds[3]).toFloat() - textSize) {
                    bottom = (height - bounds[3]).toFloat()
                }
                val indent = leadingSpaces(sub)
                if (indent > 0) {
                    top += (textSize + charSpacing) * indent
                }
                val x = position[0]
                val drawX = if (leftToRight) x + textSize + offset else x - offset
                canvas.drawLine(drawX, top, drawX, bottom, paint)
            }
            index = line
        }
    }

    /**
     * 原 a(int, float, float)：按高度粗测文案所需宽高。
     * 注意：原实现取全量 text 的第 i 个字符（而非 longest 的子串），此处保持一致。
     */
    private fun measureRoughSize(heightPx: Int, lineSpacing: Float, charSpacing: Float): IntArray {
        val content = content()
        val parts = content.split("\n")
        var lines = 0
        var previousLines = 1
        var longest = ""
        var longestWidth = 0f
        for (part in parts) {
            val length = part.length * (textSize + charSpacing)
            var columnCount = ceil(
                length / (Math.abs((heightPx - paddingTop) - paddingBottom)).toFloat()
            ).toInt()
            if (columnCount == 0) {
                columnCount = 1
            }
            lines += columnCount
            if (columnCount == 1 && previousLines == 1 && length > longestWidth) {
                longest = part
                longestWidth = length
            }
            previousLines = columnCount
        }
        var roughHeight = paddingTop + paddingBottom
        if (lines > parts.size) {
            roughHeight = heightPx
        } else {
            for (index in longest.indices) {
                val ch = content[index].toString()
                roughHeight = (roughHeight +
                    (if (isPunctuationTail(ch)) charHeight(ch, obtainTextPaint()) * 1.4f else textSize) +
                    charSpacing).toInt()
            }
        }
        val roughWidth = paddingLeft + paddingRight +
            (((lines + 1) * textSize) + ((lines - 1) * lineSpacing)).toInt()
        Log.d(TAG, "textRoughLines $lines")
        Log.d(TAG, "textRoughWidth $roughWidth")
        Log.d(TAG, "textRoughHeight $roughHeight")
        return intArrayOf(roughWidth, roughHeight)
    }

    /** 原 b()：构建长按操作菜单。 */
    private fun buildMenu(): ActionMenu {
        val menu = ActionMenu(contextRef)
        if (!(menuCallback?.onActionMenu(menu) ?: false)) {
            menu.addDefaultItems()
        }
        menu.addCustomItems()
        menu.isFocusable = true
        menu.isFocusableInTouchMode = true
        if (menu.childCount != 0) {
            for (index in 0 until menu.childCount) {
                menu.getChildAt(index).setOnClickListener(menuItemClickListener)
            }
        }
        return menu
    }

    /** 原 b(String)：行尾标点（会影响字距）。 */
    private fun isPunctuationTail(str: String): Boolean =
        TAIL_PUNCTUATION.matcher(str).matches()

    /** 原 c(String)：需要特殊定位的标点。 */
    private fun isPunctuationHead(str: String): Boolean =
        HEAD_PUNCTUATION.matcher(str).matches()

    /** 原 d(String)：竖排标点。 */
    private fun isVerticalPunctuation(str: String): Boolean =
        VERTICAL_PUNCTUATION.matcher(str).matches()

    /** 原 c()：关闭菜单并复位弹出窗引用。 */
    private fun dismissMenu() {
        popupWindow?.let {
            it.dismiss()
            popupWindow = null
        }
    }

    /** 原 d()：清除选字状态并重绘。 */
    private fun resetSelection() {
        selectedText = ""
        selectionEndLine = 0
        selectionStartLine = 0
        selectionEndY = 0f
        selectionStartY = 0f
        invalidate()
    }

    /**
     * 原 d(boolean)：文字对齐所需的内边距 [left, top, right, bottom]。
     */
    private fun textBounds(leftToRight: Boolean): IntArray {
        val textWidth = roughSize[0]
        val textHeight = roughSize[1]
        var left: Int
        var right: Int
        var top: Int
        var bottom: Int
        if (textWidth < width) {
            val horizontalGravity = gravity and 7
            when {
                horizontalGravity == Gravity.CENTER || horizontalGravity == Gravity.CENTER_HORIZONTAL -> {
                    left = paddingLeft + (width - textWidth) / 2
                    right = paddingRight + (width - textWidth) / 2
                }
                horizontalGravity == Gravity.RIGHT && leftToRight -> {
                    left = (paddingLeft + width) - textWidth
                    right = paddingRight
                }
                horizontalGravity == Gravity.LEFT && !leftToRight -> {
                    left = paddingLeft
                    right = (paddingRight + width) - textWidth
                }
                else -> {
                    left = if (leftToRight) paddingLeft else (paddingLeft + width) - textWidth
                    right = if (leftToRight) (paddingRight + width) - textWidth else paddingRight
                }
            }
        } else {
            left = paddingLeft
            right = paddingRight
        }
        if (textHeight < height) {
            val verticalGravity = gravity and 0x70
            when {
                verticalGravity == Gravity.CENTER || verticalGravity == 0x10 -> {
                    top = paddingTop + (height - textHeight) / 2
                    bottom = paddingBottom + (height - textHeight) / 2
                }
                verticalGravity == Gravity.BOTTOM -> {
                    top = (paddingTop + height) - textHeight
                    bottom = paddingBottom
                }
                else -> {
                    top = paddingTop
                    bottom = (paddingBottom + height) - textHeight
                }
            }
        } else {
            top = paddingTop
            bottom = paddingBottom
        }
        return intArrayOf(left, top, right, bottom)
    }

    override fun onDraw(canvas: Canvas) {
        drawVerticalText(canvas, lineSpacingExtra, charSpacingExtra, textLeftToRight)
        drawUnderline(canvas, textLeftToRight, underlineOffset, charSpacingExtra)
        if (longPressing || redrawAfterMenu || redrawSelection) {
            drawSelection(
                canvas,
                selectionStartLine,
                selectionEndLine,
                selectionStartY,
                selectionEndY,
                lineSpacingExtra,
                charSpacingExtra,
                textLeftToRight
            )
            redrawAfterMenu = false
            redrawSelection = false
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        roughSize = measureRoughSize(
            if (heightSize == 0) screenHeight else heightSize,
            lineSpacingExtra,
            charSpacingExtra
        )
        val measuredWidth = if (widthSize == 0) {
            roughSize[0]
        } else if (widthMode == MeasureSpec.AT_MOST || widthMode == MeasureSpec.UNSPECIFIED) {
            roughSize[0]
        } else {
            widthSize
        }
        val measuredHeight = if (heightSize == 0) {
            screenHeight
        } else if (heightMode == MeasureSpec.AT_MOST || heightMode == MeasureSpec.UNSPECIFIED) {
            roughSize[1]
        } else {
            heightSize
        }
        setMeasuredDimension(measuredWidth, measuredHeight)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                Log.d(TAG, "ACTION_DOWN")
                if (actionMenu == null) {
                    actionMenu = buildMenu()
                }
                downX = event.x
                downY = event.y
                downRawY = event.rawY
                longPressing = false
                vibrated = false
                redrawSelection = false
                return true
            }
            MotionEvent.ACTION_UP -> {
                Log.d(TAG, "ACTION_UP")
                val menu = actionMenu
                if (longPressing) {
                    val line = lineAtX(event.x, textLeftToRight)
                    val y = event.y
                    selectionEndLine = line
                    selectionEndY = y
                    computeSelectedText(
                        selectionStartY,
                        selectionEndY,
                        selectionStartLine,
                        selectionEndLine,
                        charSpacingExtra,
                        textLeftToRight
                    )
                    if (!TextUtils.isEmpty(selectedText)) {
                        showMenuAt(
                            menuTop(downRawY.toInt(), event.rawY.toInt()),
                            menu ?: buildMenu().also { actionMenu = it }
                        )
                    }
                    redrawSelection = true
                    longPressing = false
                } else if (event.eventTime - event.downTime < LONG_PRESS_MILLIS && clickListener != null) {
                    clickListener?.onClick(this)
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                Log.d(TAG, "ACTION_MOVE")
                val menu = actionMenu
                if (showActionMenu || menu == null || menu.childCount == 0) {
                    val line = lineAtX(event.x, textLeftToRight)
                    val y = event.y
                    val isLongPress = event.eventTime - event.downTime >= LONG_PRESS_MILLIS
                    val bounds = textBounds(textLeftToRight)
                    val notMoved = Math.abs(event.x - downX) < TOUCH_SLOP.toFloat() &&
                        Math.abs(event.y - downY) < TOUCH_SLOP.toFloat()
                    val inText = event.x >= bounds[0].toFloat() &&
                        event.x <= (width - bounds[2]).toFloat() &&
                        event.y >= bounds[1].toFloat() &&
                        event.y <= (height - bounds[3]).toFloat()
                    if (isLongPress && notMoved && inText) {
                        Log.d(TAG, "ACTION_MOVE 长按")
                        longPressing = true
                        redrawSelection = false
                        selectionStartLine = line
                        selectionStartY = y
                        if (!vibrated) {
                            vibrator?.vibrate(60L)
                            vibrated = true
                        }
                    }
                    if (longPressing) {
                        selectionEndLine = line
                        selectionEndY = y
                        parent?.requestDisallowInterceptTouchEvent(true)
                        invalidate()
                    }
                }
                return true
            }
            else -> return true
        }
    }

    override fun setOnClickListener(l: View.OnClickListener?) {
        super.setOnClickListener(l)
        if (l != null) {
            clickListener = l
        }
    }

    /** 原 setCustomActionMenuCallBack(a)。 */
    fun setCustomActionMenuCallBack(callback: MenuCallback?) {
        menuCallback = callback
    }

    /** Builder：原 a(float)，单位 dp。 */
    fun setLineSpacingExtraDp(dp: Float): VerticalTextView {
        lineSpacingExtra = dpToPx(contextRef, dp).toFloat()
        return this
    }

    /** Builder：原 b(float)，单位 dp。 */
    fun setCharSpacingExtraDp(dp: Float): VerticalTextView {
        charSpacingExtra = dpToPx(contextRef, dp).toFloat()
        return this
    }

    /** Builder：原 a(boolean)。 */
    fun setTextLeftToRight(leftToRight: Boolean): VerticalTextView {
        textLeftToRight = leftToRight
        return this
    }

    /** Builder：原 b(boolean)。 */
    fun setUnderLine(underLine: Boolean): VerticalTextView {
        underLineText = underLine
        return this
    }

    /** Builder：原 a(int)。 */
    fun setUnderLineColor(color: Int): VerticalTextView {
        underLineColor = color
        return this
    }

    /** Builder：原 c(float)。 */
    fun setUnderLineWidth(width: Float): VerticalTextView {
        underLineWidth = width
        return this
    }

    /** Builder：原 d(float)，单位 dp。 */
    fun setUnderLineOffsetDp(dp: Float): VerticalTextView {
        underlineOffset = dpToPx(contextRef, dp).toFloat()
        return this
    }

    /** Builder：原 b(int)。 */
    fun setTextHeightLightColor(color: Int): VerticalTextView {
        textHeightLightColor = color
        setHighlightColor(Color.parseColor("#40" + String.format("%08X", color).substring(2)))
        return this
    }

    /** Builder：原 c(boolean)。 */
    fun setShowActionMenu(show: Boolean): VerticalTextView {
        showActionMenu = show
        return this
    }

    /** 长按菜单项点击：全选 / 复制 / 自定义动作。 */
    private val menuItemClickListener = View.OnClickListener { view ->
        val action = view.tag as? String ?: ""
        if (action != "全选") {
            if (action == "复制") {
                copyToClipboard(contextRef, selectedText)
                Toast.makeText(contextRef, "复制成功！", Toast.LENGTH_SHORT).show()
            } else {
                menuCallback?.onAction(action, selectedText)
            }
            dismissMenu()
            return@OnClickListener
        }
        selectedText = content()
        val bounds = textBounds(textLeftToRight)
        selectionStartLine = 1
        selectionEndLine = maxTextLine
        selectionStartY = bounds[1].toFloat()
        selectionEndY = (height - bounds[3]).toFloat()
        redrawSelection = true
        invalidate()
    }

    /**
     * 原内部类 ActionMenu：竖向/横向排列的 TextView 操作菜单。
     */
    class ActionMenu @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
    ) : LinearLayout(context, attrs, defStyleAttr) {

        private val contextRef: Context = context
        private var menuBgColor: Int = -1157627904
        private var menuItemTextColor: Int = -1
        private var itemHorizontalMargin: Int = 0
        private var actionList: List<String>? = null

        init {
            initMenu()
            itemHorizontalMargin = 25
        }

        /** 原 a()。 */
        private fun initMenu() {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, 45)
            setPadding(25, 0, 25, 0)
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setActionMenuBackground(menuBgColor)
        }

        /** 原 a(String)：创建一个菜单项。 */
        private fun createItem(str: String): TextView {
            val textView = TextView(contextRef)
            textView.layoutParams = LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.MATCH_PARENT
            )
            val layoutParams = textView.layoutParams as LayoutParams
            layoutParams.leftMargin = itemHorizontalMargin
            layoutParams.rightMargin = itemHorizontalMargin
            textView.layoutParams = layoutParams
            textView.textSize = 14.0f
            textView.setTextColor(menuItemTextColor)
            textView.setBackgroundColor(Color.TRANSPARENT)
            textView.gravity = Gravity.CENTER
            textView.text = str
            textView.tag = str
            return textView
        }

        /** 原 b()：追加「全选 / 复制」。 */
        fun addDefaultItems() {
            addView(createItem("全选"))
            addView(createItem("复制"))
            invalidate()
        }

        /** 原 c()：追加自定义动作（去重后依次添加）。 */
        fun addCustomItems() {
            val list = actionList ?: return
            if (list.isEmpty()) {
                return
            }
            val unique = ArrayList<String>()
            for (item in list) {
                if (!unique.contains(item)) {
                    unique.add(item)
                }
            }
            for (item in unique) {
                addView(createItem(item))
            }
            invalidate()
        }

        /** 原 a(List)。 */
        fun setActionList(list: List<String>) {
            actionList = list
        }

        /** 原 a(int)。 */
        fun setActionMenuBgColor(color: Int) {
            menuBgColor = color
            setActionMenuBackground(color)
        }

        private fun setActionMenuBackground(color: Int) {
            val gradientDrawable = GradientDrawable()
            gradientDrawable.setColor(color)
            gradientDrawable.cornerRadius = 8.0f
            background = gradientDrawable
        }

        /** 原 b(int)。 */
        fun setMenuItemTextColor(color: Int) {
            menuItemTextColor = color
        }
    }

    companion object {
        private const val TAG = "VerticalTextView"
        private const val LONG_PRESS_MILLIS = 300
        private const val TOUCH_SLOP = 10

        /** 原 declare-styleable VerticalTextView 的读取顺序（布局里 app: 属性）。 */
        private val ATTRS = intArrayOf(
            R.attr.lineSpacingExtra,
            R.attr.charSpacingExtra,
            R.attr.textLeftToRight,
            R.attr.underLineText,
            R.attr.underLineColor,
            R.attr.underLineWidth,
            R.attr.underlineOffset,
            R.attr.textHeightLightColor,
            R.attr.showActionMenu
        )

        private val TAIL_PUNCTUATION: Pattern = Pattern.compile(
            ".*[_\"`!@#\$%^&*()|{}':;,\\[\\].<>/?！￥…（）【】‘’；：”“。，、？︵ ︷︿︹︽﹁﹃︻︶︸﹀︺︾ˉ﹂﹄︼]\$+.*"
        )
        private val HEAD_PUNCTUATION: Pattern = Pattern.compile(
            ".*[_!@#\$%&()|{}:;,\\[\\].<>/?！￥…（）【】；：。，、？︵ ︷︿︹︽﹁﹃︻]\$+.*"
        )
        private val VERTICAL_PUNCTUATION: Pattern = Pattern.compile(
            ".*[︵ ︷︿︹︽﹁﹃︻︶︸﹀︺︾ˉ﹂﹄︼|]\$+.*"
        )

        /** 原 a(Context, float)：dp 转 px。 */
        @JvmStatic
        fun dpToPx(context: Context, dp: Float): Int =
            (dp * context.resources.displayMetrics.density + 0.5f).toInt()

        /** 原 a(Context, String)：复制到剪贴板。 */
        @JvmStatic
        fun copyToClipboard(context: Context, str: String) {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(ClipData.newPlainText(null, str.trim()))
        }
    }
}
