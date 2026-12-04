package app.errang.com.poems.main.activity

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FilterChangedEvent
import app.errang.com.poems.core.setting.FilterSettings
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.main.activity.base.BaseActivity
import app.zengpu.com.utilskit.NoScrollGridView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import com.ShiWen.R

/**
 * 筛选页（jadx 蓝本：main/activity/FilterActivity.java 全量翻译）。
 *
 * 来源 tag 决定展示组（v167 w()）：
 * - PoemsListFragment：朝代 / 体裁（group3 主题隐藏）；
 * - BooksListFragment：分类 / 典籍；
 * - SentenceListFragment：分类 / 关键词 + 动态注入的朝代 / 体裁两组。
 * 确认后写入 [FilterSettings] 并派发 [FilterChangedEvent]。
 */
class FilterActivity : BaseActivity() {

    private lateinit var toolbar: Toolbar
    private lateinit var statusBar: ImageView
    private lateinit var group1: LinearLayout
    private lateinit var group2: LinearLayout
    private lateinit var group3: LinearLayout
    private lateinit var label1: TextView
    private lateinit var result1: TextView
    private lateinit var label2: TextView
    private lateinit var result2: TextView
    private lateinit var label3: TextView
    private lateinit var result3: TextView
    private lateinit var grid1: GridView
    private lateinit var grid2: GridView
    private lateinit var grid3: GridView
    private lateinit var fab: ImageButton

    /** 原字段 z：来源列表 Tag。 */
    private var fromTag: String? = null
    private var sentenceDynastyResult: TextView? = null
    private var sentenceTypeResult: TextView? = null

    /** 原内部类 a：筛选格子适配器。 */
    private class FilterGridAdapter(
        private val context: Context,
        private var values: Array<String>
    ) : BaseAdapter() {

        override fun getCount(): Int = values.size

        override fun getItem(position: Int): Any = values[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view: View
            val textView: TextView
            if (convertView == null) {
                view = LayoutInflater.from(context)
                    .inflate(R.layout.item_filter_gridiew, parent, false)
                textView = view.findViewById(R.id.tv_filter_item)
                view.tag = textView
            } else {
                view = convertView
                textView = view.tag as TextView
            }
            textView.text = values[position]
            return view
        }

        fun update(newValues: Array<String>) {
            values = newValues
            notifyDataSetChanged()
        }
    }

    /** 原 a(String[],String)：取选中下标，空值即「不限」=0。 */
    private fun indexOf(values: Array<String>, value: String?): Int {
        if (StringUtils.isEmpty(value)) return 0
        return values.indexOf(value)
    }

    /** 原 n()：工具栏。 */
    private fun initToolbar() {
        statusBar.layoutParams.height = SystemBarHelper.getStatusBarHeight(this)
        toolbar.title = "筛选"
        toolbar.setTitleTextColor(resources.getColor(R.color.color_poem_title))
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        if (Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(
                resources.getColor(R.color.color_poem_title), PorterDuff.Mode.SRC_IN
            )
        }
        toolbar.setNavigationOnClickListener { finish() }
    }

    /** 原 o()：确认按钮。 */
    private fun initFab() {
        fab.setOnClickListener {
            val first = result1.text.toString()
            val second = result2.text.toString()
            when (fromTag) {
                "PoemsListFragment" -> {
                    FilterSettings.poemCategory = first
                    FilterSettings.poemExtra = second
                    FilterSettings.poemType = result3.text.toString()
                }
                "BooksListFragment" -> {
                    FilterSettings.bookBu = first
                    val type = if (first == "不限") second else second + "类"
                    FilterSettings.bookType = type
                }
                "SentenceListFragment" -> {
                    FilterSettings.sentenceCategory = first
                    FilterSettings.sentenceType = second
                    // v277：「不限」是 UI 占位文案，不能作为筛选值落盘（服务端会 500）。
                    sentenceDynastyResult?.let {
                        SentenceFilterEntry.setDynasty(this, it.text.toString().takeUnless { v -> v == "不限" } ?: "")
                    }
                    sentenceTypeResult?.let {
                        SentenceFilterEntry.setType(this, it.text.toString().takeUnless { v -> v == "不限" } ?: "")
                    }
                }
            }
            EventHub.post(FilterChangedEvent(fromTag ?: ""))
            finish()
        }
    }

