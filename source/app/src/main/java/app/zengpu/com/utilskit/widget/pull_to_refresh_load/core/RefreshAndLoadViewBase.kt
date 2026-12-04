package app.zengpu.com.utilskit.widget.pull_to_refresh_load.core

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.Scroller
import android.widget.TextView
import com.ShiWen.R
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 下拉刷新 / 上拉加载容器基类（jadx 蓝本：
 * app/zengpu/com/utilskit/widget/pull_to_refresh_load/core/RefreshAndLoadViewBase.java）。
 *
 * 子 View 固定顺序：0 = 刷新头，1 = 加载尾，2 = 内容。基类在构造时先插入头/尾，
 * XML 中的内容视图随后加入，因此索引与蓝本一致。
 */
abstract class RefreshAndLoadViewBase<T : View> @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    /** 头/尾文案与配色（原静态内部类 a）。 */
    class Style {
        var headerBg = 0
        var headerTextColor = 0
        var headerTextSize = 0
        var footerBg = 0
        var footerTextColor = 0
        var footerTextSize = 0
        var refreshFailedText: String = ""
        var refreshDoneText: String = ""
        var loadFailedText: String = ""
        var noMoreText: String = ""

        fun headerBg(color: Int) = apply { headerBg = color }
        fun headerText(color: Int) = apply { headerTextColor = color }
        fun headerTextSize(size: Int) = apply { headerTextSize = size }
        fun footerBg(color: Int) = apply { footerBg = color }
        fun footerText(color: Int) = apply { footerTextColor = color }
        fun footerTextSize(size: Int) = apply { footerTextSize = size }

        /** 原 a(String) */
        fun refreshFailed(text: String) = apply { refreshFailedText = text }

        /** 原 b(String) */
        fun refreshDone(text: String) = apply { refreshDoneText = text }

        /** 原 c(String) */
        fun loadFailed(text: String) = apply { loadFailedText = text }

        /** 原 d(String) */
        fun noMore(text: String) = apply { noMoreText = text }
    }

    interface OnLoadListener {
        /** 原 b.d()：触发加载更多。 */
        fun onLoadMore()
    }

    interface OnRefreshListener {
        /** 原 c.c()：触发刷新。 */
        fun onRefresh()
    }

    protected var scroller: Scroller = Scroller(context)
    protected lateinit var headerView: View
    protected lateinit var footerView: View
    protected var deltaY = 0

    /** 触摸滑动阈值（原 e）。 */
    protected var touchSlop = 0
    protected var contentView: T? = null

    /** 刷新头高度（原 g）。 */
    protected var headerHeight = 0
    private var downY = 0
    private var footerHeight = 0

    protected var isLoading = false
    protected var refreshingState = false
    protected lateinit var refreshText: TextView
    protected lateinit var refreshProgress: ProgressBar
    protected lateinit var loadText: TextView
    protected lateinit var loadProgress: ProgressBar
    protected var showHeaderHeight = 0
    protected var refreshListener: OnRefreshListener? = null
    protected var loadListener: OnLoadListener? = null
    protected val contextRef: Context = context

    private val screenHeight = resources.displayMetrics.heightPixels
    private var refreshingAnim = false
    private var loadingAnim = false
    private var canRefresh = true
    private var canLoad = true
    private var status = 0
    private var style: Style = createDefaultStyle()

    private val headerFooterClickListener = OnClickListener { view ->
        when (view.id) {
            R.id.pull_to_refresh_text -> startRefresh()
            R.id.pull_to_loading_text -> startLoading()
        }
    }

    init {
        showHeaderHeight = screenHeight / 5
        footerHeight = screenHeight / 5
        touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        style = createDefaultStyle()
        initHeaderFooter(context)
    }

    private fun initHeaderFooter(context: Context) {
        headerView = LayoutInflater.from(context).inflate(R.layout.pull_to_refresh_header, this, false)
        headerView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, showHeaderHeight)
        headerView.setPadding(0, showHeaderHeight / 2, 0, 0)
        addView(headerView)
        refreshText = headerView.findViewById(R.id.pull_to_refresh_text)
        refreshProgress = headerView.findViewById(R.id.pull_to_refresh_progress)

        footerView = LayoutInflater.from(context).inflate(R.layout.pull_to_refresh_footer, this, false)
        footerView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, footerHeight)
        footerView.setPadding(0, 0, 0, footerHeight / 2)
        addView(footerView)
        loadProgress = footerView.findViewById(R.id.pull_to_loading_progress)
        loadText = footerView.findViewById(R.id.pull_to_loading_text)
        applyStyle(style)
    }

    /** 原 n()：回弹刷新头。 */
    private fun bounceHeader() {
        val scrollY = scrollY
        if (scrollY <= headerHeight / 2) {
            scroller.startScroll(scrollX, scrollY, 0, headerView.paddingTop - scrollY)
            status = 3
        } else {
            scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
            status = 0
        }
        invalidate()
    }

    /** 原 o()：回弹加载尾。 */
    private fun bounceFooter() {
        val scrollY = scrollY
        if (scrollY >= showHeaderHeight + footerHeight / 2) {
            scroller.startScroll(
                scrollX, scrollY, 0,
                (showHeaderHeight + footerView.paddingBottom) - scrollY
            )
            status = 6
        } else {
            scroller.startScroll(scrollX, scrollY, 0, showHeaderHeight - scrollY)
            status = 0
        }
        invalidate()
    }

    /** 原 p()：进入加载更多。 */
    private fun startLoading() {
        loadText.visibility = View.INVISIBLE
        loadProgress.visibility = View.VISIBLE
        scrollTo(0, headerHeight + footerHeight / 2)
        status = 6
        finishPullAndLoad()
    }

    /** 原 a()：内容视图完成布局后的回调。 */
    protected abstract fun onInitContentView()

    /** 原 a(int)：拖动位移。 */
    protected fun moveBy(rawDelta: Int) {
        if (refreshingState && status != 6) {
            val scrollY = scrollY
            if ((rawDelta > 0 && scrollY - rawDelta > paddingTop) ||
                (rawDelta < 0 && scrollY - rawDelta <= headerHeight)
            ) {
                scrollBy(0, -rawDelta)
            }
            val current = scrollY
            val half = headerHeight / 2
            if (current > 0 && current < half) {
                status = 2
            } else if (current > 0 && current > half && current < headerHeight) {
                status = 1
            } else if (current > 0 && current >= headerHeight) {
                status = 0
            }
            AppLog.d("RefreshAndLoadViewBase1", "curY refresh  is: $current")
        }
        if (isLoading && status != 3) {
            val offset = scrollY - showHeaderHeight
            AppLog.d("RefreshAndLoadViewBase", "上拉加载 curY is: $offset")
            AppLog.d("RefreshAndLoadViewBase", "上拉加载 distance is: $rawDelta")
            if ((rawDelta > 0 && offset - rawDelta > 0) ||
                (rawDelta < 0 && offset - rawDelta <= footerHeight)
            ) {
                scrollBy(0, -rawDelta)
            }
            val current = scrollY - showHeaderHeight
            val half = headerHeight / 2
            if (current > 0 && current < half) {
                status = 4
            } else if (current > 0 && current > half) {
                status = 5
            }
        }
        refreshText.visibility = View.INVISIBLE
        refreshProgress.visibility = View.VISIBLE
        loadText.visibility = View.INVISIBLE
        loadProgress.visibility = View.VISIBLE
    }

    /** 原 a(a)：应用头尾样式。 */
    protected fun applyStyle(style: Style) {
        this.style = style
        headerView.setBackgroundColor(style.headerBg)
        refreshText.setTextColor(style.headerTextColor)
        refreshText.textSize = style.headerTextSize.toFloat()
        footerView.setBackgroundColor(style.footerBg)
        loadText.setTextColor(style.footerTextColor)
        loadText.textSize = style.footerTextSize.toFloat()
    }

    /** 原 b()：内容是否在顶部。 */
    protected abstract fun isAtTop(): Boolean

    /** 原 c()：内容是否在底部。 */
    protected abstract fun isAtBottom(): Boolean

    /** 原 d()：是否已无更多数据。 */
    protected abstract fun isNoMoreData(): Boolean

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.currX, scroller.currY)
            postInvalidate()
        }
    }

    protected open fun createDefaultStyle(): Style = Style()
        .headerBg(-256)
        .headerText(-16777216)
        .headerTextSize(16)
        .footerBg(-256)
        .footerText(-16777216)
        .footerTextSize(16)
        .refreshFailed("刷新失败，点击重新刷新")
        .refreshDone("数据已最新")
        .loadFailed("加载失败，点击重新加载")
        .noMore("没有更多了")

    /** 原 f()：结束回弹并触发刷新回调。 */
    protected fun finishPullAndRefresh() {
        bounceHeader()
        if (status != 3) return
        refreshListener?.onRefresh()
    }

    /** 原 g()：结束回弹并触发加载回调。 */
    protected fun finishPullAndLoad() {
        bounceFooter()
        if (status != 6) return
        loadListener?.onLoadMore()
    }

    /** 原 h()：收起刷新头。 */
    fun endRefresh() {
        scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
        invalidate()
        refreshingAnim = false
        status = 0
        refreshText.setOnClickListener(null)
    }

    /** 原 i()：收起加载尾。 */
    fun endLoadMore() {
        scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
        invalidate()
        loadingAnim = false
        status = 0
        loadText.setOnClickListener(null)
    }

    /** 原 j()：刷新/加载完成提示。 */
    fun showCompletedHint() {
        var target: TextView
        if (status != 3) {
            if (status == 6) {
                loadText.text = style.noMoreText
                loadText.visibility = View.VISIBLE
                loadProgress.visibility = View.INVISIBLE
                loadingAnim = false
            }
            postDelayed({
                scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
                status = 0
                invalidate()
                refreshText.visibility = View.INVISIBLE
                refreshProgress.visibility = View.VISIBLE
                loadText.visibility = View.INVISIBLE
                loadProgress.visibility = View.VISIBLE
            }, 1000L)
        }
        refreshText.text = style.refreshDoneText
        refreshText.visibility = View.VISIBLE
        refreshProgress.visibility = View.INVISIBLE
        refreshingAnim = false
        target = refreshText
        target.setOnClickListener(null)
        postDelayed({
            scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
            status = 0
            invalidate()
            refreshText.visibility = View.INVISIBLE
            refreshProgress.visibility = View.VISIBLE
            loadText.visibility = View.INVISIBLE
            loadProgress.visibility = View.VISIBLE
        }, 1000L)
    }

    /** 原 k()：刷新/加载失败提示，点击可重试。 */
    fun showFailedHint() {
        if (status == 3) {
            refreshProgress.visibility = View.INVISIBLE
            refreshText.visibility = View.VISIBLE
            refreshText.text = style.refreshFailedText
            refreshingAnim = true
        } else if (status == 6) {
            loadProgress.visibility = View.INVISIBLE
            loadText.visibility = View.VISIBLE
            loadText.text = style.loadFailedText
            loadingAnim = true
        }
        status = 0
        refreshText.setOnClickListener(headerFooterClickListener)
        loadText.setOnClickListener(headerFooterClickListener)
    }

    /** 原 l()：进入刷新态。 */
    fun startRefresh() {
        refreshText.visibility = View.INVISIBLE
        refreshProgress.visibility = View.VISIBLE
        scrollTo(0, headerHeight / 2)
        status = 3
        finishPullAndRefresh()
    }

    /** 原 m()：是否正在刷新。 */
    fun isRefreshing(): Boolean = status == 3

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> downY = ev.rawY.toInt()
            MotionEvent.ACTION_MOVE -> {
                deltaY = ev.rawY.toInt() - downY
                if (refreshingAnim && deltaY < -2) {
                    scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
                    invalidate()
                    status = 0
                    refreshText.visibility = View.INVISIBLE
                    refreshProgress.visibility = View.VISIBLE
                    refreshingAnim = false
                }
                if (loadingAnim && deltaY >= 2) {
                    scroller.startScroll(scrollX, scrollY, 0, headerHeight - scrollY)
                    invalidate()
                    status = 0
                    loadText.visibility = View.INVISIBLE
                    loadProgress.visibility = View.VISIBLE
                    loadingAnim = false
                }
                if (isAtTop() && deltaY > touchSlop) {
                    isLoading = false
                    footerView.visibility = if (isNoMoreData()) View.GONE else View.VISIBLE
                    if (canRefresh) {
                        refreshingState = true
                        return true
                    }
                    refreshingState = false
                    return false
                }
                if (isAtBottom() && deltaY < -touchSlop) {
                    refreshingState = false
                    if (isNoMoreData()) {
                        footerView.visibility = View.GONE
                        isLoading = false
                    } else {
                        footerView.visibility = View.VISIBLE
                        isLoading = true
                    }
                    if (!canLoad || isNoMoreData()) {
                        footerView.visibility = View.GONE
                        isLoading = false
                    } else {
                        footerView.visibility = View.VISIBLE
                        isLoading = true
                    }
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> Unit
        }
        return false
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val paddingTop = paddingTop
        val paddingLeft = paddingLeft
        val header = getChildAt(0)
        val footer = getChildAt(1)
        val content = getChildAt(2)
        header.layout(paddingLeft, paddingTop, header.measuredWidth + paddingLeft, header.measuredHeight + paddingTop)
        var top = paddingTop + header.measuredHeight
        content.layout(paddingLeft, top, content.measuredWidth + paddingLeft, content.measuredHeight + top)
        top += content.measuredHeight
        footer.layout(paddingLeft, top, footer.measuredWidth + paddingLeft, footer.measuredHeight + top)
        onInitContentView()
        headerHeight = headerView.measuredHeight + paddingTop
        scrollTo(0, headerHeight)
        footerView.visibility = if (isNoMoreData()) View.GONE else View.VISIBLE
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

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_UP -> {
                AppLog.d("RefreshAndLoadViewBase1", "mCurrentStatus ACTION_UP  is: $status")
                if (refreshingState && status != 6 && status != 3) finishPullAndRefresh()
                if (isLoading && status != 3 && status != 6) finishPullAndLoad()
            }
            MotionEvent.ACTION_MOVE -> {
                AppLog.d("RefreshAndLoadViewBase1", "mCurrentStatus ACTION_MOVE  is: $status")
                AppLog.d("RefreshAndLoadViewBase1", "mCurrentStatus isTop  is: ${isAtTop()}")
                val rawY = event.rawY.toInt()
                deltaY = rawY - downY
                if (status != 3 || deltaY < 0) {
                    if (status != 6 || deltaY > 0) {
                        moveBy(deltaY * 8 / 10)
                        downY = rawY
                    }
                }
            }
        }
        return false
    }

    fun setCanLoad(can: Boolean) {
        canLoad = can
    }

    fun setCanRefresh(can: Boolean) {
        canRefresh = can
    }

    fun setOnLoadListener(listener: OnLoadListener?) {
        loadListener = listener
    }

    fun setOnRefreshListener(listener: OnRefreshListener?) {
        refreshListener = listener
    }
}
