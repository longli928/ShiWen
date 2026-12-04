package app.errang.com.poems.app.list

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView

/**
 * 列表条目「由小放大 + 滑动」入场/退场动画（v320）。
 *
 * 1. 上划浏览：从底部进入可视区的条目按「缩小 + 下移 + 半透明」起步，随滚动距离逐步放大、上移、显影；
 *    进度由滚动偏移驱动，所以滑得越快，动画推进得越快。
 * 2. 下滑回滚：同一进度反向推进，底部条目缩小、下移、淡出，表现为滑出消失。
 * 3. 滚动停止或已到列表末尾时，把未满进度的条目补齐，避免底部半露条目长期停在缩小状态。
 * 4. playReveal()：切换 Tab 时整屏条目错峰滑入，1500ms 内全部完成。
 *
 * 只改 translationY / scale / alpha，不动布局参数，避免与 trimEdgeSpacing 的 margin 修改冲突。
 */
class ListRevealAnimator(private val recyclerView: RecyclerView) : RecyclerView.OnScrollListener() {

    private val density = recyclerView.resources.displayMetrics.density

    /** 进入可视区后走完入场动画所需的滚动距离。 */
    private val enterDistance = 110f * density

    /** 入场起步时额外下移的距离。 */
    private val enterOffset = 32f * density
    private val minScale = 0.82f
    private val minAlpha = 0.20f

    private var revealAnim: ValueAnimator? = null
    private var settleAnim: ValueAnimator? = null
    private var revealing = false
    private var revealCanceled = false

    private val attachListener = object : RecyclerView.OnChildAttachStateChangeListener {
        override fun onChildViewAttachedToWindow(view: View) {
            if (revealing) return
            val state = recyclerView.scrollState
            if (state == RecyclerView.SCROLL_STATE_DRAGGING || state == RecyclerView.SCROLL_STATE_SETTLING) {
                applyProgress(view, progressOf(view))
            } else {
                // 静止状态下挂上来的条目直接显示完整，首次加载、追加数据不受影响。
                applyProgress(view, 1f)
            }
        }

        override fun onChildViewDetachedFromWindow(view: View) {
            // 回收前复位，避免同一 View 复用到其它位置时带着缩放/透明状态。
            applyProgress(view, 1f)
        }
    }

    init {
        recyclerView.addOnScrollListener(this)
        recyclerView.addOnChildAttachStateChangeListener(attachListener)
    }

    override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
        if (newState == RecyclerView.SCROLL_STATE_IDLE) {
            if (!revealing) settle()
        } else {
            cancelSettle()
            // 只有用户手指拖动才打断 Tab 入场动画；程序触发的平滑滚动（如点 Tab 回顶）不打断。
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING && revealing) cancelReveal()
        }
    }

    override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
        if (revealing || dy == 0) return
        cancelSettle()
        applyByOffset()
    }

    /** 根据每条与可视区底边的距离更新入场进度（滚动偏移驱动）。 */
    private fun applyByOffset() {
        val count = recyclerView.childCount
        if (count == 0) return
        val atEnd = !recyclerView.canScrollVertically(1)
        for (index in 0 until count) {
            val child = recyclerView.getChildAt(index)
            if (recyclerView.getChildAdapterPosition(child) == RecyclerView.NO_POSITION) continue
            applyProgress(child, if (atEnd) 1f else progressOf(child))
        }
    }

    private fun progressOf(view: View): Float {
        val bottom = recyclerView.height - recyclerView.paddingBottom
        return ((bottom - view.top).toFloat() / enterDistance).coerceIn(0f, 1f)
    }

    private fun applyProgress(view: View, progress: Float) {
        val scale = minScale + (1f - minScale) * progress
        view.scaleX = scale
        view.scaleY = scale
        view.translationY = (1f - progress) * enterOffset
        view.alpha = minAlpha + (1f - minAlpha) * progress
    }

    /** 滚动停止后把未满进度的条目补齐到完全显示。 */
    private fun settle() {
        val count = recyclerView.childCount
        if (count == 0) return
        val starts = FloatArray(count)
        var need = false
        for (index in 0 until count) {
            val progress = progressOf(recyclerView.getChildAt(index))
            starts[index] = progress
            if (progress < 1f) need = true
        }
        if (!need) return
        cancelSettle()
        settleAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                for (index in 0 until recyclerView.childCount) {
                    val start = starts.getOrElse(index) { 1f }
                    applyProgress(recyclerView.getChildAt(index), start + (1f - start) * fraction)
                }
            }
            start()
        }
    }

    private fun cancelSettle() {
        settleAnim?.cancel()
        settleAnim = null
    }

    /** 切换 Tab 时整屏错峰滑入；视图尚未布局完成时延后一帧执行。 */
    fun playReveal() {
        if (recyclerView.isLaidOut) startReveal() else recyclerView.post { startReveal() }
    }

    private fun startReveal() {
        val count = recyclerView.childCount
        if (count == 0) return
        cancelSettle()
        revealAnim?.cancel()
        revealing = true
        revealCanceled = false
        val children = ArrayList<View>(count)
        for (index in 0 until count) {
            val child = recyclerView.getChildAt(index)
            if (recyclerView.getChildAdapterPosition(child) != RecyclerView.NO_POSITION) children.add(child)
        }
        if (children.isEmpty()) {
            revealing = false
            return
        }
        // 每条约 500ms 完成；按可见顺序错峰启动，最后一条在 1500ms 内结束。
        val total = 1500L
        val perItem = 500L
        val step = if (children.size > 1) (total - perItem) / (children.size - 1) else 0L
        children.forEach { applyProgress(it, 0f) }
        revealAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = total
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                val elapsed = (animation.animatedValue as Float) * total
                children.forEachIndexed { index, child ->
                    val local = ((elapsed - index * step) / perItem).coerceIn(0f, 1f)
                    applyProgress(child, local)
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!revealCanceled) children.forEach { applyProgress(it, 1f) }
                    revealing = false
                    revealAnim = null
                }
            })
            start()
        }
    }

    /** 用户中途接管列表时终止 Tab 入场动画，并快速补齐当前状态。 */
    private fun cancelReveal() {
        val animator = revealAnim
        if (animator == null) {
            revealing = false
            return
        }
        revealCanceled = true
        animator.cancel()
        revealAnim = null
        revealing = false
        settle()
    }
}
