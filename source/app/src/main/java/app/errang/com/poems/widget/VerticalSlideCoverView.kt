package app.errang.com.poems.widget

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.Scroller

/**
 * 横排详情页的上滑封面（jadx 蓝本：app/errang/com/poems/widget/VerticalSlideCoverView.java）。
 *
 * 两个子 View：0 = 封面板（作者信息），1 = 正文滚区。上滑收起封面，下滑展开。
 */
class VerticalSlideCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    /** 原接口 a：偏移回调（0~1，1 表示封面完全展开）。 */
    fun interface OnOffsetChangedListener {
        fun onOffsetChanged(factor: Float)
    }

    protected var scroller: Scroller = Scroller(context)
    protected var downRawY: Int = 0
    protected var offsetY: Int = 0
    protected var isScrollToTop: Boolean = true

    private val contextRef: Context = context
    private var screenHeight: Int = 0
    private var childScrollView: ScrollView? = null
    private var velocityTracker: VelocityTracker? = null
    private var offsetListener: OnOffsetChangedListener? = null
    private var firstChapter: Boolean = true

    init {
        screenHeight = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.height
        scroller = Scroller(context)
    }

    /** 原 b(int)：松手后的吸附动画。 */
    private fun settle(velocity: Int) {
        Log.d("SlideView", "isScrollToTop $isScrollToTop")
        val scrollY = scrollY
        if (isScrollToTop) {
            val height = getChildAt(0).measuredHeight + paddingTop
            when {
                velocity > 3000 -> scroller.startScroll(scrollX, scrollY, 0, -scrollY, 1000)
                velocity < -3000 -> scroller.startScroll(scrollX, scrollY, 0, height - scrollY, 1000)
                else -> {
                    val half = height / 2
                    if (scrollY <= half) {
                        scroller.startScroll(scrollX, scrollY, 0, -scrollY, 1000)
                    } else if (scrollY > half) {
                        scroller.startScroll(scrollX, scrollY, 0, height - scrollY, 1000)
                    }
                }
            }
        }
        invalidate()
    }

    /** 原 a(int)：拖动位移。 */
    protected fun moveBy(rawDelta: Int) {
        val scrollY = scrollY
        if ((rawDelta <= 0 || scrollY - rawDelta <= paddingTop) &&
            (rawDelta >= 0 || scrollY - rawDelta > getChildAt(0).measuredHeight + paddingTop)
        ) {
            return
        }
        scrollBy(0, -rawDelta)
    }

    /** 原 a()：正文是否在顶部。 */
    fun isContentAtTop(): Boolean = childScrollView != null && childScrollView!!.scrollY <= 0

    /** 当前是否首章（首章允许下拉呼出封面）。 */
    fun setFirstChapter(first: Boolean) {
        firstChapter = first
    }

    /** 封面是否已露出。 */
    fun isCoverShown(): Boolean {
        val coverHeight = paddingTop + (getChildAt(0)?.measuredHeight ?: 0)
        return scrollY < coverHeight - 8
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.currX, scroller.currY)
            postInvalidate()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> downRawY = ev.rawY.toInt()
            MotionEvent.ACTION_MOVE -> {
                offsetY = ev.rawY.toInt() - downRawY
                // 仅首章或封面已露出时允许下拉呼出封面，避免抢走非首章的「上一章」手势。
                if ((firstChapter || isCoverShown()) && isContentAtTop() && offsetY > 0) {
                    isScrollToTop = true
                    return true
                }
            }
        }
        return false
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val paddingTop = paddingTop
        val paddingLeft = paddingLeft
        val cover = getChildAt(0) as ViewGroup
        val content = getChildAt(1) as ViewGroup
        cover.layout(paddingLeft, paddingTop, cover.measuredWidth + paddingLeft, cover.measuredHeight + paddingTop)
        val top = paddingTop + cover.measuredHeight
        content.layout(paddingLeft, top, content.measuredWidth + paddingLeft, content.measuredHeight + top)
        childScrollView = content.getChildAt(0) as ScrollView
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        var totalHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            totalHeight += child.measuredHeight
        }
        setMeasuredDimension(width, totalHeight)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        offsetListener?.onOffsetChanged(
            1.0f - (t * 1.0f / (paddingTop + getChildAt(0).measuredHeight))
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
        velocityTracker?.addMovement(event)
        var yVelocity: Int
        when (event.action) {
            MotionEvent.ACTION_UP -> {
                Log.d("SlideView", "ACTION_UP ")
                Log.d("SlideView", "mYOffset $offsetY")
                velocityTracker?.computeCurrentVelocity(1000)
                yVelocity = (velocityTracker?.yVelocity ?: 0f).toInt()
                settle(yVelocity)
            }
            MotionEvent.ACTION_MOVE -> {
                val rawY = event.rawY.toInt()
                offsetY = rawY - downRawY
                moveBy((offsetY * 1.0f).toInt())
                downRawY = rawY
            }
        }
        return true
    }

    fun setOnOffsetChangedListener(listener: OnOffsetChangedListener?) {
        offsetListener = listener
    }
}
