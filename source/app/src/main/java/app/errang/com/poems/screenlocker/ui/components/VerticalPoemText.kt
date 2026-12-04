package app.errang.com.poems.screenlocker.ui.components

import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * 竖排诗句（复刻 `utilskit/widget/textView/VerticalTextView` 的主绘制路径）。
 *
 * 与原实现的对应关系：
 * - 逐字绘制、列从右往左（`textLeftToRight = false`）；
 * - 列间距 = `lineSpacingExtra`（布局里 15dip）、字间距 = `charSpacingExtra`（8dip）；
 * - 标点按字符实际高度 *1.4 计算步进（原 `charHeight(ch) * 1.4f`）；
 * - 超出可用高度自动换列，遇到 `\n` 强制换列。
 *
 * 差异（可接受）：不做长按选字/操作菜单（锁屏不需要），下划线常量关闭（布局未启用）。
 */
@Composable
fun VerticalPoemText(
    text: String,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    charSpacing: Dp = 8.dp,
    lineSpacing: Dp = 15.dp
) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val result = remember { Holder() }

    Layout(
        content = {},
        modifier = modifier.drawBehind {
            val cells = result.cells ?: return@drawBehind
            paint.textSize = fontSize.toPx()
            paint.color = color.toArgb()
            drawIntoCanvas { canvas ->
                val native = canvas.nativeCanvas
                cells.forEach { cell ->
                    native.drawText(cell.char, cell.x, cell.baseline, paint)
                }
            }
        }
    ) { _, constraints ->
        paint.textSize = fontSize.toPx()
        val maxHeight = if (constraints.hasBoundedHeight) {
            constraints.maxHeight.toFloat()
        } else {
            constraints.maxWidth.toFloat().coerceAtLeast(1f)
        }
        val layout = computeLayout(
            paint = paint,
            text = text,
            maxHeight = maxHeight,
            charGap = charSpacing.toPx(),
            lineGap = lineSpacing.toPx()
        )
        result.cells = layout.cells
        layout(ceil(layout.width).toInt().coerceAtLeast(0), ceil(layout.height).toInt().coerceAtLeast(0)) {}
    }
}

private class Holder {
    var cells: List<VerticalCell>? = null
}

private class VerticalCell(val char: String, val x: Float, val baseline: Float)

private class VerticalResult(val width: Float, val height: Float, val cells: List<VerticalCell>)

/** 需要压缩步进的标点（对齐原 TAIL_PUNCTUATION 的常用子集）。 */
private const val PUNCTUATION = "，。、；：？！“”‘’（）【】《》…—,.;:?!()[]<>\"'"

private fun computeLayout(
    paint: Paint,
    text: String,
    maxHeight: Float,
    charGap: Float,
    lineGap: Float
): VerticalResult {
    if (text.isEmpty()) return VerticalResult(0f, 0f, emptyList())
    val size = paint.textSize
    val metrics = paint.fontMetrics
    val ascent = -metrics.ascent
    val descent = metrics.descent
    val cells = ArrayList<VerticalCell>(text.length)
    val bounds = Rect()

    // 先按列切分：每列记录 (字符, 该列内的偏移)，再统一算宽度后落 x。
    val columns = ArrayList<ArrayList<Pair<String, Float>>>()
    var current = ArrayList<Pair<String, Float>>()
    var y = 0f
    var maxColumnBottom = 0f

    fun closeColumn() {
        if (current.isNotEmpty()) {
            columns.add(current)
            maxColumnBottom = maxOf(maxColumnBottom, y + descent)
        }
        current = ArrayList()
        y = 0f
    }

    text.forEach { ch ->
        if (ch == '\n') {
            closeColumn()
            return@forEach
        }
        val str = ch.toString()
        paint.getTextBounds(str, 0, 1, bounds)
        val isPunctuation = PUNCTUATION.contains(ch)
        val advance = if (isPunctuation) bounds.height() * 1.4f + charGap else size + charGap
        if (current.isNotEmpty() && y + descent + advance > maxHeight) {
            closeColumn()
        }
        current.add(str to (y + ascent))
        y += advance
    }
    closeColumn()

    val columnCount = columns.size
    if (columnCount == 0) return VerticalResult(0f, 0f, emptyList())
    val width = columnCount * size + (columnCount - 1).coerceAtLeast(0) * lineGap
    columns.forEachIndexed { index, column ->
        val x = width - size - index * (size + lineGap)
        column.forEach { (str, baseline) -> cells.add(VerticalCell(str, x, baseline)) }
    }
    return VerticalResult(width, maxColumnBottom, cells)
}
