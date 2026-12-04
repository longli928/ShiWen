package app.errang.com.poems.main.home

import kotlin.math.abs

internal class HomeHeaderDrag(
    private val downX: Float, private val downY: Float,
    private val touchSlop: Float, private val reversalSlop: Float
) {
    private var horizontal = false
    private var direction = 0
    private var extremeY = downY
    val settleTarget: Float? get() = when (direction) { 1 -> 1f; -1 -> 0f; else -> null }

    // 在静止的首页根坐标系取样。正值收起；小幅反向漂移不移动顶栏，也不丢弃慢划的亚像素位移。
    fun step(x: Float, y: Float): Float {
        if (horizontal) return 0f
        if (direction == 0) {
            val dx = abs(x - downX)
            val dy = downY - y
            if (dx > touchSlop && dx >= abs(dy)) horizontal = true
            if (horizontal || abs(dy) <= touchSlop || abs(dy) < dx * 1.2f) return 0f
            direction = if (dy > 0f) 1 else -1
            extremeY = y
            return dy - direction * touchSlop
        }
        val travel = extremeY - y
        if (travel * direction > 0f) {
            extremeY = y
            return travel
        }
        if (abs(travel) <= reversalSlop) return 0f
        direction = -direction
        extremeY = y
        return travel - direction * reversalSlop
    }
}
