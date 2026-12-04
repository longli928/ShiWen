package app.errang.com.poems.main.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.content.Intent
import android.graphics.PorterDuff
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewAnimationUtils
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.books.activity.BookDetailHorienActivity
import app.errang.com.poems.books.activity.BookDetailVerticalActivity
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.gateway.SearchEntry
import app.errang.com.poems.main.search.SearchItem
import app.errang.com.poems.main.search.SearchPresenter
import app.errang.com.poems.main.search.SearchResultAdapter
import app.errang.com.poems.poems.activity.PoemDetailVerticalActivity
import app.errang.com.poems.poems.activity.PoemdetailHorienActivity
import app.errang.com.poems.poems.model.Poem
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.RefreshAndLoadRecyclerView
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase
import com.ShiWen.R

/**
 * 搜索页（jadx 蓝本：main/activity/SearchActivity.java 全量翻译）。
 *
 * 三种检索类型：按内容（title）/ 按作者（author）/ 按典籍（guwen）。
 * 结果混合诗文、典籍、典籍章节三类条目。
 */
@Suppress("DEPRECATION")
class SearchActivity : BaseActivity(), BaseRecyclerAdapter.OnItemClickListener,
    SearchPresenter.View, RefreshAndLoadViewBase.OnRefreshListener,
    RefreshAndLoadViewBase.OnLoadListener {

    private lateinit var toolbar: Toolbar
    private lateinit var rootLayout: RelativeLayout
    private lateinit var searchLayer: LinearLayout
    private lateinit var statusBar: ImageView
    private lateinit var emptyView: TextView
    private lateinit var editText: EditText
    private lateinit var typeGroup: RadioGroup
    private lateinit var hotGrid: GridView
    private lateinit var emptyGroup: LinearLayout
    private lateinit var fab: ImageButton
    private lateinit var refreshView: RefreshAndLoadRecyclerView
    private lateinit var recyclerView: RecyclerView

    /** 原字段 B：已提交的关键词。 */
    private var keyword: String? = null

    /** 原字段 C：当前点击条目所在容器（共享元素转场用）。 */
    private var selectedContainer: ViewGroup? = null

    /** 原字段 D：当前点击条目。 */
    private var selectedItem: SearchItem? = null

    /** 原字段 E：来源 Tag。 */
    private var searchTag: String? = null

    private var adapter: SearchResultAdapter? = null
    private var items: MutableList<SearchItem> = ArrayList()
    private var presenter: SearchPresenter? = null

    /** 原字段 z：下一页页码。 */
    private var page = 1

    /** 原字段 A：检索类型。 */
    private var searchType = "title"

    /** 原 a(boolean)：FAB 是否可点。 */
    private fun setFabClickable(clickable: Boolean) {
        fab.isClickable = clickable
    }

    /** 原 b(boolean)：搜索菜单图标显隐。 */
    private fun setSearchIconVisible(visible: Boolean) {
        toolbar.menu.findItem(R.id.action_search)?.isVisible = visible
    }

    /** 原 n()：工具栏。 */
    private fun initToolbar() {
        statusBar.layoutParams.height = SystemBarHelper.getStatusBarHeight(this)
        toolbar.title = "搜索"
        toolbar.setTitleTextColor(resources.getColor(R.color.color_poem_title))
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.inflateMenu(R.menu.activity_search)
        setSearchIconVisible(false)
        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_search) {
                showSearchLayer()
            }
            true
        }
        if (Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(
                resources.getColor(R.color.color_poem_title), PorterDuff.Mode.SRC_IN
            )
            toolbar.menu.getItem(0).icon?.setColorFilter(
                resources.getColor(R.color.color_poem_title), PorterDuff.Mode.SRC_IN
            )
        }
    }

    /** 原 o()：控件事件与列表初始化。 */
    private fun initContent() {
        items = ArrayList()
        refreshView.setOnRefreshListener(this)
        refreshView.setOnLoadListener(this)
        recyclerView.layoutManager = GridLayoutManager(this, 1)
        presenter = SearchPresenter(this, this)

        fab.setOnClickListener {
            if (StringUtils.isEmpty(editText.text.toString())) {
                ToastUtils.show(this, "请输入搜索内容")
            } else {
                hideAndSearch()
            }
        }

        typeGroup.setOnCheckedChangeListener { _, checkedId ->
            searchType = when (checkedId) {
                R.id.rb_search_menu_book -> "guwen"
                R.id.rb_search_menu_hanzi -> "author"
                R.id.rb_search_menu_pinyin -> "title"
                else -> return@setOnCheckedChangeListener
            }
        }
    }

    /** 原 w()：按当前关键词发起刷新。 */
    private fun startSearch() {
        if (StringUtils.isEmpty(keyword) || StringUtils.isEmpty(searchType)) return
        refreshView.startRefresh()
    }

    /** 原 x()：展开搜索输入层。 */
    private fun showSearchLayer() {
        searchLayer.visibility = View.VISIBLE
        setSearchIconVisible(false)
        val windowManager = windowManager
        val width = windowManager.defaultDisplay.width
        val height = windowManager.defaultDisplay.height
        if (Build.VERSION.SDK_INT < 21) {
            setFabClickable(true)
            editText.requestFocus()
            return
        }
        val reveal = ViewAnimationUtils.createCircularReveal(
            searchLayer, width, 0, 0f, (height * 3) / 2f
        )
        reveal.interpolator = AccelerateDecelerateInterpolator()
        reveal.duration = 1000L
        reveal.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                setFabClickable(true)
                editText.requestFocus()
            }
        })
        reveal.start()
    }

    /** 原 y()：收起搜索输入层并执行搜索。 */
    private fun hideAndSearch() {
        setFabClickable(false)
        keyword = editText.text.toString()
        hideKeyboard()
        if (Build.VERSION.SDK_INT < 21) {
            searchLayer.visibility = View.GONE
            setSearchIconVisible(true)
            editText.clearFocus()
            startSearch()
            return
        }
        val reveal = ViewAnimationUtils.createCircularReveal(
            searchLayer,
            searchLayer.width / 2,
            searchLayer.height / 2,
            (searchLayer.height * 3) / 2f,
            0f
        )
        reveal.interpolator = AccelerateDecelerateInterpolator()
        reveal.duration = 1000L
        reveal.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                searchLayer.visibility = View.GONE
                setSearchIconVisible(true)
                editText.clearFocus()
                startSearch()
            }
        })
        reveal.start()
    }

    /** 原 z()：收起软键盘。 */
    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    override fun onItemClick(adapter: BaseRecyclerAdapter<*>, view: View, position: Int) {
        val item = items.getOrNull(position) ?: return
        selectedItem = item
        selectedContainer = view.parent as? ViewGroup
        when (item.type) {
            1 -> presenter?.loadPoemDetail(this, item.poem?.idnew)
            2 -> item.bookBaseInfo?.let { presenter?.loadBookDetail(this, it.id) }
            3 -> {
                val bookView = item.bookView ?: return
                val shared = selectedContainer?.findViewById<View>(R.id.tv_book_view_title) ?: return
                if (ReadSettings.isVertical) {
                    BookDetailVerticalActivity.start(this, bookView, shared)
                } else {
                    BookDetailHorienActivity.start(this, bookView, shared)
                }
            }
        }
    }

    override fun showPoem(poem: Poem) {
        LoadingUtils.dismiss()
        if (selectedItem?.type != 1) return
        val container = selectedContainer ?: return
        val shared = arrayOf<Pair<View, String>>(
            container.findViewById<View>(R.id.iv_poem_author_header) to
                getString(R.string.transition_string_author_header),
            container.findViewById<View>(R.id.tv_poem_view_author) to
                getString(R.string.transition_string_author_name),
            container.findViewById<View>(R.id.tv_poem_view_title) to
                getString(R.string.transition_string_poem_name)
        )
        if (ReadSettings.isVertical) {
            PoemDetailVerticalActivity.start(this, poem, shared)
        } else {
            PoemdetailHorienActivity.start(this, poem, shared)
        }
    }

    override fun showBook(book: Book) {
        LoadingUtils.dismiss()
        val shared = selectedContainer?.findViewById<View>(R.id.tv_book_name) ?: return
        if (ReadSettings.isVertical) {
            BookDetailVerticalActivity.start(this, book, shared)
        } else {
            BookDetailHorienActivity.start(this, book, shared)
        }
    }

    override fun onLoadFailed(message: String) {
        refreshView.showFailedHint()
    }

    override fun showMessage(message: String) {
        LoadingUtils.dismiss()
        ToastUtils.show(this, message)
    }

    override fun onData(list: List<SearchItem>, page: Int) {
        if (list.isEmpty()) {
            if (page == 1) {
                refreshView.endRefresh()
                emptyView.visibility = View.VISIBLE
                recyclerView.visibility = View.GONE
                return
            }
            refreshView.showCompletedHint()
            emptyView.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            return
        }
        emptyView.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        if (page == 1) {
            items = list.toMutableList()
            adapter = SearchResultAdapter(this, items).also { it.setOnItemClickListener(this) }
            recyclerView.adapter = adapter
            refreshView.endRefresh()
            this.page = 2
        } else {
            items.addAll(list)
            adapter?.append(list)
            refreshView.endLoadMore()
            this.page = page + 1
        }
    }

    /** 原 c()：下拉刷新。 */
    override fun onRefresh() {
        refreshView.postDelayed(
            { presenter?.search(1, searchType, keyword ?: "") },
            200L
        )
    }

    /** 原 d()：上拉加载更多。 */
    override fun onLoadMore() {
        presenter?.search(page, searchType, keyword ?: "")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        searchTag = intent.getStringExtra("tag")

        toolbar = findViewById(R.id.toolbar)
        rootLayout = findViewById(R.id.rl_root_layout)
        searchLayer = findViewById(R.id.ll_search)
        statusBar = findViewById(R.id.iv_status_bar)
        emptyView = findViewById(R.id.tv_empty)
        editText = findViewById(R.id.et_search_content)
        typeGroup = findViewById(R.id.rg_search_type_menu)
        hotGrid = findViewById(R.id.gv_search_items)
        emptyGroup = findViewById(R.id.ll_empty)
        fab = findViewById(R.id.fab)
        refreshView = findViewById(R.id.rlrv_list)
        recyclerView = findViewById(R.id.rv_list)

        initToolbar()
        initContent()
        SearchEntry.attach(this)
    }

    companion object {
        /** 原静态 a(Context,String)。 */
        @JvmStatic
        fun start(context: Context, fromTag: String?) {
            val intent = Intent(context, SearchActivity::class.java)
            intent.putExtra("tag", fromTag)
            context.startActivity(intent)
        }
    }
}
