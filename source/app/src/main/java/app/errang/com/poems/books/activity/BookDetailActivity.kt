package app.errang.com.poems.books.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.cardview.widget.CardView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.books.model.BookView
import app.errang.com.poems.books.model.BookViewDetail
import app.errang.com.poems.books.model.BookViewFanYi
import app.errang.com.poems.books.presenter.BookDetailPresenter
import app.errang.com.poems.books.ui.BookChapterAdapter
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FavoriteChangedEvent
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.AskEntry
import app.errang.com.poems.gateway.PosterEntry
import app.errang.com.poems.gateway.SystemSpeech
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import com.ShiWen.R
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import java.util.HashMap

/**
 * 典籍阅读页（jadx 蓝本：books/activity/BookDetailActivity.java 全量逐行翻译）。
 *
 * 折叠头部 + 章目/原文/注解/译文/赏析底部栏 + 正文分页 + 收藏 + 逐字翻译 + 分享。
 *
 * 与原版差异（仅替换退役依赖，行为保持一致）：
 * - EventBus → [EventHub]；友盟 `um_xxx` 统计 → 行注释；
 * - 菜单元数据 → `dbHelper.queryDictMeanings`；
 * - 加载框 / Toast / 状态栏高度 / 收藏库 / 诗文排版均直调已落地 Kotlin API。
 *
 * 混淆成员「原名 → 新名」对照（字段）：
 * - k → ivBack；l → tvFavorite；m → appBar；n → toolbarLayout；o → toolbar；
 *   p → tvAuthor；q → rlAuthor；r → tvBookTitle；s → tvBookTitleInvisible；
 *   t → tvChapter；u → tvContent；v → tvZhujie；w → tvFanyi；x → tvShangxi；
 *   y → rlZhujie；z → rlFanyi；A → rlShangxi；B → nsvBookContent；C → tvBookContent；
 *   D → tvBookZhujie；E → tvBookFanyi；F → tvBookShangxi；G → cvBottomBar；H → contentProgressBar；
 *   J/K → screenWidth/screenHeight；L → bottomBarHidden；M → animating；
 *   N → bottomBarOffset；O → titleCollapsed；S → appBarOffset；T → lastSelectedTabId；
 *   U → pageCount；V → currentPage；W → paginated；X → pageTouchRawX；
 *   Y → chapterCache；Z → currentDetail；aa → presenter；ab → book；ac → inputBookView
 *
 * 混淆方法「原名 → 新名」：
 * - A() → refreshFavoriteActivated()；B() → buildFavoriteItem()；C() → showChapterDialog()；
 *   a(View,float,float) → animateBottomBar(...)；a(boolean) → setTabsEnabled(...)；
 *   b(String) → bindAnnotationText(...)；c(String) → splitIntoPages(...)；
 *   d(int) → handlePageTurn(...)；d(String) → showTranslationPopup(...)；
 *   e(int) → selectTab(...)；n() → findViews()；o() → applyStatusBarInsets()；
 *   w() → bindBook()；x() → applyTextSize()；y() → renderChapter()；
 *   z() → setupContentClickAndTouch()；a(int,int) → animateBottomBarByOffset(...)；
 *   a(Book) → showBook(...)；a(BookViewDetail) → showChapter(...)；
 *   a(AppBarLayout,int) → onOffsetChanged(...)；
 *   a(String,String) → onMessage(...)；a(boolean,boolean) → onFavoriteResult(...)；
 *   b(String,String) → onTextAction(...)
 */