    private fun setupPoemsFilter() {
        // v167 w()：group2 显示、group3 隐藏；文案「朝代/体裁/主题」。
        group2.visibility = View.VISIBLE
        group3.visibility = View.GONE
        label1.text = "朝代："
        label2.text = "体裁："
        label3.text = "主题："

        val categoryValues = resources.getStringArray(R.array.poems_filter_c)
        val extraValues = resources.getStringArray(R.array.poems_filter_x)
        val typeValues = resources.getStringArray(R.array.poems_filter_t)
        grid1.adapter = FilterGridAdapter(this, categoryValues)
        grid2.adapter = FilterGridAdapter(this, extraValues)
        grid3.adapter = FilterGridAdapter(this, typeValues)
        grid1.choiceMode = GridView.CHOICE_MODE_SINGLE
        grid2.choiceMode = GridView.CHOICE_MODE_SINGLE
        grid3.choiceMode = GridView.CHOICE_MODE_SINGLE
        grid1.setItemChecked(indexOf(categoryValues, FilterSettings.poemCategory), true)
        grid2.setItemChecked(indexOf(extraValues, FilterSettings.poemExtra), true)
        grid3.setItemChecked(indexOf(typeValues, FilterSettings.poemType), true)
        result1.text = FilterSettings.poemCategory.ifEmpty { "不限" }
        result2.text = FilterSettings.poemExtra.ifEmpty { "不限" }
        result3.text = FilterSettings.poemType.ifEmpty { "不限" }
        grid1.setOnItemClickListener { _, _, position, _ ->
            grid1.setItemChecked(position, true)
            result1.text = grid1.adapter.getItem(position) as String
        }
        grid2.setOnItemClickListener { _, _, position, _ ->
            grid2.setItemChecked(position, true)
            result2.text = grid2.adapter.getItem(position) as String
        }
        grid3.setOnItemClickListener { _, _, position, _ ->
            grid3.setItemChecked(position, true)
            result3.text = grid3.adapter.getItem(position) as String
        }
    }

