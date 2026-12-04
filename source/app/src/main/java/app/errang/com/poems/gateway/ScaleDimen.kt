package app.errang.com.poems.gateway

import android.content.res.Resources

/**
 * v286：原 18 个分辨率桶（`values-WxH` 的 x1..x999 / y1..y999）已删除。
 *
 * 网关层有若干处按名字取维度的写法（`getIdentifier("x50", "dimen", …)`），
 * 桶删掉后查到 0 会退回近似的 dp 兜底值，观感与原刻度不一致。
 * 这里按 D-119 口径直接换算等价像素：`xN → N×0.4549dp`、`yN → N×0.4250dp`。
 */
object ScaleDimen {

    private val SCALE_NAME = Regex("^([xy])(\\d{1,3})$")

    /** 不是 xN / yN 形式时返回 0，调用方继续走资源查表。 */
    fun resolve(res: Resources, name: String): Int {
        val match = SCALE_NAME.matchEntire(name) ?: return 0
        val count = match.groupValues[2].toInt()
        val unit = if (match.groupValues[1] == "x") 0.4549f else 0.4250f
        return (count * unit * res.displayMetrics.density).toInt()
    }
}