class BookDetailActivity : BaseActivity(),
    View.OnClickListener,
    BookDetailPresenter.View,
    AppBarLayout.OnOffsetChangedListener {

    private lateinit var ivBack: ImageView
    private lateinit var tvFavorite: TextView
    private lateinit var appBar: AppBarLayout
    private lateinit var toolbarLayout: CollapsingToolbarLayout
    private lateinit var toolbar: Toolbar
    private lateinit var tvAuthor: TextView
    private lateinit var rlAuthor: RelativeLayout
    private lateinit var tvBookTitle: TextView
    private lateinit var tvBookTitleInvisible: TextView
    private lateinit var tvChapter: TextView
    private lateinit var tvContent: TextView
    private lateinit var tvZhujie: TextView
    private lateinit var tvFanyi: TextView
    private lateinit var tvShangxi: TextView
    private lateinit var tvAsk: TextView
    private lateinit var rlZhujie: RelativeLayout
    private lateinit var rlFanyi: RelativeLayout
    private lateinit var rlShangxi: RelativeLayout
    private lateinit var nsvBookContent: NestedScrollView
    private lateinit var tvBookContent: SelectableTextView
    private lateinit var tvBookZhujie: TextView
    private lateinit var tvBookFanyi: TextView
    private lateinit var tvBookShangxi: TextView
    private lateinit var cvBottomBar: CardView
    private lateinit var contentProgressBar: ProgressBar

    private var screenWidth = 0
    private var screenHeight = 0

    /** 原 L：底栏是否已下移隐藏。 */
    private var bottomBarHidden = false

    /** 原 M：底栏位移动画进行中。 */
    private var animating = false

    /** 原 N：底栏下移距离（500f）。 */
    private val bottomBarOffset = 500.0f

    /** 原 O：标题栏是否已完全收起。 */
    private var titleCollapsed = false

    /** 原 S：最近一次 AppBar 偏移（原实现只写不读，保留以对齐结构）。 */
    private var appBarOffset = -1

    /** 原 T：最近一次点击的「注解/译文」页签 id。 */
    private var lastSelectedTabId = 0

    /** 原 U：正文分页总数。 */
    private var pageCount = 1

    /** 原 V：正文当前页（从 1 开始）。 */
    private var currentPage = 1

    /** 原 W：正文是否超长分页。 */
    private var paginated = false

    /** 原 X：正文区最后一次抬手 rawX。 */
    private var pageTouchRawX = 0

    /** 原 Y：章节详情缓存（按章节 id）。 */
    private val chapterCache: HashMap<Int, BookViewDetail> = HashMap()

    /** 原 Z：当前章节详情。 */
    private var currentDetail: BookViewDetail? = null

    /** 原 aa：典籍详情 Presenter。 */
    private lateinit var presenter: BookDetailPresenter

    /** 原 ab：典籍聚合数据。 */
    private var book: Book? = null
    private var aiSpeech: SystemSpeech? = null

    /** 原 ac：由外部传入的章节（搜索页动态启动时非空）。 */
    private var inputBookView: BookView? = null

    /** 原 A()：刷新收藏按钮激活态（前言不显示收藏）。 */
    private fun refreshFavoriteActivated() {
        if ((currentDetail?.bookView?.id ?: 0) == -1) {
            tvFavorite.visibility = View.GONE
            return
        }
        tvFavorite.isActivated = FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 B()：构造当前章节的收藏条目。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val bookView = currentDetail?.bookView
        var nameStr = bookView?.nameStr
        if (!StringUtils.isEmpty(bookView?.fenlei)) {
            nameStr = bookView?.fenlei + " • " + nameStr
        }
        item.name = (book?.bookBaseInfo?.nameStr ?: "") + " • " + nameStr
        item.author = bookView?.author
        val sentences = PoemFormatter.formatContent(bookView?.cont, "文言文").split("。")
        var cont = sentences[0] + "。"
        if (sentences.size > 1) {
            cont = cont + sentences[1] + "。"
        }
        item.cont = cont.replace("\n", "").replace(" ", "").replace("\u3000\u3000", "")
        item.type = 2
        item.typeId = bookView?.id ?: 0
        item.typeIdStr = ""
        FavoriteSupport.adjustLocalFavorite(item)
        return item
    }

    /** 原 C()：弹出章节目录（左侧淡入，条目高亮当前章）。 */
    private fun showChapterDialog() {
        val topBarHeight = toolbar.measuredHeight +
            (toolbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val dialogView = layoutInflater.inflate(R.layout.dialog_book_chapter, null, false)
        dialogView.isFocusable = true
        dialogView.isFocusableInTouchMode = true
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.rv_chapter_list)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val chapters: MutableList<BookView> =
            book?.bookViews?.bookviews ?: mutableListOf()
        var selectedIndex = 0
        for (index in chapters.indices) {
            if (currentDetail?.bookView?.id == chapters[index].id) {
                chapters[index].isSelected = true
                selectedIndex = index
            } else {
                chapters[index].isSelected = false
            }
        }
        val adapter = BookChapterAdapter(R.layout.item_dialog_book_chapter, chapters)
        recyclerView.adapter = adapter
        recyclerView.clearFocus()
        recyclerView.scrollToPosition(selectedIndex)
        val popupWindow = PopupWindow(
            dialogView,
            (screenWidth * 3) / 5,
            (screenHeight - (topBarHeight * 3)) - cvBottomBar.measuredHeight,
            true
        )
        popupWindow.isFocusable = true
        popupWindow.isOutsideTouchable = true
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.animationStyle = R.style.PopWindowAnimationFadeLeftIn
        popupWindow.showAtLocation(toolbar, Gravity.TOP or Gravity.LEFT, 10, topBarHeight * 2)
        adapter.setOnItemClickListener { _, _, position ->
            popupWindow.dismiss()
            val target = adapter.getItem(position) ?: return@setOnItemClickListener
            val input = inputBookView
            if (input != null && input.id == target.id) {
                presenter.loadChapter(this, target.id)
            }
            if (!chapterCache.containsKey(target.id)) {
                presenter.loadChapter(this, target.id)
            } else if (currentDetail?.bookView?.id != target.id) {
                currentDetail = chapterCache.getValue(target.id)
                renderChapter()
            }
        }
    }

    /** 原 a(View,float,float)：底栏按折叠方向做 translationY 动画。 */
    private fun animateBottomBar(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((bottomBarHidden && delta < 0.0f) || (!bottomBarHidden && delta > 0.0f)) {
            animating = true
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    bottomBarHidden = !bottomBarHidden
                    animating = false
                }
            })
        }
    }

    /** 原 a(boolean)：统一启停底部栏目与收藏按钮。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvChapter.isEnabled != enabled) tvChapter.isEnabled = enabled
        if (tvContent.isEnabled != enabled) tvContent.isEnabled = enabled
        if (tvZhujie.isEnabled != enabled) tvZhujie.isEnabled = enabled
        if (tvFanyi.isEnabled != enabled) tvFanyi.isEnabled = enabled
        if (tvShangxi.isEnabled != enabled) tvShangxi.isEnabled = enabled
        if (tvFavorite.isEnabled != enabled) tvFavorite.isEnabled = enabled
    }

    /** 原 b(String)：按「注释」拆分注解与译文。 */
    private fun bindAnnotationText(text: String) {
        if (text.contains("注释")) {
            val parts = text.split("注释")
            tvBookZhujie.setText(parts.getOrNull(1) ?: "")
            tvBookFanyi.setText(parts[0])
        } else {
            tvBookZhujie.setText("暂无注解")
            tvBookFanyi.setText(text)
        }
    }

    /** 原 c(String)：把长正文按 1200 字上限切页（每行以 \n 结尾）。 */
    private fun splitIntoPages(text: String) {
        val pages = ArrayList<String>()
        val lines = text.split("\n")
        if (lines.size < 4) {
            pages.add(text)
        } else {
            var block = "\n"
            for (index in lines.indices) {
                AppLog.d(TAG, "sub text : " + lines[index])
                if (block.length > 600) {
                    if ((block + lines[index]).length > 1200) {
                        pages.add(block)
                        block = ""
                    }
                }
                block = block + lines[index] + "\n"
                if (index == lines.size - 1) {
                    pages.add(block)
                }
            }
        }
        pageCount = pages.size
        currentDetail?.pageTextList = pages
    }

    /** 原 d(int)：按抬手位置翻页（屏幕左/右 1/3 为界）。 */
    private fun handlePageTurn(rawX: Int) {
        if (rawX >= (screenWidth * 2) / 3) {
            if (currentPage == pageCount) {
                ToastUtils.show(this, "已是最后一页")
            } else {
                currentPage++
                tvBookContent.setText(currentDetail?.pageTextList?.getOrNull(currentPage - 1) ?: "")
                tvBookContent.postInvalidate()
                contentProgressBar.progress = if (pageCount == 0) 0 else (currentPage * 100) / pageCount
                nsvBookContent.scrollTo(0, 0)
            }
        }
        if (rawX <= screenWidth / 3) {
            if (currentPage == 1) {
                ToastUtils.show(this, "已是第一页")
                return
            }
            currentPage--
            tvBookContent.setText(currentDetail?.pageTextList?.getOrNull(currentPage - 1) ?: "")
            tvBookContent.postInvalidate()
            contentProgressBar.progress = if (pageCount == 0) 0 else (currentPage * 100) / pageCount
            nsvBookContent.scrollTo(0, 0)
        }
    }

    /** 原 d(String)：逐字翻译结果弹窗。 */
    private fun showTranslationPopup(text: String) {
        val topBarHeight = toolbar.measuredHeight +
            (toolbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val dialogView = layoutInflater.inflate(R.layout.dialog_hanzi_fanyi, null, false)
        dialogView.isFocusable = true
        dialogView.isFocusableInTouchMode = true
        val contentView = dialogView.findViewById<SelectableTextView>(R.id.tv_content)
        contentView.setText(text)
        if (text.contains("没有结果")) {
            contentView.setTextJustify(false)
            contentView.gravity = Gravity.CENTER
        }
        val popupWindow = PopupWindow(
            dialogView,
            (screenWidth * 3) / 4,
            (screenHeight - (topBarHeight * 3)) - cvBottomBar.measuredHeight,
            true
        )
        popupWindow.isFocusable = true
        popupWindow.isOutsideTouchable = false
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.animationStyle = R.style.PopWindowAnimationFadeRightIn
        popupWindow.showAtLocation(toolbar, Gravity.TOP or Gravity.RIGHT, 10, topBarHeight * 2)
        popupWindow.setOnDismissListener {
        }
    }

    /** 原 e(int)：切换「原文/注解/译文/赏析」页签。 */
    private fun selectTab(index: Int) {
        tvContent.isSelected = index == 0
        tvZhujie.isSelected = index == 1
        tvFanyi.isSelected = index == 2
        tvShangxi.isSelected = index == 3

        tvContent.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 0) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvZhujie.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 1) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvFanyi.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 2) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvShangxi.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 3) R.color.colorAccent else R.color.color_poem_content
            )
        )

        tvBookContent.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvBookZhujie.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvBookFanyi.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvBookShangxi.visibility = if (index == 3) View.VISIBLE else View.GONE
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 n()：绑定全部控件与点击事件。 */
    private fun findViews() {
        ivBack = findViewById(R.id.iv_back)
        tvFavorite = findViewById(R.id.tv_favorite)
        appBar = findViewById(R.id.app_bar)
        toolbarLayout = findViewById(R.id.toolbar_layout)
        toolbar = findViewById(R.id.toolbar)
        tvAuthor = findViewById(R.id.tv_author_v)
        rlAuthor = findViewById(R.id.rl_author)
        tvContent = findViewById(R.id.tv_content)
        tvZhujie = findViewById(R.id.tv_zhujie)
        tvFanyi = findViewById(R.id.tv_fanyi)
        tvShangxi = findViewById(R.id.tv_shangxi)
        tvAsk = findViewById(R.id.tv_ask)
        rlZhujie = findViewById(R.id.rl_zhujie)
        rlFanyi = findViewById(R.id.rl_fanyi)
        rlShangxi = findViewById(R.id.rl_shangxi)
        tvChapter = findViewById(R.id.tv_chapter)
        cvBottomBar = findViewById(R.id.cv_bottom_bar)
        tvBookTitle = findViewById(R.id.tv_book_title)
        tvBookTitleInvisible = findViewById(R.id.tv_book_title_inVisible)
        nsvBookContent = findViewById(R.id.nsv_book_content)
        tvBookContent = findViewById(R.id.tv_book_content)
        tvBookZhujie = findViewById(R.id.tv_book_zhujie)
        tvBookFanyi = findViewById(R.id.tv_book_fanyi)
        tvBookShangxi = findViewById(R.id.tv_book_shangxi)
        contentProgressBar = findViewById(R.id.content_progressbar)

        tvChapter.setOnClickListener(this)
        tvContent.setOnClickListener(this)
        tvZhujie.setOnClickListener(this)
        tvFanyi.setOnClickListener(this)
        tvShangxi.setOnClickListener(this)
        tvAsk.setOnClickListener(this)
        ivBack.setOnClickListener(this)
        tvFavorite.setOnClickListener(this)
    }

    /** 原 o()：AppBar 占满屏幕，顶栏/返回键让出状态栏高度。 */
    private fun applyStatusBarInsets() {
        appBar.layoutParams = CoordinatorLayout.LayoutParams(screenWidth, screenHeight)
        if (Build.VERSION.SDK_INT > 19) {
            (toolbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin =
                SystemBarHelper.getStatusBarHeight(this)
            (ivBack.layoutParams as ViewGroup.MarginLayoutParams).topMargin =
                SystemBarHelper.getStatusBarHeight(this)
        }
    }

    /** 原 w()：填充书名/作者，触发章节与典籍数据加载。 */
    private fun bindBook() {
        var bookName = ""
        var author = ""
        var chaodai = ""
        book?.let {
            bookName = it.bookBaseInfo?.nameStr ?: ""
            author = it.bookBaseInfo?.author ?: ""
            chaodai = it.bookBaseInfo?.chaodai ?: ""
        }
        inputBookView?.let {
            bookName = it.bookName ?: ""
            author = it.author ?: ""
        }
        val title = PoemFormatter.splitVertical(bookName)
        var authorText = PoemFormatter.splitVertical(author)
        if (!StringUtils.isEmpty(chaodai)) {
            authorText = "︻\n" + PoemFormatter.splitVertical(chaodai) + "\n︼\n " + authorText
        }
        toolbarLayout.setExpandedTitleColor(ContextCompat.getColor(this, R.color.color_485882))
        tvBookTitle.setText(if (StringUtils.isEmpty(title)) "NULL" else title)
        tvAuthor.setText(authorText)
        tvBookContent.setText("正在加载")
        tvBookContent.setCustomActionMenuCallBack(this)
        book?.bookViews?.bookviews?.firstOrNull()?.let {
            presenter.loadChapter(this, it.id)
        }
        inputBookView?.let { input ->
            currentDetail = BookViewDetail().apply {
                bookView = input
                fanYiDetail = BookViewFanYi().apply { cont = "暂无翻译" }
                shangXiDetail = BookViewFanYi().apply { cont = "暂无赏析" }
            }
            presenter.loadBook(this, input.bookID)
        }
    }

    /** 原 x()：应用阅读字号。 */
    private fun applyTextSize() {
        val size = ReadSettings.textSize.toFloat()
        tvBookContent.setTextSize(1, size)
        tvBookFanyi.setTextSize(1, size)
        tvBookShangxi.setTextSize(1, size)
        tvBookZhujie.setTextSize(1, size)
    }

    /** 原 y()：渲染当前章节正文、注解、译文、赏析与标题。 */
    private fun renderChapter() {
        val detail = currentDetail ?: return
        applyTextSize()
        if (detail.isMutiPage) {
            tvBookContent.setText(detail.pageTextList?.getOrNull(0) ?: "")
            currentPage = 1
            contentProgressBar.visibility = View.VISIBLE
            contentProgressBar.max = 100
            contentProgressBar.progress = if (pageCount == 0) 0 else 100 / pageCount
        } else {
            contentProgressBar.visibility = View.GONE
            tvBookContent.setText(PoemFormatter.formatContent(detail.bookView?.cont, "文言文"))
        }
        var nameStr = detail.bookView?.nameStr
        if (!StringUtils.isEmpty(detail.bookView?.fenlei)) {
            nameStr = detail.bookView?.fenlei + " • " + nameStr
        }
        var title = (book?.bookBaseInfo?.nameStr ?: "") + " • " + nameStr
        toolbarLayout.setTitle(title)
        if (detail.isMutiPage) {
            title += " 节选"
        }
        tvBookTitleInvisible.setText(title)

        val fanYiDetail = detail.fanYiDetail
        if (fanYiDetail == null || StringUtils.isEmpty(fanYiDetail.cont)) {
            rlZhujie.visibility = View.GONE
            rlFanyi.visibility = View.GONE
        } else {
            rlZhujie.visibility = View.VISIBLE
            rlFanyi.visibility = View.VISIBLE
            bindAnnotationText(PoemFormatter.formatContent(fanYiDetail.cont, "文言文"))
        }

        val shangXiDetail = detail.shangXiDetail
        if (shangXiDetail == null || StringUtils.isEmpty(shangXiDetail.cont)) {
            rlShangxi.visibility = View.GONE
        } else {
            rlShangxi.visibility = View.VISIBLE
            tvBookShangxi.setText(PoemFormatter.formatContent(shangXiDetail.cont, "文言文"))
        }

        val chapterCount = book?.bookViews?.bookviews?.size ?: 0
        if (rlZhujie.visibility == View.GONE &&
            rlFanyi.visibility == View.GONE &&
            rlShangxi.visibility == View.GONE &&
            (chapterCount == 0 || chapterCount == 1)
        ) {
            cvBottomBar.visibility = View.GONE
        }

        selectTab(0)
        refreshFavoriteActivated()
        setupContentClickAndTouch()
        nsvBookContent.scrollTo(0, 0)
        if (detail.bookView?.id != -1) {
            tvFavorite.visibility = View.VISIBLE
        }
        aiSpeech?.shutdown()
        aiSpeech = SystemSpeech.forBook(
            this, title,
            PoemFormatter.formatContent(detail.bookView?.cont, "文言文")
        )
    }

    /** 原 z()：正文区点击升降底栏/翻页，抬手记录 rawX。 */
    private fun setupContentClickAndTouch() {
        val clickListener = View.OnClickListener { view ->
            if (view.id == R.id.tv_book_content) {
                var pageTurned = false
                if (currentDetail?.isMutiPage == true) {
                    handlePageTurn(pageTouchRawX)
                    pageTurned = pageTouchRawX <= screenWidth / 3 ||
                        pageTouchRawX >= (screenWidth * 2) / 3
                }
                if (!pageTurned) {
                    val chapterId = currentDetail?.bookView?.id ?: -1
                    if (bottomBarHidden) {
                        animateBottomBarByOffset(0, 0)
                        tvFavorite.visibility =
                            if (chapterId != -1) View.VISIBLE else View.GONE
                    } else {
                        animateBottomBarByOffset(1000, 5000)
                        tvFavorite.visibility = View.GONE
                    }
                }
            } else if (bottomBarHidden) {
                val chapterId = currentDetail?.bookView?.id ?: -1
                animateBottomBarByOffset(0, 0)
                tvFavorite.visibility = if (chapterId != -1) View.VISIBLE else View.GONE
            }
        }
        tvBookContent.setOnClickListener(clickListener)
        tvBookZhujie.setOnClickListener(clickListener)
        tvBookFanyi.setOnClickListener(clickListener)
        tvBookShangxi.setOnClickListener(clickListener)
        tvBookContent.setOnTouchListener { _, motionEvent ->
            if (motionEvent.action == MotionEvent.ACTION_UP &&
                currentDetail?.isMutiPage == true
            ) {
                pageTouchRawX = motionEvent.rawX.toInt()
            }
            tvBookContent.onTouchEvent(motionEvent)
        }
    }

    /** 原 a(int,int)：AppBar 滚动距离驱动的底栏升降。 */
    private fun animateBottomBarByOffset(verticalOffset: Int, totalScroll: Int) {
        if (Math.abs(verticalOffset) > 300 || totalScroll > 3000) {
            if (animating || bottomBarHidden) {
                return
            }
            animateBottomBar(cvBottomBar, 0.0f, bottomBarOffset)
            return
        }
        if (Math.abs(verticalOffset) > 300 || totalScroll >= 3000 || animating || !bottomBarHidden) {
            return
        }
        animateBottomBar(cvBottomBar, bottomBarOffset, 0.0f)
    }

    /** 原 a(Book)：典籍目录加载完成。 */
    override fun showBook(book: Book) {
        LoadingUtils.dismiss()
        this.book = book
        val detail = currentDetail
        val content = PoemFormatter.formatContent(detail?.bookView?.cont, "文言文")
        if (content.length <= 1200) {
            paginated = false
        } else {
            paginated = true
            splitIntoPages(content)
        }
        AppLog.d(TAG, "isBookViewMultiPage  $paginated")
        if (detail != null) {
            detail.isMutiPage = paginated
            detail.bookView?.let { chapterCache[it.id] = detail }
        }
        renderChapter()
    }

    /** 原 a(BookViewDetail)：章节详情加载完成。 */
    override fun showChapter(detail: BookViewDetail) {
        LoadingUtils.dismiss()
        val input = inputBookView
        if (input != null && input.id == detail.bookView?.id) {
            inputBookView = null
        }
        currentDetail = detail
        if (detail.bookView?.id == -1) {
            detail.bookView?.cont =
                PoemFormatter.formatContent(book?.bookBaseInfo?.cont, "文言文")
        } else {
            val content = PoemFormatter.formatContent(detail.bookView?.cont, "文言文")
            if (content.length <= 1200) {
                paginated = false
            } else {
                paginated = true
                splitIntoPages(content)
            }
            AppLog.d(TAG, "isBookViewMultiPage  $paginated")
            detail.isMutiPage = paginated
        }
        chapterCache[detail.bookView?.id ?: 0] = detail
        renderChapter()
    }

    /** 原 a(AppBarLayout,int)：折叠偏移回调。 */
    override fun onOffsetChanged(appBarLayout: AppBarLayout, verticalOffset: Int) {
        appBarOffset = verticalOffset
        val factor = (verticalOffset /
            (appBarLayout.measuredHeight - toolbar.measuredHeight)) + 1.0f
        rlAuthor.alpha = factor
        titleCollapsed = factor.toDouble() <= 0.1
        setTabsEnabled(titleCollapsed)
        toolbarLayout.setCollapsedTitleTextColor(
            ContextCompat.getColor(
                this,
                if (titleCollapsed) R.color.color_poem_title else R.color.color_485882
            )
        )
        val detail = currentDetail
        if (detail == null || detail.bookView == null) {
            return
        }
        if (!titleCollapsed) {
            if (tvFavorite.visibility != View.GONE) {
                tvFavorite.visibility = View.GONE
            }
            if (paginated && contentProgressBar.visibility != View.GONE) {
                contentProgressBar.visibility = View.GONE
            }
            animateBottomBarByOffset(400, 4000)
            return
        }
        if (detail.bookView?.id != -1 && tvFavorite.visibility != View.VISIBLE) {
            tvFavorite.visibility = View.VISIBLE
        }
        if (paginated && contentProgressBar.visibility != View.VISIBLE) {
            contentProgressBar.visibility = View.VISIBLE
        }
        animateBottomBarByOffset(0, 0)
    }

    /** 原 a(String,String)：加载失败提示。 */
    override fun onMessage(message: String, action: String?) {
        LoadingUtils.dismiss()
        val tab: Int
        if (action == "fanyi") {
            tvBookFanyi.setText("好像出问题了哦")
            tvBookZhujie.setText("好像出问题了哦")
            tab = if (lastSelectedTabId == R.id.tv_zhujie) 1 else 2
        } else if (action != "shangxi") {
            ToastUtils.show(this, message)
            return
        } else {
            tvBookShangxi.setText("好像出问题了哦")
            tab = 3
        }
        selectTab(tab)
    }

    /** 原 a(boolean,boolean)：收藏/取消收藏结果回调。 */
    override fun onFavoriteResult(add: Boolean, success: Boolean) {
        LoadingUtils.dismiss()
        val message: String
        if (add) {
            message = if (success) "收藏成功！" else "收藏失败！"
            EventHub.post(FavoriteChangedEvent(false, null))
            tvFavorite.isActivated = success
        } else {
            message = if (success) "取消收藏成功！" else "取消收藏失败！"
            tvFavorite.isActivated = !success
            if (success) {
                EventHub.post(FavoriteChangedEvent(true, buildFavoriteItem()))
            }
        }
        ToastUtils.show(this, message)
    }

    /** 原 b(String,String)：选字菜单动作（全选/复制/翻译/分享）。 */
    override fun onTextAction(action: String?, text: String?) {
        if (action == "全选") {
            // 原 um_027 统计点（友盟已退役）
        }
        if (action == "复制") {
            // 原 um_028 统计点（友盟已退役）
        }
        if (action == "翻译") {
            // 原 um_029 统计点（友盟已退役）
            val word = text?.replace(" ", "") ?: ""
            if (StringUtils.isEmpty(word) || word.length > 4) {
                showTranslationPopup("没有结果")
            } else {
                val meanings = dbHelper?.queryDictMeanings(word)
                if (meanings == null) {
                    showTranslationPopup("没有结果")
                } else {
                    var body = ""
                    for ((key, value) in meanings) {
                        body = body + PoemFormatter.colorizeDict(key, value) + "\n\n\n"
                    }
                    if (!StringUtils.isEmpty(body.replace("\n", ""))) {
                        showTranslationPopup(body)
                    }
                }
            }
        }
        if (action == "分享") {
            // 原 um_030 统计点（友盟已退役）；v167 起分享改为生成海报
            PosterEntry.openCustom(this, tvBookTitleInvisible, tvAuthor, tvBookContent)
        }
    }

    /** 原 onClick(View)。 */
    override fun onClick(view: View) {
        when (view.id) {
            R.id.iv_back -> {
                finish()
            }

            R.id.tv_chapter -> {
                // 原 um_022 统计点（友盟已退役）
                showChapterDialog()
            }

            R.id.tv_content -> {
                // 原 um_023 统计点（友盟已退役）
                selectTab(0)
            }

            R.id.tv_fanyi -> {
                // 原 um_025 统计点（友盟已退役）
                if (currentDetail?.bookView?.id != -1) {
                    lastSelectedTabId = R.id.tv_fanyi
                    selectTab(2)
                }
            }

            R.id.tv_favorite -> {
                if (tvFavorite.isActivated) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 原 um_021_1 统计点（友盟已退役）
                    presenter.addFavorite(this, buildFavoriteItem())
                }
            }

            R.id.tv_shangxi -> {
                // 原 um_026 统计点（友盟已退役）
                if (currentDetail?.bookView?.id != -1) {
                    selectTab(3)
                }
            }

            R.id.tv_ask -> {
                AskEntry.open(
                    this,
                    tvBookTitleInvisible.text.toString(),
                    tvBookContent.text.toString()
                )
            }

            R.id.tv_zhujie -> {
                // 原 um_024 统计点（友盟已退役）
                if (currentDetail?.bookView?.id != -1) {
                    lastSelectedTabId = R.id.tv_zhujie
                    selectTab(1)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_book_detail)
        openDictDatabase()

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height

        book = intent.getSerializableExtra("Book") as? Book
        inputBookView = intent.getSerializableExtra("BookView") as? BookView
        presenter = BookDetailPresenter(this)

        findViews()
        applyStatusBarInsets()
        animateBottomBarByOffset(400, 4000)
        bindBook()
    }

    override fun onDestroy() {
        aiSpeech?.shutdown()
        closeDatabase()
        super.onDestroy()
    }

    override fun onPause() {
        super.onPause()
        appBar.removeOnOffsetChangedListener(this)
    }

    override fun onResume() {
        super.onResume()
        appBar.addOnOffsetChangedListener(this)
    }

    companion object {
        /** 原字段 I。 */
        private const val TAG = "BookDetailActivity"

        /** 原无静态入口；按搜索页动态启动需求提供指定章节启动。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, bookView: BookView, sourceView: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                sourceView,
                activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailActivity::class.java)
            intent.putExtra("BookView", bookView)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 典籍入口启动（供搜索页/列表页调用）。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, book: Book, sourceView: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                sourceView,
                activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 多共享元素启动（与横排/竖排详情页保持同名同参）。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, book: Book, shared: Array<Pair<View, String>>) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                *shared.map {
                    androidx.core.util.Pair<View, String>(it.first, it.second)
                }.toTypedArray()
            )
            val intent = Intent(activity, BookDetailActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }
    }
}
