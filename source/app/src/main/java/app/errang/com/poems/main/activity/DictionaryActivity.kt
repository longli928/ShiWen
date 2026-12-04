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
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.data.model.DictEntry
import app.errang.com.poems.gateway.DictionaryEntry
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.dictionary.DictEntryAdapter
import app.errang.com.poems.main.dictionary.DictionaryPresenter
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R

/**
 * 古汉语字典（jadx 蓝本：main/activity/DictionaryActivity.java 全量翻译）。
 *
 * 支持按汉字/按拼音检索，结果可直接收藏生字（写入 p.db Guhanzi 表）。
 */
@Suppress("DEPRECATION")
class DictionaryActivity : BaseActivity(), BaseRecyclerAdapter.OnItemClickListener,
    DictionaryPresenter.View {

    private lateinit var toolbar: Toolbar
    private lateinit var rootLayout: RelativeLayout
    private lateinit var searchLayer: FrameLayout
    private lateinit var statusBar: ImageView
    private lateinit var emptyView: TextView
    private lateinit var editText: EditText
    private lateinit var typeGroup: RadioGroup
    private lateinit var fab: ImageButton
    private lateinit var recyclerView: RecyclerView

    private var adapter: DictEntryAdapter? = null
    private var items: List<DictEntry> = ArrayList()
    private var presenter: DictionaryPresenter? = null

    /** 原字段 x：已提交检索词。 */
    private var keyword: String? = null

    /** 原字段 w：检索模式（汉字/拼音）。 */
    private var searchMode = "汉字"

    /** 原字段 y：当前点击下标。 */
    private var selectedIndex = -1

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
        toolbar.title = "古汉语字典"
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
        recyclerView.layoutManager = GridLayoutManager(this, 1)
        presenter = DictionaryPresenter(this)

        fab.setOnClickListener {
            if (StringUtils.isEmpty(editText.text.toString())) {
                ToastUtils.show(this, "请输入检索内容")
            } else {
                hideAndSearch()
            }
        }

        typeGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rb_search_menu_hanzi -> {
                    searchMode = "汉字"
                    editText.hint = "请输入汉字"
                }
                R.id.rb_search_menu_pinyin -> {
                    searchMode = "拼音"
                    editText.hint = "请输入拼音"
                }
            }
        }
    }

    /** 原 w()：执行检索。 */
    private fun startSearch() {
        if (StringUtils.isEmpty(keyword) || StringUtils.isEmpty(searchMode)) return
        presenter?.search(this, dbHelper, keyword ?: "", searchMode)
    }

    /** 原 x()：展开检索输入层。 */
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

    /** 原 y()：收起输入层并检索。 */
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

    /** 原 a(b,View,int)：点击收藏按钮。 */
    override fun onItemClick(adapter: BaseRecyclerAdapter<*>, view: View, position: Int) {
        val entry = items.getOrNull(position) ?: return
        selectedIndex = position
        if (view.isActivated) {
            presenter?.remove(this, entry)
        } else {
            presenter?.add(this, entry)
        }
    }

    override fun onEntries(list: List<DictEntry>) {
        LoadingUtils.dismiss()
        if (list.isEmpty()) {
            emptyView.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            return
        }
        emptyView.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        items = list
        adapter = DictEntryAdapter(R.layout.item_activity_dictionary_hanzi, items)
        adapter?.setOnItemClickListener(this)
        recyclerView.adapter = adapter
    }

    override fun onFavoriteChanged(add: Boolean, success: Boolean) {
        LoadingUtils.dismiss()
        if (success) {
            val entry = items.getOrNull(selectedIndex)
            if (entry != null) {
                entry.favorited = add
                adapter?.notifyItem(selectedIndex)
            }
        }
        val message = if (add) {
            if (success) "收藏成功" else "收藏失败"
        } else {
            if (success) "取消收藏成功" else "取消收藏失败"
        }
        ToastUtils.show(this, message)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dictionary)
        openDictDatabase()

        toolbar = findViewById(R.id.toolbar)
        rootLayout = findViewById(R.id.rl_root_layout)
        searchLayer = findViewById(R.id.ll_search)
        statusBar = findViewById(R.id.iv_status_bar)
        emptyView = findViewById(R.id.tv_empty)
        editText = findViewById(R.id.et_search_content)
        typeGroup = findViewById(R.id.rg_search_type_menu)
        fab = findViewById(R.id.fab)
        recyclerView = findViewById(R.id.rv_list)

        initToolbar()
        initContent()
        DictionaryEntry.attach(this)
    }

    override fun onDestroy() {
        closeDatabase()
        super.onDestroy()
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, DictionaryActivity::class.java))
        }
    }
}
