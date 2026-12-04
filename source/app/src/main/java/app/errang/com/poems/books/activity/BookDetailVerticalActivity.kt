package app.errang.com.poems.books.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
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
import app.errang.com.poems.gateway.EdgeTapSetting
import app.errang.com.poems.gateway.SystemSpeech
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.poems.text.PoemFormatter
import app.errang.com.poems.widget.SlideCoverView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import app.zengpu.com.utilskit.widget.textView.VerticalTextView
import com.ShiWen.R

/**
 * 典籍竖排阅读页（jadx 蓝本：books/activity/BookDetailVerticalActivity.java）。
 *
 * 竖排正文 + 左右滑动封面 + 章目/注解/译文/赏析四栏 + 分页翻章 + 收藏 + 逐字翻译。
 *
 * 混淆成员「原名 → 新名」对照（字段）：
 * - k → ivBack；l → tvFavorite；m → llShareFavorite；n → rlTopbar；o → tvAuthorV；
 *   p → rlAuthor；q → rlBookContent；r → tvBookTitle；s → tvBookTitleInvisible；
 *   t → tvBookTitleSmall；u → tvChapter；v → tvContent；w → tvZhujie；x → tvFanyi；
 *   y → tvShangxi；z → rlZhujie；A → rlFanyi；B → rlShangxi；C → tvBookContent；
 *   D → tvBookZhujie；E → tvBookFanyi；F → tvBookShangxi；G → cvCover；H → cvBottomBar；
 *   I → tvBookPage；J → scvCover；K → hsvView；L → rlRoot；N/O → screenWidth/screenHeight；
 *   S → coverExpanded；T → animating；U → coverOffset；V → lastTabId；W → pageCount；
 *   X → currentPage；Y → paged；Z → lastTouchRawX；aa → firstRender；
 *   ab → chapterCache；ac → chapter；ad → presenter；ae → book；af → bookView；
 *   ag → lastCoverExpandedState
 *
 * 混淆方法「原名 → 新名」：
 * - A() → buildFavoriteItem()；B() → bindInteraction()；C() → showChapterList()；
 *   a(int,boolean,boolean) → selectTab(...)；a(View,float,float) → animateCoverIfNeeded(...)；
 *   static a(...) → start(...)；a(boolean) → setCoverExpanded(...)；
 *   b(View,float,float) → animateVertical(...)；b(String) → splitPages(...)；
 *   b(boolean) → changeChapter(...)；c(View,float,float) → animateHorizontal(...)；
 *   c(String) → bindFanYi(...)；c(boolean) → applyCoverState(...)；
 *   c(boolean,boolean) → renderChapter(...)；d(int) → handlePageTurn(...)；
 *   d(String) → showHanziPopup(...)；d(boolean) → setTabsEnabled(...)；e(int) → chapterIndex(...)；
 *   n() → findViews()；o() → applyStatusBarInsets()；w() → applyLegacyCards()；
 *   x() → bindBook()；y() → applyReadSettings()；z() → refreshFavoriteState()；
 *   a(float) → onOffsetChanged(...)；a(Book) → showBook(...)；a(BookViewDetail) → showChapter(...)；
 *   a(String,String) → onMessage(...)；a(boolean,boolean) → onFavoriteResult(...)；
 *   c(String,String)（VerticalTextView 回调）→ onTextAction(...)
 */
