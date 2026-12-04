package app.errang.com.poems.screenlocker.widget

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.BounceInterpolator
import android.view.animation.LinearInterpolator
import android.widget.Scroller

/**
 * 锁屏解锁滑动封面（jadx 蓝本：screenlocker/widget/LockSlideCoverView.java）。
 *
 * 双向滑动：竖排（上滑解锁）与横排（右滑解锁）；偏移回调同时带「是否松手」
 *（原 a.a(float, boolean)），锁屏页据此做尺寸细节（阴影/心跳/关闭）。
 *
 * 混淆成员对照：a→scroller；b→downRawX；c→downRawY；d→offset；e→contextRef；
 * f→screenWidth；g→screenHeight；h→actionUp（a() 取）；i→velocityTracker；
 * j→offsetListener；k→verticalScroll。
 */
class LockSlideCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    /** 原接口 a：偏移回调（factor 1=滑满，isActionUp=是否松手）。 */
    fun interface OnOffsetChangedListener {
        fun onOffsetChanged(factor: Float, isActionUp: Boolean)
    }

    protected var scroller: Scroller = Scroller(context)
    protected var downRawX: Int = 0
    protected var downRawY: Int = 0
    protected var offset: Int = 0

    private val contextRef: Context = context
    private var screenWidth: Int = 0
    private var screenHeight: Int = 0
    private var actionUp: Boolean = false
    private var velocityTracker: VelocityTracker? = null
    private var offsetListener: OnOffsetChangedListener? = null
    private var verticalScroll: Boolean = true

    init {
        screenWidth = (contextRef.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.width
        screenHeight = (contextRef.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.height
        scroller = Scroller(contextRef)
    }

    /** 原 a(dx, velocity)：按滑动方向锁道（1.732 与方向判定同原版）。 */
    private fun pickDelta(dx: Int, dy: Int): Int {
        var x = dx
        var y = dy
        if (!verticalScroll) {
            val t = x
            x = y
            y = t
        }
        if (x != 0) {
            if (x == 0) return 0
            if (kotlin.math.abs(y.toDouble() / x) <= (if (verticalScroll) 1.0 else 1.732)) return 0
        }
        return y
    }

    private fun pickVelocity(xVelocity: Int, yVelocity: Int): Int {
        var x = xVelocity
        var y = yVelocity
        if (!verticalScroll) {
            val t = x
            x = y
            y = t
        }
        if (x == 0 || (x != 0 && kotlin.math.abs(y.toDouble() / x) > 1.732)) return y
        return 0
    }

    /** 原 c(int)：横滑松手吸附。 */
    private fun settleHorizontal(velocity: Int) {
        val scrollX = scrollX
        Log.d("SlideView", "getScrollX() $scrollX velocity $velocity")
        val isPastHalf = kotlin.math.abs(scrollX) - screenWidth / 2 >= 0
        val delta = if (velocity < 0 && (velocity < -3000 || !isPastHalf) ||
            velocity >= 0 && (velocity <= 3000 && !isPastHalf)
        ) {
            -scrollX
        } else {
            -screenWidth - scrollX
        }
        scroller = Scroller(
            contextRef,
            if (delta + scrollX == 0) BounceInterpolator() else LinearInterpolator(),
            false
        )
        scroller.startScroll(scrollX, scrollY, delta, 0, 1000)
        invalidate()
    }

    /** 原 d(int)：竖滑松手吸附。 */
    private fun settleVertical(velocity: Int) {
        val scrollY = scrollY
        Log.d("SlideView", "getScrollY() $scrollY velocity $velocity")
        val isPastHalf = kotlin.math.abs(scrollY) - screenHeight / 2 >= 0
        val delta = if (velocity > 0 && (velocity > 2500 || !isPastHalf) ||
            velocity <= 0 && (velocity >= -2500 && !isPastHalf)
        ) {
            -scrollY
        } else {
            screenHeight - scrollY
        }
        val interpolator: android.view.animation.Interpolator = if (delta + scrollY == 0) BounceInterpolator() else LinearInterpolator()
        scroller = Scroller(contextRef, interpolator, false)
        scroller.startScroll(scrollX, scrollY, 0, delta, if (delta + scrollY == 0) 1000 else 500)
        invalidate()
    }

    /** 原 b(int)：按滑动方向分流吸附。 */
    private fun settle(velocity: Int) {
        if (verticalScroll) settleVertical(velocity) else settleHorizontal(velocity)
    }

    /** 原 a(int)：拖动位移（竖排 scrollY 0..screenHeight，横排 scrollX -screenWidth..0）。 */
    protected fun moveBy(rawDelta: Int) {
        if (verticalScroll) {
            Log.d("SlideView", "distance $rawDelta  getScrollY() $scrollY")
            val scrollY = scrollY
            if (scrollY < 0 || scrollY > screenHeight) return
            var delta = rawDelta
            if (delta > scrollY) delta = scrollY
            scrollBy(0, -delta)
            return
        }
        Log.d("SlideView", "distance $rawDelta  getScrollX() $scrollX")
        val scrollX = scrollX
        if (scrollX > 0 || scrollX < -screenWidth) return
        var delta = rawDelta
        if (delta < scrollX) delta = scrollX
        scrollBy(-delta, 0)
    }

    /** 原 a()：是否已松手（供 Activity 控制 tv_unlock_tip 显隐与阴影）。 */
    fun isActionUp(): Boolean = actionUp

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.currX, scroller.currY)
            postInvalidate()
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val child = getChildAt(0)
        val paddingTop = paddingTop
        val paddingLeft = paddingLeft
        child.layout(
            paddingLeft, paddingTop,
            child.measuredWidth + paddingLeft, child.measuredHeight + paddingTop
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = MeasureSpec.getSize(heightMeasureSpec)
        var totalWidth = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            totalWidth += child.measuredWidth
        }
        setMeasuredDimension(totalWidth, height)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        val dx = l - oldl
        val dy = t - oldt
        Log.d("SlideView", "l - oldl $dx  t - oldt $dy")
        val factor: Float
        val total: Int
        if (verticalScroll) {
            factor = t * 1.0f
            total = screenHeight
        } else {
            factor = l * 1.0f
            total = screenWidth
        }
        offsetListener?.onOffsetChanged(factor / total, dx < 0 || dy > 0)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
        velocityTracker?.addMovement(event)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                actionUp = false
                downRawX = event.rawX.toInt()
                downRawY = event.rawY.toInt()
            }
            MotionEvent.ACTION_UP -> {
                actionUp = true
                velocityTracker?.computeCurrentVelocity(1000)
                settle(pickVelocity(velocityTracker?.xVelocity?.toInt() ?: 0, velocityTracker?.yVelocity?.toInt() ?: 0))
                if ((scrollX == 0 || scrollY == 0)) {
                    offsetListener?.onOffsetChanged(0.0f, false)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val rawX = event.rawX.toInt()
                val rawY = event.rawY.toInt()
                offset = pickDelta(rawX - downRawX, rawY - downRawY)
                moveBy((offset * 1.1f).toInt())
                downRawX = rawX
                downRawY = rawY
            }
        }
        return true
    }

    fun setOnOffsetChangedListener(listener: OnOffsetChangedListener?) {
        offsetListener = listener
    }

    fun setVerticalScroll(vertical: Boolean) {
        verticalScroll = vertical
    }
}
