package app.errang.com.poems.gateway

import android.content.Context

/**
 * 按资源名取尺寸 / 颜色。
 *
 * 原工程大量使用 `getIdentifier(name, …)` 取资源，重写时每个页面各带一份完全相同的
 * 兜底实现（gateway 内曾有 13 份）。统一收拢在此，页面只保留一行转发。
 */
object GwRes {

    /** xN / yN 先按刻度换算（D-119），否则按名查 dimen，取不到用 fallback。 */
    fun dim(context: Context, name: String, fallback: Int): Int {
        val scale = ScaleDimen.resolve(context.resources, name)
        if (scale > 0) return scale
        return try {
            val id = context.resources.getIdentifier(name, "dimen", context.packageName)
            if (id != 0) context.resources.getDimensionPixelSize(id) else fallback
        } catch (ignored: Throwable) {
            fallback
        }
    }

    /** 按名查 color，取不到用 fallback。 */
    fun color(context: Context, name: String, fallback: Int): Int {
        return try {
            val id = context.resources.getIdentifier(name, "color", context.packageName)
            if (id != 0) context.resources.getColor(id) else fallback
        } catch (ignored: Throwable) {
            fallback
        }
    }
}
