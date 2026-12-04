package app.errang.com.poems.widget

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.Scroller

/**
 * 竖排详情页的左右滑动封面（jadx 蓝本：app/errang/com/poems/widget/SlideCoverView.java）。
 *
 * 布局中的两个子 View：0 = 正文容器（rl_poem_content，其第一个子 View 是正文 HorizontalScrollView），
 * 1 = 封面卡片（cv_cover，含作者信息）。左向右阅读时封面在左、正文在右，反之为镜像布局。
 *
 * 原 jadx 的 `b(int)` 方法体损坏（分支重复/丢失），此处已按 smali
 * （apktool/smali/app/errang/com/poems/widget/SlideCoverView.smali 的 `.method private b(I)V`）还原：
 *  - 左侧模式：|velocity| 超阈值按速度方向吸附；否则按 scrollX 与半宽比较吸附；
 *  - 右侧模式：速度逻辑相同，但半宽比较的方向相反。
 *
 * 混淆成员「原名 → 新名」对照：
 * - 字段 a → scroller；b → downRawX；c → offsetX；d → isScrollToRight；e → isScrollToLeft；
 *   f → contextRef；g → screenWidth；h → contentScrollView；i → contentWidth；
 *   j → isLeftToRight；k → isInitScroll；l → isFullScroll；m → velocityTracker；n → offsetListener
 * - 方法 e() → initView()；a(HorizontalScrollView) → contentTotalWidth(scrollView)；
 *   b(int) → settle(velocity)；a(int) → moveBy(offset)；a() → isInitScrollEnabled()；
 *   b() → isFullScrollEnabled()；c() → isContentAtLeft()；d() → isContentAtRight()；
 *   setOnOffsetChangedOListener(a) → setOnOffsetChangedListener(listener)；
 *   接口 a.a(float) → OnOffsetChangedListener.onOffsetChanged(factor)
 */
class SlideCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    /** 原接口 a：滑动偏移回调（0~1，1 表示封面完全展开）。 */
    fun interface OnOffsetChangedListener {
        fun onOffsetChanged(factor: Float)
    }

    protected var scroller: Scroller = Scroller(context)
    protected var downRawX: Int = 0
    protected var offsetX: Int = 0
    protected var isScrollToRight: Boolean = false
    protected var isScrollToLeft: Boolean = false

    private val contextRef: Context = context
    private var screenWidth: Int = 0
    private var contentScrollView: HorizontalScrollView? = null
    private var contentWidth: Int = 0
    private var isLeftToRight: Boolean = false
    private var isInitScroll: Boolean = true
    private var isFullScroll: Boolean = true
    private var velocityTracker: VelocityTracker? = null
    private var offsetListener: OnOffsetChangedListener? = null
    private var firstChapter: Boolean = true

    init {
        initView()
    }

    /** 原 e()：屏幕宽、Scroller 与初始滑动方向。 */
    @Suppress("DEPRECATION")
    private fun initView() {
        screenWidth = (contextRef.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.width
        scroller = Scroller(contextRef)
        isScrollToLeft = isLeftToRight
        isScrollToRight = !isLeftToRight
    }

    /** 原 a(HorizontalScrollView)：内容总宽。 */
    private fun contentTotalWidth(scrollView: HorizontalScrollView): Int {
        var width = 0
        for (i in 0 until scrollView.childCount) {
            width += scrollView.getChildAt(i).measuredWidth
        }
        return width
    }

    /**
     * 原 b(int)：松手后的吸附动画（按 smali 还原）。
     * 原 jadx 反编译产物中两个分支互相覆盖，smali 实际为「速度优先、否则按半宽」。
     */
    private fun settle(velocity: Int) {
        Log.d("SlideView", "isScrollToLeft $isScrollToLeft")
        Log.d("SlideView", "isScrollToRight $isScrollToRight")
        val startX = scrollX
        if (isScrollToLeft && isLeftToRight) {
            val bound = (getChildAt(0)?.measuredWidth ?: 0) + paddingLeft
            when {
                velocity > 3000 -> scroller.startScroll(startX, scrollY, -startX, 0, 1000)
                velocity < -3000 -> scroller.startScroll(startX, scrollY, bound - startX, 0, 1000)
                startX <= bound / 2 -> scroller.startScroll(startX, scrollY, -startX, 0, 1000)
                else -> scroller.startScroll(startX, scrollY, bound - startX, 0, 1000)
            }
        }
        if (isScrollToRight && !isLeftToRight) {
            val bound = (getChildAt(0)?.measuredWidth ?: 0) + paddingLeft
            when {
                velocity > 3000 -> scroller.startScroll(startX, scrollY, -startX, 0, 1000)
                velocity < -3000 -> scroller.startScroll(startX, scrollY, bound - startX, 0, 1000)
                startX >= bound / 2 -> scroller.startScroll(startX, scrollY, bound - startX, 0, 1000)
                else -> scroller.startScroll(startX, scrollY, -startX, 0, 1000)
            }
        }
        invalidate()
    }

    /** 原 a(int)：拖动位移（负号与原实现一致）。 */
    protected fun moveBy(offset: Int) {
        if (isScrollToLeft && isLeftToRight) {
            val startX = scrollX
            val bound = (getChildAt(0)?.measuredWidth ?: 0) + paddingLeft
            if ((offset > 0 && startX - offset > paddingLeft) ||
                (offset < 0 && startX - offset <= bound)
            ) {
                scrollBy(-offset, 0)
            }
        }
        if (!isScrollToRight || isLeftToRight) {
            return
        }
        val startX = scrollX
        val bound = paddingLeft + (getChildAt(0)?.measuredWidth ?: 0)
        if ((offset <= 0 || startX - offset <= paddingLeft) &&
            (offset >= 0 || startX - offset > bound)
        ) {
            return
        }
        scrollBy(-offset, 0)
    }

    /** 原 a()：是否仍需初始化定位。 */
    fun isInitScrollEnabled(): Boolean = isInitScroll

    /** 原 b()：是否需要滚到内容端部。 */
    fun isFullScrollEnabled(): Boolean = isFullScroll

    /** 当前是否首章（首章允许滑出封面）。 */
    fun setFirstChapter(first: Boolean) {
        firstChapter = first
    }

    /** 封面是否已露出。 */
    fun isCoverShown(): Boolean {
        val bound = paddingLeft + (getChildAt(0)?.measuredWidth ?: 0)
        return if (isLeftToRight) scrollX < bound - 8 else scrollX > 8
    }

    /** 原 c()：正文内容是否已在左侧起点。 */
    protected fun isContentAtLeft(): Boolean {
        val scrollView = contentScrollView ?: return false
        return scrollView.scrollX <= 0
    }

    /** 原 d()：正文内容是否已滚到最右。 */
    protected fun isContentAtRight(): Boolean {
        val scrollView = contentScrollView ?: return false
        return scrollView.scrollX + screenWidth >= contentTotalWidth(scrollView)
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.currX, scroller.currY)
            postInvalidate()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> downRawX = ev.rawX.toInt()
            MotionEvent.ACTION_MOVE -> {
                offsetX = ev.rawX.toInt() - downRawX
                // 仅首章或封面已露出时允许滑出封面，避免抢走非首章的「上一章」手势。
                if ((firstChapter || isCoverShown()) && isLeftToRight && isContentAtLeft() && offsetX > 0) {
                    isScrollToLeft = true
                    isScrollToRight = false
                    return true
                }
                if ((firstChapter || isCoverShown()) && !isLeftToRight && isContentAtRight() && offsetX < 0) {
                    isScrollToLeft = false
                    isScrollToRight = true
                    return true
                }
            }
        }
        return false
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        Log.d("SlideView", "isLeftToRight $isLeftToRight")
        Log.d("SlideView", "isInitScroll $isInitScroll")
        val paddingTop = getPaddingTop()
        val paddingLeft = getPaddingLeft()
        val contentContainer = getChildAt(0) as? ViewGroup ?: return
        val coverCard = getChildAt(1) ?: return
        val initScrollX: Int
        if (isLeftToRight) {
            coverCard.layout(
                paddingLeft, paddingTop,
                coverCard.measuredWidth + paddingLeft, coverCard.measuredHeight + paddingTop
            )
            val contentLeft = paddingLeft + coverCard.measuredWidth
            contentContainer.layout(
                contentLeft, paddingTop,
                contentContainer.measuredWidth + contentLeft, contentContainer.measuredHeight + paddingTop
            )
            initScrollX = 0
        } else {
            contentContainer.layout(
                paddingLeft, paddingTop,
                contentContainer.measuredWidth + paddingLeft, contentContainer.measuredHeight + paddingTop
            )
            val coverLeft = paddingLeft + contentContainer.measuredWidth
            coverCard.layout(
                coverLeft, paddingTop,
                coverCard.measuredWidth + coverLeft, coverCard.measuredHeight + paddingTop
            )
            initScrollX = contentContainer.measuredWidth + paddingLeft
        }
        contentScrollView = contentContainer.getChildAt(0) as? HorizontalScrollView
        contentScrollView?.let { contentWidth = contentTotalWidth(it) }
        if (isFullScroll) {
            contentScrollView?.fullScroll(if (isLeftToRight) View.FOCUS_LEFT else View.FOCUS_RIGHT)
        }
        if (isInitScroll) {
            scrollTo(initScrollX, 0)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)
        var totalWidth = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            totalWidth += child.measuredWidth
        }
        setMeasuredDimension(totalWidth, heightSize)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        val listener = offsetListener ?: return
        val bound = paddingLeft + (getChildAt(0)?.measuredWidth ?: 0)
        listener.onOffsetChanged(
            if (isLeftToRight) 1.0f - (l * 1.0f / bound) else l * 1.0f / bound
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (velocityTracker == null) {
            velocityTracker = VelocityTracker.obtain()
        }
        velocityTracker?.addMovement(event)
        when (event.action) {
            MotionEvent.ACTION_UP -> {
                Log.d("SlideView", "ACTION_UP ")
                Log.d("SlideView", "mXOffset $offsetX")
                velocityTracker?.computeCurrentVelocity(1000)
                settle((velocityTracker?.xVelocity ?: 0f).toInt())
            }
            MotionEvent.ACTION_MOVE -> {
                val rawX = event.rawX.toInt()
                offsetX = rawX - downRawX
                moveBy((offsetX * 1.0f).toInt())
                downRawX = rawX
            }
        }
        return true
    }

    /** 原 setFullScroll(boolean)。 */
    fun setFullScroll(full: Boolean) {
        isFullScroll = full
    }

    /** 原 setInitScroll(boolean)。 */
    fun setInitScroll(init: Boolean) {
        isInitScroll = init
    }

    /** 原 setLeftToRight(boolean)：同时重置左右滑动方向。 */
    fun setLeftToRight(leftToRight: Boolean) {
        isLeftToRight = leftToRight
        isScrollToLeft = isLeftToRight
        isScrollToRight = !isLeftToRight
    }

    /** 原 setOnOffsetChangedOListener(a)（原方法名带多余 O）。 */
    fun setOnOffsetChangedListener(listener: OnOffsetChangedListener?) {
        offsetListener = listener
    }
}