class BookDetailVerticalActivity : BaseActivity(), View.OnClickListener,
    BookDetailPresenter.View, SlideCoverView.OnOffsetChangedListener {

    private lateinit var ivBack: ImageView
    private lateinit var tvFavorite: TextView
    private lateinit var llShareFavorite: LinearLayout
    private lateinit var rlTopbar: RelativeLayout
    private lateinit var tvAuthorV: TextView
    private lateinit var rlAuthor: RelativeLayout
    private lateinit var rlBookContent: RelativeLayout
    private lateinit var tvBookTitle: TextView
    private lateinit var tvBookTitleInvisible: TextView
    private lateinit var tvBookTitleSmall: TextView
    private lateinit var tvChapter: TextView
    private lateinit var tvContent: TextView
    private lateinit var tvZhujie: TextView
    private lateinit var tvFanyi: TextView
    private lateinit var tvShangxi: TextView
    private lateinit var tvAsk: TextView
    private lateinit var rlZhujie: RelativeLayout
    private lateinit var rlFanyi: RelativeLayout
    private lateinit var rlShangxi: RelativeLayout
    private lateinit var tvBookContent: VerticalTextView
    private lateinit var tvBookZhujie: VerticalTextView
    private lateinit var tvBookFanyi: VerticalTextView
    private lateinit var tvBookShangxi: VerticalTextView
    private lateinit var cvCover: CardView
    private lateinit var cvBottomBar: CardView
    private lateinit var tvBookPage: TextView
    private lateinit var scvCover: SlideCoverView
    private lateinit var hsvView: HorizontalScrollView
    private lateinit var rlRoot: RelativeLayout

    private var screenWidth = 0
    private var screenHeight = 0

    private var coverExpanded = false
    private var animating = false
    private val coverOffset = 500f

    private var lastTabId = 0
    private var pageCount = 1
    private var currentPage = 1
    private var lastTouchRawX = 0
    private var firstRender = true

    /** 滚动换章手势起点。 */
    private var gestureDownX = 0f
    private var gestureDownY = 0f
    private var gestureDownTime = 0L
    private var gestureTracking = false

    private val chapterCache: MutableMap<Int, BookViewDetail> = HashMap()
    private var lastCoverExpandedState = false

    private lateinit var chapter: BookViewDetail
    private lateinit var presenter: BookDetailPresenter
    private var book: Book? = null
    private var aiSpeech: SystemSpeech? = null
    private var bookView: BookView? = null

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_book_detail_vertical)
        openDictDatabase()
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height
        book = intent.getSerializableExtra("Book") as? Book
        bookView = intent.getSerializableExtra("BookView") as? BookView
        presenter = BookDetailPresenter(this)
        findViews()
        applyStatusBarInsets()
        applyLegacyCards()
        applyReadSettings()
        bindBook()
    }

    override fun onDestroy() {
        aiSpeech?.shutdown()
        closeDatabase()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        observeChapterGesture(ev)
        return super.dispatchTouchEvent(ev)
    }

    /** 滚动模式：章尾继续同向滑换下一章，章首反向滑换上一章。 */
    private fun observeChapterGesture(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureTracking = false
                if (EdgeTapSetting.enabled(this)) return
                if (tvBookContent.visibility != View.VISIBLE) return
                if (scvCover.isCoverShown()) return
                if (hitView(rlTopbar, ev.rawX, ev.rawY) || hitView(cvBottomBar, ev.rawX, ev.rawY)) return
                gestureDownX = ev.rawX
                gestureDownY = ev.rawY
                gestureDownTime = ev.eventTime
                gestureTracking = true
            }
            MotionEvent.ACTION_UP -> {
                if (!gestureTracking) return
                gestureTracking = false
                if (ev.eventTime - gestureDownTime > 800L) return
                val dx = ev.rawX - gestureDownX
                val dy = ev.rawY - gestureDownY
                if (Math.abs(dx) < screenWidth * 0.15f || Math.abs(dx) <= Math.abs(dy) * 1.2f) return
                val ltr = ReadSettings.isLeftToRight
                val atEnd = if (ltr) !hsvView.canScrollHorizontally(1) else !hsvView.canScrollHorizontally(-1)
                val atStart = if (ltr) !hsvView.canScrollHorizontally(-1) else !hsvView.canScrollHorizontally(1)
                val forward = if (ltr) dx < 0f else dx > 0f
                if (atEnd && forward) {
                    changeChapter(true)
                } else if (atStart && !forward) {
                    changeChapter(false)
                }
            }
            MotionEvent.ACTION_CANCEL -> gestureTracking = false
        }
    }

    private fun hitView(view: View?, x: Float, y: Float): Boolean {
        val target = view ?: return false
        if (target.visibility != View.VISIBLE) return false
        val rect = Rect()
        if (!target.getGlobalVisibleRect(rect)) return false
        return rect.contains(x.toInt(), y.toInt())
    }

    private fun isFirstChapter(): Boolean {
        val bookviews = book?.bookViews?.bookviews ?: return true
        if (bookviews.isEmpty()) return true
        val firstId = bookviews[if (bookviews.size > 1 && bookviews[0].id == -1) 1 else 0].id
        return chapter.bookView?.id == firstId
    }

    /** 原 A()：构造收藏项（type 固定 2，表示典籍）。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val chapterBookView = chapter.bookView
        var nameStr = chapterBookView?.nameStr ?: ""
        val fenlei = chapterBookView?.fenlei
        if (!StringUtils.isEmpty(fenlei)) {
            nameStr = "$fenlei • $nameStr"
        }
        item.name = (book?.bookBaseInfo?.nameStr ?: "") + " • " + nameStr
        item.author = chapterBookView?.author
        val parts = PoemFormatter.formatContent(chapterBookView?.cont, "文言文").split("。")
        var cont = parts[0] + "。"
        if (parts.size > 1) {
            cont = cont + parts[1] + "。"
        }
        item.cont = cont.replace("\n", "").replace(" ", "").replace("\u3000\u3000", "")
        item.type = 2
        item.typeId = chapterBookView?.id ?: 0
        item.typeIdStr = ""
        FavoriteSupport.adjustLocalFavorite(item)
        return item
    }

    /** 原 B()：正文区域点击/触摸（展开封面、竖排翻页）。 */
    private fun bindInteraction() {
        val clickListener = View.OnClickListener { view ->
            if (scvCover.isInitScrollEnabled()) {
                scvCover.setInitScroll(false)
            }
            if (scvCover.isFullScrollEnabled()) {
                scvCover.setFullScroll(false)
            }
            if (view.id != R.id.tv_book_content ||
                (lastTouchRawX > screenWidth / 3 && lastTouchRawX < (screenWidth * 2) / 3) ||
                !EdgeTapSetting.enabled(this)
            ) {
                setCoverExpanded(!coverExpanded)
            } else {
                handlePageTurn(lastTouchRawX)
            }
        }
        tvBookContent.setOnClickListener(clickListener)
        tvBookZhujie.setOnClickListener(clickListener)
        tvBookFanyi.setOnClickListener(clickListener)
        tvBookShangxi.setOnClickListener(clickListener)
        tvBookContent.setOnTouchListener { _, motionEvent ->
            if (scvCover.isInitScrollEnabled()) {
                scvCover.setInitScroll(false)
            }
            if (scvCover.isFullScrollEnabled()) {
                scvCover.setFullScroll(false)
            }
            if (motionEvent.action == MotionEvent.ACTION_UP) {
                lastTouchRawX = motionEvent.rawX.toInt()
            }
            tvBookContent.onTouchEvent(motionEvent)
        }
    }

    /** 原 C()：章目弹窗（左侧淡入，条目高亮当前章）。 */
    private fun showChapterList() {
        val topBarHeight = rlTopbar.measuredHeight +
            (rlTopbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val view = layoutInflater.inflate(R.layout.dialog_book_chapter, null, false)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        val recyclerView = view.findViewById<RecyclerView>(R.id.rv_chapter_list)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val bookviews: MutableList<BookView> =
            book?.bookViews?.bookviews ?: mutableListOf()
        var selectedIndex = 0
        for (index in bookviews.indices) {
            if (chapter.bookView?.id == bookviews[index].id) {
                bookviews[index].isSelected = true
                selectedIndex = index
            } else {
                bookviews[index].isSelected = false
            }
        }
        val adapter = BookChapterAdapter(R.layout.item_dialog_book_chapter, bookviews)
        recyclerView.adapter = adapter
        recyclerView.clearFocus()
        recyclerView.scrollToPosition(selectedIndex)
        val popupWindow = PopupWindow(
            view,
            (screenWidth * 3) / 5,
            (screenHeight - topBarHeight * 3) - cvBottomBar.measuredHeight,
            true
        )
        popupWindow.isFocusable = true
        popupWindow.isOutsideTouchable = true
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.animationStyle = R.style.PopWindowAnimationFadeLeftIn
        popupWindow.showAtLocation(rlTopbar, Gravity.TOP or Gravity.LEFT, 10, topBarHeight * 2)
        adapter.setOnItemClickListener { _, _, position ->
            popupWindow.dismiss()
            val item = adapter.getItem(position) ?: return@setOnItemClickListener
            val targetId = item.id
            if (bookView?.id == targetId) {
                presenter.loadChapter(this, targetId)
            }
            if (!chapterCache.containsKey(targetId)) {
                presenter.loadChapter(this, targetId)
            } else if (chapter.bookView?.id != targetId) {
                val cached = chapterCache[targetId]
                if (cached != null) {
                    chapter = cached
                    renderChapter(false, true)
                }
            }
        }
    }

    /** 原 a(int,boolean,boolean)：切换底部栏目并同步正文/标题/页码状态。 */
    private fun selectTab(index: Int, initScroll: Boolean, fullScroll: Boolean) {
        if (initScroll != scvCover.isInitScrollEnabled()) {
            scvCover.setInitScroll(initScroll)
        }
        if (fullScroll != scvCover.isFullScrollEnabled()) {
            scvCover.setFullScroll(fullScroll)
        }
        tvContent.isSelected = index == 0
        tvZhujie.isSelected = index == 1
        tvFanyi.isSelected = index == 2
        tvShangxi.isSelected = index == 3
        val accent = ContextCompat.getColor(this, R.color.colorAccent)
        val normal = ContextCompat.getColor(this, R.color.color_poem_content)
        tvContent.setTextColor(if (index == 0) accent else normal)
        tvZhujie.setTextColor(if (index == 1) accent else normal)
        tvFanyi.setTextColor(if (index == 2) accent else normal)
        tvShangxi.setTextColor(if (index == 3) accent else normal)
        tvBookContent.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvBookZhujie.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvBookFanyi.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvBookShangxi.visibility = if (index == 3) View.VISIBLE else View.GONE
        if (chapter.isMutiPage) {
            tvBookPage.visibility = if (index != 0) View.GONE else View.VISIBLE
        }
        var nameStr = chapter.bookView?.nameStr ?: ""
        val fenlei = chapter.bookView?.fenlei
        if (!StringUtils.isEmpty(fenlei)) {
            nameStr = "$fenlei • $nameStr"
        }
        var title = (book?.bookBaseInfo?.nameStr ?: "") + " • " + nameStr
        if (index != 0) {
            title += when (index) {
                1 -> " 注解"
                2 -> " 译文"
                else -> " 赏析"
            }
        }
        tvBookTitleSmall.setText(title)
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 a(View,float,float)：封面纵向动画（带结束回写状态）。 */
    private fun animateCoverIfNeeded(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((coverExpanded && delta < 0f) || (!coverExpanded && delta > 0f)) {
            animating = true
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    coverExpanded = !coverExpanded
                    animating = false
                    if (coverExpanded || Build.VERSION.SDK_INT > 19) {
                        return
                    }
                    cvBottomBar.translationY = cvBottomBar.cardElevation * 1.1f
                }
            })
        }
    }

    /** 原 a(boolean)：记录展开态后执行显隐。 */
    private fun setCoverExpanded(expanded: Boolean) {
        applyCoverState(expanded)
        lastCoverExpandedState = expanded
    }

    /** 原 b(View,float,float)：无回调的纵向动画（低版本状态栏用）。 */
    private fun animateVertical(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((coverExpanded && delta > 0f) || (!coverExpanded && delta < 0f)) {
            AppLog.d("CustomStatusBar", "CustomStatusBar anim")
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
        }
    }

    /** 原 b(boolean)：上一章 / 下一章。 */
    private fun changeChapter(next: Boolean) {
        val bookviews = book?.bookViews?.bookviews ?: return
        if (bookviews.isEmpty()) {
            return
        }
        val currentId = chapter.bookView?.id ?: return
        val lastId = bookviews[bookviews.size - 1].id
        val firstId = bookviews[if (bookviews.size > 1 && bookviews[0].id == -1) 1 else 0].id
        val index = chapterIndex(currentId)
        var targetId = currentId
        if (next) {
            if (currentId == lastId) {
                ToastUtils.show(this, "已至书末，您终于阅读完了！")
                targetId = currentId
            } else {
                val targetIndex = index + 1
                ToastUtils.show(this, "下一章：" + bookviews[targetIndex].nameStr)
                targetId = bookviews[targetIndex].id
            }
        } else if (currentId == firstId) {
            ToastUtils.show(this, "已是第一页了哟...")
            targetId = currentId
        } else if (currentId != -1) {
            val targetIndex = index - 1
            ToastUtils.show(this, "上一章：" + bookviews[targetIndex].nameStr)
            targetId = bookviews[targetIndex].id
        }
        if (targetId != currentId) {
            if (bookView?.id == targetId) {
                presenter.loadChapter(this, targetId)
            }
            if (!chapterCache.containsKey(targetId)) {
                presenter.loadChapter(this, targetId)
            } else if (chapter.bookView?.id != targetId) {
                val cached = chapterCache[targetId]
                if (cached != null) {
                    chapter = cached
                    renderChapter(false, true)
                }
            }
        }
    }

    /** 原 c(View,float,float)：横向 300ms 动画。 */
    private fun animateHorizontal(view: View, from: Float, to: Float) {
        val animator = ObjectAnimator.ofFloat(view, "translationX", from, to)
        animator.duration = 300L
        animator.start()
    }

    /** 原 c(String)：拆分「注释」并把译文/注解分别填到对应控件。 */
    private fun bindFanYi(text: String) {
        if (text.contains("注释")) {
            val parts = text.split("注释")
            tvBookZhujie.setText(parts.getOrNull(1) ?: "")
            tvBookFanyi.setText(parts[0])
        } else {
            tvBookZhujie.setText("暂无注解")
            tvBookFanyi.setText(text)
        }
        tvBookZhujie.requestLayout()
        tvBookFanyi.requestLayout()
    }

    /** 原 c(boolean)：展开/收起封面时底栏、状态栏、收藏按钮的联动。 */
    private fun applyCoverState(expanded: Boolean) {
        llShareFavorite.visibility = if (chapter.bookView?.id != -1) View.VISIBLE else View.GONE
        if (expanded) {
            if (animating || coverExpanded) {
                return
            }
            animateCoverIfNeeded(cvBottomBar, 0f, coverOffset)
            if (Build.VERSION.SDK_INT <= 19) {
                customStatusBar?.let { animateVertical(it, 0f, -coverOffset / 2f) }
            } else {
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
            val target = if (ReadSettings.isLeftToRight) shareHideOffset() else -shareHideOffset()
            animateHorizontal(llShareFavorite, 0f, target)
            return
        }
        if (animating || !coverExpanded) {
            return
        }
        animateCoverIfNeeded(cvBottomBar, coverOffset, 0f)
        if (Build.VERSION.SDK_INT <= 19) {
            customStatusBar?.let { animateVertical(it, -coverOffset / 2f, 0f) }
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        val from = if (ReadSettings.isLeftToRight) shareHideOffset() else -shareHideOffset()
        animateHorizontal(llShareFavorite, from, 0f)
    }

    /** v212：整组移出父容器宽度，避免原先只移 coverOffset/2 时边缘漏出图标。 */
    private fun shareHideOffset(): Float {
        val parentWidth = (llShareFavorite.parent as? View)?.width ?: 0
        return if (parentWidth > 0) parentWidth.toFloat() else coverOffset
    }

    /** 原 c(boolean,boolean)：渲染当前章节（正文、注解、译文、赏析、底栏）。 */
    private fun renderChapter(initScroll: Boolean, fullScroll: Boolean) {
        tvBookContent.gravity = (if (ReadSettings.isLeftToRight) {
            Gravity.LEFT
        } else {
            Gravity.RIGHT
        }) or Gravity.CENTER_VERTICAL
        tvBookContent.setText(PoemFormatter.formatVertical(chapter.bookView?.cont, "文言文"))
        tvBookContent.requestLayout()
        currentPage = 1
        pageCount = 1
        tvBookPage.visibility = View.GONE
        var nameStr = chapter.bookView?.nameStr ?: ""
        val fenlei = chapter.bookView?.fenlei
        if (!StringUtils.isEmpty(fenlei)) {
            nameStr = "$fenlei • $nameStr"
        }
        val title = (book?.bookBaseInfo?.nameStr ?: "") + " • " + nameStr
        tvBookTitleSmall.setText(title)
        tvBookTitleInvisible.setText(title)
        val fanYiDetail = chapter.fanYiDetail
        if (fanYiDetail == null || StringUtils.isEmpty(fanYiDetail.cont)) {
            rlZhujie.visibility = View.GONE
            rlFanyi.visibility = View.GONE
        } else {
            rlZhujie.visibility = View.VISIBLE
            rlFanyi.visibility = View.VISIBLE
            bindFanYi(PoemFormatter.formatVertical(fanYiDetail.cont, "文言文"))
        }
        val shangXiDetail = chapter.shangXiDetail
        if (shangXiDetail == null || StringUtils.isEmpty(shangXiDetail.cont)) {
            rlShangxi.visibility = View.GONE
        } else {
            rlShangxi.visibility = View.VISIBLE
            tvBookShangxi.setText(PoemFormatter.formatVertical(shangXiDetail.cont, "文言文"))
            tvBookShangxi.requestLayout()
        }
        if (rlZhujie.visibility == View.GONE && rlFanyi.visibility == View.GONE &&
            rlShangxi.visibility == View.GONE &&
            (book?.bookViews?.bookviews?.size == 0 || book?.bookViews?.bookviews?.size == 1)
        ) {
            cvBottomBar.visibility = View.GONE
        }
        selectTab(0, initScroll, fullScroll)
        refreshFavoriteState()
        bindInteraction()
        applyCoverState(lastCoverExpandedState)
        scvCover.setFirstChapter(isFirstChapter())
        aiSpeech?.shutdown()
        aiSpeech = SystemSpeech.forBook(
            this, title,
            PoemFormatter.formatVertical(chapter.bookView?.cont, "文言文")
        )
    }

    /** 原 d(int)：竖排翻页（按屏幕宽度 1/3、2/3 分界，整章连续时直接换章）。 */
    private fun handlePageTurn(rawX: Int) {
        if (ReadSettings.isLeftToRight) {
            if (rawX >= (screenWidth * 2) / 3) {
                changeChapter(true)
            } else if (rawX <= screenWidth / 3) {
                changeChapter(false)
            }
            return
        }
        if (rawX <= screenWidth / 3) {
            changeChapter(true)
        } else if (rawX >= (screenWidth * 2) / 3) {
            changeChapter(false)
        }
    }

    /** 原 d(String)：弹出逐字翻译。 */
    private fun showHanziPopup(text: String) {
        val topBarHeight = rlTopbar.measuredHeight +
            (rlTopbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val view = layoutInflater.inflate(R.layout.dialog_hanzi_fanyi, null, false)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        val content = view.findViewById<SelectableTextView>(R.id.tv_content)
        content.setText(text)
        if (text.contains("没有结果")) {
            content.setTextJustify(false)
            content.gravity = Gravity.CENTER
        }
        val popup = PopupWindow(
            view,
            (screenWidth * 3) / 4,
            (screenHeight - (topBarHeight * 3)) - cvBottomBar.measuredHeight,
            true
        )
        popup.isFocusable = true
        popup.isOutsideTouchable = false
        popup.setBackgroundDrawable(ColorDrawable(0))
        popup.animationStyle = R.style.PopWindowAnimationFadeRightIn
        popup.showAtLocation(rlTopbar, Gravity.TOP or Gravity.RIGHT, 10, topBarHeight * 2)
    }

    /** 原 d(boolean)：控制底部栏目与收藏按钮可用性。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvChapter.isEnabled != enabled) tvChapter.isEnabled = enabled
        if (tvContent.isEnabled != enabled) tvContent.isEnabled = enabled
        if (tvZhujie.isEnabled != enabled) tvZhujie.isEnabled = enabled
        if (tvFanyi.isEnabled != enabled) tvFanyi.isEnabled = enabled
        if (tvShangxi.isEnabled != enabled) tvShangxi.isEnabled = enabled
        if (tvFavorite.isEnabled != enabled) tvFavorite.isEnabled = enabled
    }

    /** 原 e(int)：章节 id 在目录中的下标。 */
    private fun chapterIndex(id: Int): Int {
        val bookviews = book?.bookViews?.bookviews ?: return -1
        for (index in bookviews.indices) {
            if (id == bookviews[index].id) {
                return index
            }
        }
        return -1
    }

    /** 原 n()：找控件并挂点击监听。 */
    private fun findViews() {
        ivBack = findViewById(R.id.iv_back)
        tvFavorite = findViewById(R.id.tv_favorite)
        llShareFavorite = findViewById(R.id.ll_share_favorite)
        rlTopbar = findViewById(R.id.rl_topbar)
        tvAuthorV = findViewById(R.id.tv_author_v)
        rlAuthor = findViewById(R.id.rl_author)
        tvContent = findViewById(R.id.tv_content)
        tvZhujie = findViewById(R.id.tv_zhujie)
        tvFanyi = findViewById(R.id.tv_fanyi)
        tvShangxi = findViewById(R.id.tv_shangxi)
        tvAsk = findViewById(R.id.tv_ask)
        rlZhujie = findViewById(R.id.rl_zhujie)
        rlFanyi = findViewById(R.id.rl_fanyi)
        rlShangxi = findViewById(R.id.rl_shangxi)
        cvCover = findViewById(R.id.cv_cover)
        cvBottomBar = findViewById(R.id.cv_bottom_bar)
        rlBookContent = findViewById(R.id.rl_book_content)
        tvBookTitle = findViewById(R.id.tv_book_title)
        tvBookTitleInvisible = findViewById(R.id.tv_book_title_inVisible)
        tvBookTitleSmall = findViewById(R.id.tv_book_title_small)
        tvChapter = findViewById(R.id.tv_chapter)
        tvBookContent = findViewById(R.id.tv_book_content)
        tvBookZhujie = findViewById(R.id.tv_book_zhujie)
        tvBookFanyi = findViewById(R.id.tv_book_fanyi)
        tvBookShangxi = findViewById(R.id.tv_book_shangxi)
        tvBookPage = findViewById(R.id.tv_book_page)
        scvCover = findViewById(R.id.scv_cover)
        hsvView = findViewById(R.id.hsv_view)
        rlRoot = findViewById(R.id.rl_root)
        tvChapter.setOnClickListener(this)
        tvContent.setOnClickListener(this)
        tvZhujie.setOnClickListener(this)
        tvFanyi.setOnClickListener(this)
        tvShangxi.setOnClickListener(this)
        tvAsk.setOnClickListener(this)
        ivBack.setOnClickListener(this)
        tvFavorite.setOnClickListener(this)
    }

    /** 原 o()：状态栏高度下沉顶部栏与返回键。 */
    private fun applyStatusBarInsets() {
        val statusBarHeight = SystemBarHelper.getStatusBarHeight(this)
        (rlTopbar.layoutParams as ViewGroup.MarginLayoutParams).topMargin = statusBarHeight
        (ivBack.layoutParams as ViewGroup.MarginLayoutParams).topMargin = statusBarHeight
    }

    /** 原 w()：低版本 CardView 阴影/圆角兜底。 */
    private fun applyLegacyCards() {
        legacyCardElevation(cvCover, cvCover.cardElevation.toInt(), false)
        legacyCardElevation(cvBottomBar, cvCover.cardElevation.toInt(), true)
        legacyCardRadius(cvCover)
        legacyCardRadius(cvBottomBar)
    }

    /** 原 x()：标题、作者与竖排阅读方向布局。 */
    private fun bindBook() {
        var bookName = ""
        var author = ""
        var chaodai = ""
        book?.let {
            bookName = it.bookBaseInfo?.nameStr ?: ""
            author = it.bookBaseInfo?.author ?: ""
            chaodai = it.bookBaseInfo?.chaodai ?: ""
        }
        bookView?.let {
            bookName = it.bookName ?: ""
            author = it.author ?: ""
        }
        var titleText = PoemFormatter.splitVertical(bookName)
        var authorText = PoemFormatter.splitVertical(author)
        if (!StringUtils.isEmpty(chaodai)) {
            authorText = "︻\n" + PoemFormatter.splitVertical(chaodai) + "\n︼\n " + authorText
        }
        if (StringUtils.isEmpty(titleText)) {
            titleText = "NULL"
        }
        tvBookTitle.setText(titleText)
        tvAuthorV.setText(authorText)
        tvBookContent.setCustomActionMenuCallBack(verticalMenuCallback)
        scvCover.setOnOffsetChangedListener(this)
        if (!ReadSettings.isLeftToRight) {
            val titleSmallParams = tvBookTitleSmall.layoutParams as RelativeLayout.LayoutParams
            titleSmallParams.addRule(RelativeLayout.ALIGN_PARENT_RIGHT, R.id.rl_topbar)
            titleSmallParams.topMargin = xdp(30)
            titleSmallParams.leftMargin = xdp(50)
            titleSmallParams.rightMargin = xdp(50)
            tvBookTitleSmall.layoutParams = titleSmallParams
            tvBookTitleSmall.gravity = Gravity.RIGHT
            val shareParams = llShareFavorite.layoutParams as RelativeLayout.LayoutParams
            shareParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT, R.id.rl_topbar)
            shareParams.topMargin = xdp(40)
            shareParams.leftMargin = xdp(50)
            shareParams.rightMargin = xdp(50)
            llShareFavorite.layoutParams = shareParams
            val titleParams = tvBookTitle.layoutParams as RelativeLayout.LayoutParams
            titleParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT, R.id.rl_author)
            titleParams.topMargin = xdp(200)
            titleParams.leftMargin = xdp(150)
            tvBookTitle.layoutParams = titleParams
            val authorParams = tvAuthorV.layoutParams as RelativeLayout.LayoutParams
            authorParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT, R.id.rl_author)
            authorParams.addRule(RelativeLayout.ALIGN_BOTTOM, R.id.tv_book_title)
            authorParams.bottomMargin = xdp(15)
            authorParams.leftMargin = xdp(310)
            tvAuthorV.layoutParams = authorParams
        }
        book?.bookViews?.bookviews?.firstOrNull()?.let {
            presenter.loadChapter(this, it.id)
        }
        bookView?.let { currentBookView ->
            val detail = BookViewDetail()
            detail.bookView = currentBookView
            detail.fanYiDetail = BookViewFanYi().apply { cont = "暂无翻译" }
            detail.shangXiDetail = BookViewFanYi().apply { cont = "暂无赏析" }
            chapter = detail
            presenter.loadBook(this, currentBookView.bookID)
        }
    }

    /** v284：xN 刻度已换绝对 dp（xN×0.4549dp），这里按同一口径取像素。 */
    private fun xdp(value: Int): Int = (value * 0.4549f * resources.displayMetrics.density).toInt()

    /** 原 y()：按阅读设置初始化正文控件（字号、行距、字距、下划线、菜单）。 */
    private fun applyReadSettings() {
        val leftToRight = ReadSettings.isLeftToRight
        scvCover.setLeftToRight(leftToRight)
        val textSize = ReadSettings.textSize.toFloat()
        val lineSpacing = ReadSettings.lineSpacing.toFloat()
        val charSpacing = ReadSettings.charSpacing.toFloat()
        val underLine = ReadSettings.isUnderLine
        val accent = ContextCompat.getColor(this, R.color.colorAccent)
        tvBookContent.setTextSize(1, textSize)
        tvBookFanyi.setTextSize(1, textSize)
        tvBookZhujie.setTextSize(1, textSize)
        tvBookShangxi.setTextSize(1, textSize)
        tvBookContent
            .setTextLeftToRight(leftToRight)
            .setLineSpacingExtraDp(lineSpacing)
            .setCharSpacingExtraDp(charSpacing)
            .setUnderLine(underLine)
            .setShowActionMenu(true)
            .setUnderLineColor(accent)
            .setUnderLineWidth(0.5f)
            .setUnderLineOffsetDp(3.0f)
            .setTextHeightLightColor(accent)
        applyReadStyle(tvBookFanyi, leftToRight, lineSpacing, charSpacing, underLine, accent)
        applyReadStyle(tvBookZhujie, leftToRight, lineSpacing, charSpacing, underLine, accent)
        applyReadStyle(tvBookShangxi, leftToRight, lineSpacing, charSpacing, underLine, accent)
    }

    /** 原 y() 中 D/E/F 的样式链（showActionMenu=false + 按方向设置 gravity）。 */
    private fun applyReadStyle(
        view: VerticalTextView,
        leftToRight: Boolean,
        lineSpacing: Float,
        charSpacing: Float,
        underLine: Boolean,
        accent: Int
    ) {
        view.setTextLeftToRight(leftToRight)
            .setLineSpacingExtraDp(lineSpacing)
            .setCharSpacingExtraDp(charSpacing)
            .setUnderLine(underLine)
            .setShowActionMenu(false)
            .setUnderLineColor(accent)
            .setUnderLineWidth(0.5f)
            .setUnderLineOffsetDp(3.0f)
            .setTextHeightLightColor(accent)
        view.gravity = (if (leftToRight) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL
    }

    /** 原 z()：刷新收藏按钮状态（前言不显示收藏）。 */
    private fun refreshFavoriteState() {
        if ((chapter.bookView?.id ?: 0) == -1) {
            tvFavorite.visibility = View.GONE
            return
        }
        tvFavorite.visibility = View.VISIBLE
        tvFavorite.isActivated = FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 a(float)：封面滑动偏移回调。 */
    override fun onOffsetChanged(factor: Float) {
        AppLog.d(TAG, "offsetFactor： $factor")
        rlAuthor.alpha = factor
        rlBookContent.alpha = 1.0f - factor
        setTabsEnabled(factor.toDouble() <= 0.1)
    }

    /** 原 a(Book)：典籍目录加载完成。 */
    override fun showBook(book: Book) {
        LoadingUtils.dismiss()
        this.book = book
        chapter.isMutiPage = false
        chapterCache[chapter.bookView?.id ?: 0] = chapter
        renderChapter(firstRender, true)
        firstRender = false
    }

    /** 原 a(BookViewDetail)：章节加载完成。 */
    override fun showChapter(detail: BookViewDetail) {
        LoadingUtils.dismiss()
        val incomingBookView = bookView
        if (incomingBookView != null && incomingBookView.id == detail.bookView?.id) {
            bookView = null
        }
        chapter = detail
        val chapterId = detail.bookView?.id ?: 0
        if (chapterId == -1) {
            detail.bookView?.let {
                it.cont = PoemFormatter.formatVertical(book?.bookBaseInfo?.cont, "文言文")
            }
        } else {
            detail.isMutiPage = false
        }
        chapterCache[chapterId] = detail
        renderChapter(firstRender, true)
        firstRender = false
    }

    /** 原 a(String,String)：加载失败提示。 */
    override fun onMessage(message: String, action: String?) {
        LoadingUtils.dismiss()
        if (action == "fanyi") {
            tvBookFanyi.setText("好像出问题了哦")
            tvBookZhujie.setText("好像出问题了哦")
            selectTab(if (lastTabId == R.id.tv_zhujie) 1 else 2, false, true)
        } else if (action != "shangxi") {
            ToastUtils.show(this, message)
        } else {
            tvBookShangxi.setText("好像出问题了哦")
            selectTab(3, false, true)
        }
    }

    /** 原 a(boolean,boolean)：收藏结果（add=是否加入，success=是否成功）。 */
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

    /**
     * 原 VerticalTextView.a 的实现（原 Activity 直接 implements）。
     * 这里用匿名对象注入，避免与 BaseActivity 中同签名的 SelectableTextView 回调发生覆盖冲突。
     */
    private val verticalMenuCallback = object : VerticalTextView.MenuCallback {
        override fun onActionMenu(menu: VerticalTextView.ActionMenu): Boolean {
            menu.setActionMenuBgColor(-1157627904)
            menu.setActionList(listOf("翻译"))
            return false
        }

        override fun onAction(action: String, selected: String) {
            onTextAction(action, selected)
        }
    }

    /** 原 c(String,String)：选字菜单动作（全选/复制/翻译）。 */
    override fun onTextAction(action: String?, text: String?) {
        if (action == null || text == null) {
            return
        }
        if (action == "全选") {
            // 友盟打点：um_018
        }
        if (action == "复制") {
            // 友盟打点：um_019
        }
        if (action == "翻译") {
            // 友盟打点：um_020
            val word = text.replace(" ", "")
            if (!StringUtils.isEmpty(word) && word.length <= 4) {
                val meanings = dbHelper?.queryDictMeanings(word)
                if (meanings != null) {
                    var result = ""
                    for ((key, value) in meanings) {
                        result = result + PoemFormatter.colorizeDict(key, value) + "\n\n\n"
                    }
                    if (!StringUtils.isEmpty(result.replace("\n", ""))) {
                        showHanziPopup(result)
                        return
                    }
                }
            }
            showHanziPopup("没有结果")
        }
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.iv_back -> onBackPressed()
            R.id.tv_chapter -> {
                // 友盟打点：um_022
                showChapterList()
            }
            R.id.tv_content -> {
                // 友盟打点：um_023
                selectTab(0, false, true)
            }
            R.id.tv_fanyi -> {
                // 友盟打点：um_025
                if (chapter.bookView?.id != -1) {
                    lastTabId = R.id.tv_fanyi
                    selectTab(2, false, true)
                }
            }
            R.id.tv_favorite -> {
                if (tvFavorite.isActivated) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 友盟打点：um_021_1
                    presenter.addFavorite(this, buildFavoriteItem())
                }
            }
            R.id.tv_shangxi -> {
                // 友盟打点：um_026
                if (chapter.bookView?.id != -1) {
                    selectTab(3, false, true)
                }
            }
            R.id.tv_ask -> {
                AskEntry.open(this, tvBookTitleSmall.text.toString(), tvBookContent.text.toString())
            }
            R.id.tv_zhujie -> {
                // 友盟打点：um_024
                if (chapter.bookView?.id != -1) {
                    lastTabId = R.id.tv_zhujie
                    selectTab(1, false, true)
                }
            }
        }
    }

    companion object {
        private const val TAG = "BookDetailVerticalActivity"

        /** 原 static a(AppCompatActivity, Book, View)：单共享元素启动。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, book: Book, sharedView: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                sharedView,
                activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailVerticalActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 原 static a(AppCompatActivity, Book, List<Pair<View,String>>)：多共享元素启动。 */
        @JvmStatic
        fun start(
            activity: AppCompatActivity,
            book: Book,
            shared: Array<Pair<View, String>>
        ) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                *shared.map {
                    androidx.core.util.Pair<View, String>(it.first, it.second)
                }.toTypedArray()
            )
            val intent = Intent(activity, BookDetailVerticalActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 原 static a(AppCompatActivity, BookView, View)：从章节入口启动。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, bookView: BookView, sharedView: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                sharedView,
                activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailVerticalActivity::class.java)
            intent.putExtra("BookView", bookView)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }
    }
}