    /** 动态创建一组筛选格（复刻 v167 注入组的可见样式：标题行+分割线+三列格子）。 */
    private fun buildInjectedGroup(title: String, values: Array<String>, saved: String): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(65)
        )
        val label = TextView(this)
        label.text = title
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        label.setTextColor(Color.parseColor("#3A3A3A"))
        label.gravity = android.view.Gravity.CENTER_VERTICAL
        label.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT
        )
        val result = TextView(this)
        result.text = saved.ifEmpty { "不限" }
        result.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        result.setTextColor(Color.parseColor("#D9A441"))
        result.gravity = android.view.Gravity.CENTER_VERTICAL
        result.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT
        )
        head.addView(label)
        head.addView(result)
        val divider = View(this)
        divider.setBackgroundColor(Color.parseColor("#E8E8E8"))
        divider.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 1
        )
        val grid = NoScrollGridView(this)
        grid.numColumns = 3
        grid.choiceMode = GridView.CHOICE_MODE_SINGLE
        // v279：与 activity_filter.xml 的静态格子一致，去掉 GridView 默认 listSelector
        //（夜间/日间长按都会画一块橙色高亮），选中态仍由 item 的 state_activated 描边承担。
        grid.selector = ColorDrawable(Color.TRANSPARENT)
        grid.adapter = FilterGridAdapter(this, values)
        val start = if (saved.isEmpty()) 0 else values.indexOf(saved).coerceAtLeast(0)
        grid.setItemChecked(start, true)
        grid.setOnItemClickListener { _, _, position, _ ->
            grid.setItemChecked(position, true)
            result.text = (grid.adapter.getItem(position) as String)
        }
        val gridParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        gridParams.topMargin = dp(20); gridParams.bottomMargin = dp(20)
        grid.layoutParams = gridParams
        root.addView(head)
        root.addView(divider)
        root.addView(grid)
        return root
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun setupBooksFilter() {
        val groups = arrayListOf(
            resources.getStringArray(R.array.books_filter_type_1),
            resources.getStringArray(R.array.books_filter_type_2),
            resources.getStringArray(R.array.books_filter_type_3),
            resources.getStringArray(R.array.books_filter_type_4)
        )
        group2.visibility = View.GONE
        group3.visibility = View.GONE
        label1.text = "分类："
        label2.text = "典籍："

        val buValues = resources.getStringArray(R.array.books_filter_type)
        grid1.adapter = FilterGridAdapter(this, buValues)
        grid1.choiceMode = GridView.CHOICE_MODE_SINGLE
        val buIndex = indexOf(buValues, FilterSettings.bookBu)
        grid1.setItemChecked(buIndex, true)
        result1.text = buValues[buIndex]

        var typeValues = groups[Math.max(0, buIndex - 1)]
        val typeAdapter = FilterGridAdapter(this, typeValues)
        grid2.adapter = typeAdapter
        grid2.choiceMode = GridView.CHOICE_MODE_SINGLE
        val savedType = FilterSettings.bookType.replace("类", "")
        grid2.setItemChecked(indexOf(typeValues, savedType), true)
        result2.text = savedType
        group2.visibility = if (buIndex == 0) View.GONE else View.VISIBLE

        grid1.setOnItemClickListener { _, _, position, _ ->
            grid1.setItemChecked(position, true)
            result1.text = grid1.adapter.getItem(position) as String
            if (position == 0) {
                group2.visibility = View.GONE
                result2.text = ""
            } else {
                group2.visibility = View.VISIBLE
                typeValues = groups[position - 1]
                typeAdapter.update(typeValues)
                grid2.setItemChecked(0, true)
                result2.text = grid2.adapter.getItem(0) as String
            }
        }
        grid2.setOnItemClickListener { _, _, position, _ ->
            grid2.setItemChecked(position, true)
            result2.text = grid2.adapter.getItem(position) as String
        }
    }

    private fun setupSentencesFilter() {
        val groups = arrayListOf(
            resources.getStringArray(R.array.sentences_filter_t_1),
            resources.getStringArray(R.array.sentences_filter_t_2),
            resources.getStringArray(R.array.sentences_filter_t_3),
            resources.getStringArray(R.array.sentences_filter_t_4),
            resources.getStringArray(R.array.sentences_filter_t_5),
            resources.getStringArray(R.array.sentences_filter_t_6),
            resources.getStringArray(R.array.sentences_filter_t_7),
            resources.getStringArray(R.array.sentences_filter_t_8),
            resources.getStringArray(R.array.sentences_filter_t_9),
            resources.getStringArray(R.array.sentences_filter_t_10),
            resources.getStringArray(R.array.sentences_filter_t_11)
        )
        group2.visibility = View.GONE
        group3.visibility = View.GONE
        label1.text = "分类："
        label2.text = "关键词："

        val categoryValues = resources.getStringArray(R.array.sentences_filter_c)
        grid1.adapter = FilterGridAdapter(this, categoryValues)
        grid1.choiceMode = GridView.CHOICE_MODE_SINGLE
        val categoryIndex = indexOf(categoryValues, FilterSettings.sentenceCategory)
        grid1.setItemChecked(categoryIndex, true)
        result1.text = FilterSettings.sentenceCategory.ifEmpty { "不限" }

        var typeValues = groups[Math.max(0, categoryIndex - 1)]
        val typeAdapter = FilterGridAdapter(this, typeValues)
        grid2.adapter = typeAdapter
        grid2.choiceMode = GridView.CHOICE_MODE_SINGLE
        grid2.setItemChecked(indexOf(typeValues, FilterSettings.sentenceType), true)
        result2.text = FilterSettings.sentenceType.ifEmpty { "不限" }
        group2.visibility = if (categoryIndex == 0) View.GONE else View.VISIBLE

        grid1.setOnItemClickListener { _, _, position, _ ->
            grid1.setItemChecked(position, true)
            result1.text = grid1.adapter.getItem(position) as String
            if (position == 0) {
                group2.visibility = View.GONE
                return@setOnItemClickListener
            }
            group2.visibility = View.VISIBLE
            typeValues = groups[position - 1]
            typeAdapter.update(typeValues)
            grid2.setItemChecked(0, true)
            result2.text = grid2.adapter.getItem(0) as String
        }
        grid2.setOnItemClickListener { _, _, position, _ ->
            grid2.setItemChecked(position, true)
            result2.text = grid2.adapter.getItem(position) as String
        }

        // v167 注入两组：章句页在原组后追加「朝代」(poems_filter_c) 与「体裁」(poems_filter_x)。
        val container = (group2.parent as? LinearLayout) ?: return
        val dynastyValues = resources.getStringArray(R.array.poems_filter_c)
        val genreValues = resources.getStringArray(R.array.poems_filter_x)
        val dynastyGroup = buildInjectedGroup("朝代：", dynastyValues, SentenceFilterEntry.dynasty(this))
        val genreGroup = buildInjectedGroup("体裁：", genreValues, SentenceFilterEntry.type(this))
        sentenceDynastyResult = ((dynastyGroup as LinearLayout).getChildAt(0) as LinearLayout).getChildAt(1) as TextView
        sentenceTypeResult = ((genreGroup as LinearLayout).getChildAt(0) as LinearLayout).getChildAt(1) as TextView
        container.addView(dynastyGroup, container.indexOfChild(group2) + 1)
        container.addView(genreGroup, container.indexOfChild(group2) + 2)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_filter)
        fromTag = intent.getStringExtra("tag")
        AppLog.d("filter", "tag $fromTag")

        toolbar = findViewById(R.id.toolbar)
        statusBar = findViewById(R.id.iv_status_bar)
        group1 = findViewById(R.id.ll_filter_group_1)
        group2 = findViewById(R.id.ll_filter_group_2)
        group3 = findViewById(R.id.ll_filter_group_3)
        label1 = findViewById(R.id.tv_filter_1)
        result1 = findViewById(R.id.tv_filter_1_result)
        label2 = findViewById(R.id.tv_filter_2)
        result2 = findViewById(R.id.tv_filter_2_result)
        label3 = findViewById(R.id.tv_filter_3)
        result3 = findViewById(R.id.tv_filter_3_result)
        grid1 = findViewById(R.id.gv_filter_items_1)
        grid2 = findViewById(R.id.gv_filter_items_2)
        grid3 = findViewById(R.id.gv_filter_items_3)
        fab = findViewById(R.id.fab)

        initToolbar()
        when (fromTag) {
            "PoemsListFragment" -> setupPoemsFilter()
            "BooksListFragment" -> setupBooksFilter()
            "SentenceListFragment" -> setupSentencesFilter()
        }
        initFab()
    }

    companion object {
        /** 原静态 a(Context,String)。 */
        @JvmStatic
        fun start(context: Context, fromTag: String?) {
            val intent = Intent(context, FilterActivity::class.java)
            intent.putExtra("tag", fromTag)
            context.startActivity(intent)
        }
    }
}
