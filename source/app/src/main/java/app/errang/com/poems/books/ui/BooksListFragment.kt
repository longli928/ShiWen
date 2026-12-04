package app.errang.com.poems.books.ui

import android.os.Bundle
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.books.activity.BookDetailHorienActivity
import app.errang.com.poems.books.activity.BookDetailVerticalActivity
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.books.model.BookBaseInfo
import app.errang.com.poems.books.presenter.BooksListPresenter
import app.errang.com.poems.core.event.AppBarOffsetEvent
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FilterChangedEvent
import app.errang.com.poems.core.event.ScrollEvent
import app.errang.com.poems.core.setting.FilterSettings
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.poems.ui.BasePoemFragment
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.RefreshAndLoadRecyclerView
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase
import kotlin.math.abs

/**
 * 首页「典籍」列表（jadx 蓝本：books/b/b.java）。
 */
class BooksListFragment : BasePoemFragment(),
    BooksListPresenter.View,
    RefreshAndLoadViewBase.OnRefreshListener,
    RefreshAndLoadViewBase.OnLoadListener {

    private var presenter: BooksListPresenter? = null
    private var params: MutableMap<String, Any> = HashMap()
    private var nextPage = 1
    private var selectedContainer: ViewGroup? = null

    private var emptyView: TextView? = null
    private var refreshView: RefreshAndLoadRecyclerView? = null
    private var recyclerView: RecyclerView? = null
    private var adapter: BooksListAdapter? = null
    private var bookList: MutableList<BookBaseInfo> = ArrayList()

    private var touchDownY = 0f
    private var touchVelocity = 0
    private var velocityTracker: VelocityTracker? = null

    private val filterHandler: (FilterChangedEvent) -> Unit = { event ->
        if (event.value == TAG) {
            params["type"] = FilterSettings.bookType
            refreshView?.startRefresh()
        }
    }

    private val appBarHandler: (AppBarOffsetEvent) -> Unit = { event ->
        if (refreshView?.isRefreshing() != true) {
            refreshView?.setCanRefresh(event.offset == 0)
        }
    }

    override fun layoutId(): Int = R.layout.frag_books_bookslist

    override fun initView() {
        val view = view ?: return
        val activity = activity ?: return

        bookList = ArrayList()
        params = HashMap()
        params["type"] = FilterSettings.bookType

        emptyView = view.findViewById(R.id.tv_empty)
        refreshView = view.findViewById(R.id.rlrv_list)
        refreshView?.setOnRefreshListener(this)
        refreshView?.setOnLoadListener(this)

        recyclerView = view.findViewById(R.id.rv_list)
        recyclerView?.layoutManager = GridLayoutManager(activity, 1)

        presenter = BooksListPresenter(activity, this)
        refreshView?.startRefresh()

        EventHub.register(FilterChangedEvent::class.java, filterHandler)
        EventHub.register(AppBarOffsetEvent::class.java, appBarHandler)

        recyclerView?.setOnTouchListener { _, event ->
            if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
            velocityTracker?.addMovement(event)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> touchDownY = event.rawY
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

    override fun showBook(book: Book) {
        LoadingUtils.dismiss()
        val activity = activity as? AppCompatActivity ?: return
        val container = selectedContainer ?: return
        val shared = arrayOf<Pair<View, String>>(
            container.findViewById<View>(R.id.tv_book_name) to
                activity.getString(R.string.transition_string_poem_name),
            container.findViewById<View>(R.id.tv_book_author) to
                activity.getString(R.string.transition_string_author_name)
        )
        if (ReadSettings.isVertical) {
            BookDetailVerticalActivity.start(activity, book, shared)
        } else {
            BookDetailHorienActivity.start(activity, book, shared)
        }
    }

    override fun onData(list: List<BookBaseInfo>, page: Int) {
        val empty = emptyView ?: return
        if (list.isEmpty()) {
            if (page == 1) {
                refreshView?.endRefresh()
                empty.visibility = View.VISIBLE
            } else {
                refreshView?.showCompletedHint()
                empty.visibility = View.GONE
            }
            return
        }
        empty.visibility = View.GONE
        if (page == 1) {
            bookList = list.toMutableList()
            val newAdapter = BooksListAdapter(R.layout.item_frag_bookslist, bookList)
            newAdapter.setOnItemClickListener(object : BaseRecyclerAdapter.OnItemClickListener {
                override fun onItemClick(
                    adapter: BaseRecyclerAdapter<*>,
                    view: View,
                    position: Int
                ) {
                    selectedContainer = view.parent as? ViewGroup
                    val item = (adapter as BooksListAdapter).getItem(position) ?: return
                    val context = activity ?: return
                    presenter?.loadBook(context, item.id)
                }
            })
            adapter = newAdapter
            recyclerView?.adapter = newAdapter
            refreshView?.endRefresh()
            nextPage = 2
        } else {
            val start = bookList.size
            bookList.addAll(list)
            adapter?.notifyItemRangeInserted(start, list.size)
            refreshView?.endLoadMore()
            nextPage += 1
        }
    }

    override fun onLoadFailed(message: String) {
        refreshView?.showFailedHint()
    }

    override fun showMessage(message: String) {
        LoadingUtils.dismiss()
        val context = activity ?: return
        ToastUtils.show(context, message)
    }

    override fun onRefresh() {
        refreshView?.postDelayed({
            params["p"] = 1
            presenter?.load(params)
        }, 200L)
    }

    override fun onLoadMore() {
        params["p"] = nextPage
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
        const val TAG = "BooksListFragment"

        /** 原静态 c(Bundle)。 */
        @JvmStatic
        fun newInstance(args: Bundle?): BooksListFragment = BooksListFragment().apply {
            arguments = args ?: Bundle()
        }
    }
}
