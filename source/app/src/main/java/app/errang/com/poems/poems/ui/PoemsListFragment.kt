package app.errang.com.poems.poems.ui

import android.os.Bundle
import android.util.DisplayMetrics
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.ListRevealAnimator
import app.errang.com.poems.core.event.AppBarOffsetEvent
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FilterChangedEvent
import app.errang.com.poems.core.event.ScrollEvent
import app.errang.com.poems.core.setting.FilterSettings
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.poems.activity.PoemDetailVerticalActivity
import app.errang.com.poems.poems.activity.PoemdetailHorienActivity
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.presenter.PoemsListPresenter
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.RefreshAndLoadRecyclerView
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase
import kotlin.math.abs

/**
 * 首页「诗文」列表（jadx 蓝本：app/errang/com/poems/poems/b/b.java）。
 *
 * 支持下拉刷新、上拉加载、筛选变更、滚动事件上报与详情共享元素跳转。
 *
 * 原 onResume/onPause 的友盟页面统计 um_041 已退役。
 */
class PoemsListFragment : BasePoemFragment(),
    PoemsListPresenter.View,
    RefreshAndLoadViewBase.OnRefreshListener,
    RefreshAndLoadViewBase.OnLoadListener {

    private var presenter: PoemsListPresenter? = null
    private var params: MutableMap<String, Any> = HashMap()
    private var nextPage = 1
    private var selectedContainer: ViewGroup? = null

    private var emptyView: TextView? = null
    private var refreshView: RefreshAndLoadRecyclerView? = null
    private var recyclerView: RecyclerView? = null
    private var revealAnimator: ListRevealAnimator? = null
    private var adapter: PoemsListAdapter? = null
    private var poemList: MutableList<Poem> = ArrayList()

    private var touchDownY = 0f
    private var touchVelocity = 0
    private var velocityTracker: VelocityTracker? = null

    private val filterHandler: (FilterChangedEvent) -> Unit = { event ->
        if (event.value == TAG) {
            params["c"] = FilterSettings.poemCategory
            params["t"] = FilterSettings.poemType
            params["xstr"] = FilterSettings.poemExtra
            refreshView?.startRefresh()
        }
    }

    private val appBarHandler: (AppBarOffsetEvent) -> Unit = { event ->
        if (refreshView?.isRefreshing() != true) {
            refreshView?.setCanRefresh(event.offset == 0)
        }
    }

    override fun layoutId(): Int = R.layout.frag_poems_poemslist

    override fun initView() {
        val view = view ?: return
        val activity = activity ?: return

        poemList = ArrayList()
        params = HashMap()
        params["c"] = FilterSettings.poemCategory
        params["t"] = FilterSettings.poemType
        params["xstr"] = FilterSettings.poemExtra

        emptyView = view.findViewById(R.id.tv_empty)
        refreshView = view.findViewById(R.id.rlrv_list)
        refreshView?.setOnRefreshListener(this)
        refreshView?.setOnLoadListener(this)

        recyclerView = view.findViewById(R.id.rv_list)
        recyclerView?.layoutManager = GridLayoutManager(activity, 1)
        recyclerView?.let { rv ->
            // v320：条目入场/退场动画由 ListRevealAnimator 统一驱动，关掉默认淡入避免叠加。
            rv.itemAnimator = null
            revealAnimator = ListRevealAnimator(rv)
        }

        presenter = PoemsListPresenter(activity, this)
        refreshView?.startRefresh()

        EventHub.register(FilterChangedEvent::class.java, filterHandler)
        EventHub.register(AppBarOffsetEvent::class.java, appBarHandler)

        recyclerView?.setOnTouchListener { _, event ->
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
            velocityTracker?.addMovement(event)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownY = event.rawY
                    // v213：手指按下立即终止「回顶」动画，可随时接管列表。
                    recyclerView?.stopScroll()
                }
                MotionEvent.ACTION_MOVE -> EventHub.post(
                    ScrollEvent(TAG, (event.rawY - touchDownY).toInt(), 0, false)
                )
                MotionEvent.ACTION_UP -> {
                    velocityTracker?.computeCurrentVelocity(1000)
                    touchVelocity = abs((velocityTracker?.yVelocity ?: 0f).toInt())
                    AppLog.d("MainActivity", "y_down is : $touchDownY")
                    EventHub.post(
                        ScrollEvent(TAG, (event.rawY - touchDownY).toInt(), touchVelocity, true)
                    )
                }
            }
            false
        }
    }

    /** v320：切换 Tab 时整屏条目依次滑入。 */
    fun playRevealAnimation() {
        revealAnimator?.playReveal()
    }

    /** v213：点击「诗文」Tab 快速回到列表顶部；动画可被手指按下打断。 */
    fun scrollToTopFast() {
        val rv = recyclerView ?: return
        val manager = rv.layoutManager as? LinearLayoutManager ?: return
        rv.stopScroll()
        val scroller = object : LinearSmoothScroller(rv.context) {
            override fun getVerticalSnapPreference(): Int = SNAP_TO_START

            override fun calculateDtToFit(
                viewStart: Int, viewEnd: Int, boxStart: Int, boxEnd: Int, snapPreference: Int
            ): Int = boxStart - viewStart

            override fun calculateSpeedPerPixel(displayMetrics: DisplayMetrics): Float =
                25f / displayMetrics.densityDpi * 0.35f
        }
        scroller.targetPosition = 0
        manager.startSmoothScroll(scroller)
    }

    override fun showPoem(poem: Poem) {
        LoadingUtils.dismiss()
        val activity = activity as? AppCompatActivity ?: return
        val container = selectedContainer ?: return
        val shared = arrayOf<Pair<View, String>>(
            container.findViewById<View>(R.id.iv_poem_author_header) to
                activity.getString(R.string.transition_string_author_header),
            container.findViewById<View>(R.id.tv_poem_author) to
                activity.getString(R.string.transition_string_author_name),
            container.findViewById<View>(R.id.tv_poem_title) to
                activity.getString(R.string.transition_string_poem_name)
        )
        if (ReadSettings.isVertical) {
            PoemDetailVerticalActivity.start(activity, poem, shared)
        } else {
            PoemdetailHorienActivity.start(activity, poem, shared)
        }
    }

    override fun onLoadFailed(message: String) {
        refreshView?.showFailedHint()
    }

    override fun onData(list: List<Poem>, page: Int) {
        val empty = emptyView ?: return
        if (list.isEmpty()) {
            if (page == 1) {
                refreshView?.endRefresh()
                empty.visibility = View.VISIBLE
            } else {
                refreshView?.endLoadMore()
                refreshView?.showCompletedHint()
                empty.visibility = View.GONE
                nextPage += 1
            }
            return
        }
        empty.visibility = View.GONE
        if (page == 1) {
            poemList = list.toMutableList()
            val newAdapter = PoemsListAdapter(R.layout.item_frag_poemslist, poemList)
            newAdapter.setOnItemClickListener(object : BaseRecyclerAdapter.OnItemClickListener {
                override fun onItemClick(
                    adapter: BaseRecyclerAdapter<*>,
                    view: View,
                    position: Int
                ) {
                    if (view.id == R.id.iv_poem_author_header || view.id != R.id.rl_poem) return
                    val poem = (adapter as PoemsListAdapter).getItem(position) ?: return
                    // 原 um_007 统计点（友盟退役）
                    selectedContainer = view.parent as? ViewGroup
                    val listPresenter = presenter ?: return
                    val context = activity ?: return
                    listPresenter.loadDetail(context, poem.idnew ?: return)
                }
            })
            adapter = newAdapter
            recyclerView?.adapter = newAdapter
            refreshView?.endRefresh()
            nextPage = 2
        } else {
            val start = poemList.size
            poemList.addAll(list)
            adapter?.notifyItemRangeInserted(start, list.size)
            refreshView?.endLoadMore()
            nextPage += 1
        }
    }

    override fun showMessage(message: String) {
        LoadingUtils.dismiss()
        val context = activity ?: return
        ToastUtils.show(context, message)
    }

    override fun onRefresh() {
        refreshView?.postDelayed({
            params["page"] = 1
            presenter?.load(params)
        }, 200L)
    }

    override fun onLoadMore() {
        params["page"] = nextPage
        presenter?.load(params)
    }

    override fun onDestroy() {
        EventHub.unregister(FilterChangedEvent::class.java, filterHandler)
        EventHub.unregister(AppBarOffsetEvent::class.java, appBarHandler)
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "PoemsListFragment"

        /** 原静态 c(Bundle)。 */
        @JvmStatic
        fun newInstance(args: Bundle?): PoemsListFragment = PoemsListFragment().apply {
            arguments = args ?: Bundle()
        }
    }
}
