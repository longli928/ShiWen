package app.errang.com.poems.books.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.ScrollView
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
import app.errang.com.poems.widget.JustifyTextView
import app.errang.com.poems.widget.VerticalSlideCoverView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import com.ShiWen.R
import java.util.HashMap

/**
 * 横排典籍阅读页（jadx 蓝本：app/errang/com/poems/books/activity/BookDetailHorienActivity.java 全量逐行翻译）。
 *
 * 与原版差异（仅替换退役依赖，行为保持一致）：
 * - EventBus → [EventHub]；
 * - 友盟统计 um_xxx → 行注释；
 * - 加载框 / Toast / 状态栏高度 / 收藏库 / 分享图 / 诗文排版均直调已落地 Kotlin API。
 *
 * 混淆成员「原名 → 新名」对照：
 * - 常量 M → TAG
 * - 控件 k → ivBack；l → tvFavorite；m → llShareFavorite；n → rlTopBar；o → tvAuthor；
 *   p → rlAuthor；q → rlBookContent；r → tvBookTitle；s → tvBookTitleInvisible；
 *   t → tvBookTitleSmall；u → tvChapter；v → tvContent；w → tvZhujie；x → tvFanyi；
 *   y → tvShangxi；z → rlZhujie；A → rlFanyi；B → rlShangxi；C → tvBookContent；
 *   D → tvBookZhujie；E → tvBookFanyi；F → tvBookShangxi；G → cvCover；H → cvBottomBar；
 *   I → tvBookPage；J → scvCover；K → hsvView；L → rlRoot
 * - 字段 N → screenWidth；O → screenHeight；S → coverCollapsed；T → foldAnimating；
 *   U → foldOffset；V → lastSelectedTabId；W → pageCount；X → currentPage；
 *   Y → paginated；Z → pageTouchRawX；aa → chapterCache；ab → currentDetail；
 *   ac → presenter；ad → book；ae → inputBookView；af → collapsedFlag
 * - 方法 A() → refreshFavoriteActivated()；B() → buildFavoriteItem()；
 *   C() → setupContentClickAndTouch()；D() → showChapterDialog()；
 *   a(View,float,float) → animateFoldTranslation(view,from,to)；
 *   a(AppCompatActivity,Book,View/Array) → start(...)；
 *   a(boolean) → setCoverCollapsed(collapsed)；b(View,float,float) → animateStatusBarTranslation(...)；
 *   b(String) → splitIntoPages(content)；b(boolean) → turnChapter(next)；
 *   c(View,float,float) → animateHorizontalTranslation(...)；c(String) → bindAnnotationText(text)；
 *   c(boolean) → applyCollapsedState(collapsed)；d(int) → selectTab(index)；
 *   d(String) → showTranslationPopup(text)；d(boolean) → setTabsEnabled(enabled)；
 *   e(int) → turnPageIfNeeded(x)；f(int) → indexOfChapter(id)；n() → findViews()；
 *   o() → applyStatusBarInsets()；w() → applyLegacyCardStyle()；x() → bindBookContent()；
 *   y() → applyTextSize()；z() → renderChapter()；a(float) → onOffsetChanged(factor)；
 *   a(Book) → showBook(book)；a(BookViewDetail) → showChapter(detail)；
 *   a(String,String) → onMessage(message,action)；
 *   a(boolean,boolean) → onFavoriteResult(add,success)；b(String,String) → onTextAction(action,text)
 */
class BookDetailHorienActivity : BaseActivity(),
    View.OnClickListener,
    BookDetailPresenter.View,
    VerticalSlideCoverView.OnOffsetChangedListener {

    private var ivBack: ImageView? = null
    private var tvFavorite: TextView? = null
    private var llShareFavorite: LinearLayout? = null
    private var rlTopBar: RelativeLayout? = null
    private var tvAuthor: TextView? = null
    private var rlAuthor: RelativeLayout? = null
    private var rlBookContent: RelativeLayout? = null
    private var tvBookTitle: TextView? = null
    private var tvBookTitleInvisible: TextView? = null
    private var tvBookTitleSmall: TextView? = null
    private var tvChapter: TextView? = null
    private var tvContent: TextView? = null
    private var tvZhujie: TextView? = null
    private var tvFanyi: TextView? = null
    private var tvShangxi: TextView? = null
    private var tvAsk: TextView? = null
    private var rlZhujie: RelativeLayout? = null
    private var rlFanyi: RelativeLayout? = null
    private var rlShangxi: RelativeLayout? = null
    private var tvBookContent: SelectableTextView? = null
    private var tvBookZhujie: JustifyTextView? = null
    private var tvBookFanyi: JustifyTextView? = null
    private var tvBookShangxi: JustifyTextView? = null
    private var cvCover: CardView? = null
    private var cvBottomBar: CardView? = null
    private var tvBookPage: TextView? = null
    private var scvCover: VerticalSlideCoverView? = null
    private var hsvView: ScrollView? = null
    private var rlRoot: RelativeLayout? = null

    private var screenWidth = 0
    private var screenHeight = 0

    /** 原 S：封面是否已收起（false=展开）。 */
    private var coverCollapsed = false

    /** 原 T：折叠动画进行中。 */
    private var foldAnimating = false

    /** 原 U：折叠位移基准（500f）。 */
    private val foldOffset = 500.0f

    /** 原 V：最近一次选中的底部页签 id。 */
    private var lastSelectedTabId = 0

    /** 原 W：正文分页总数。 */
    private var pageCount = 1

    /** 原 X：正文当前页（从 1 开始）。 */
    private var currentPage = 1

    /** 原 Z：正文区最后一次抬手 rawX。 */
    private var pageTouchRawX = 0

    /** 滚动换章手势起点。 */
    private var gestureDownX = 0f
    private var gestureDownY = 0f
    private var gestureDownTime = 0L
    private var gestureDownScrollY = 0
    private var gestureTracking = false

    /** 上次渲染的章节 id，用于换章后正文归位。 */
    private var lastRenderedChapterId = Int.MIN_VALUE

    /** 原 aa：章节详情缓存（按章节 id）。 */
    private val chapterCache: HashMap<Int, BookViewDetail> = HashMap()

    /** 原 ab：当前章节详情。 */
    private lateinit var currentDetail: BookViewDetail

    /** 原 ac：典籍详情 Presenter。 */
    private lateinit var presenter: BookDetailPresenter

    /** 原 ad：典籍聚合数据。 */
    private var book: Book? = null
    private var aiSpeech: SystemSpeech? = null

    /** 原 ae：由外部传入的章节（标题点击进入时非空）。 */
    private var inputBookView: BookView? = null

    /** 原 af：折叠状态缓存（原实现赋值后仅回填，保留以对齐结构）。 */
    private var collapsedFlag = false

    /** 原 A()：刷新收藏按钮激活态。 */
    private fun refreshFavoriteActivated() {
        if (currentDetail.bookView?.id == -1) {
            tvFavorite?.visibility = View.GONE
            return
        }
        tvFavorite?.visibility = View.VISIBLE
        tvFavorite?.isActivated =
            FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 B()：构造当前章节的收藏条目。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val bookView = currentDetail.bookView
        var nameStr = bookView?.nameStr
        if (!StringUtils.isEmpty(bookView?.fenlei)) {
            nameStr = bookView?.fenlei + " • " + nameStr
        }
        item.name = book?.bookBaseInfo?.nameStr + " • " + nameStr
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

    /** 原 C()：正文区点击翻页/折叠、抬手记录 rawX。 */
    private fun setupContentClickAndTouch() {
        val clickListener = View.OnClickListener { view ->
            if (view.id != R.id.tv_book_content ||
                (pageTouchRawX > screenWidth / 3 && pageTouchRawX < (screenWidth * 2) / 3)
            ) {
                setCoverCollapsed(!coverCollapsed)
            } else if (EdgeTapSetting.enabled(this)) {
                // 滚动模式点按不换章（v167 e(I) 的 allowTapTurn 闸门）。
                turnPageIfNeeded(pageTouchRawX)
            }
        }
        tvBookContent?.setOnClickListener(clickListener)
        tvBookZhujie?.setOnClickListener(clickListener)
        tvBookFanyi?.setOnClickListener(clickListener)
        tvBookShangxi?.setOnClickListener(clickListener)
        tvBookContent?.setOnTouchListener { _, motionEvent ->
            if (motionEvent.action == MotionEvent.ACTION_UP) {
                pageTouchRawX = motionEvent.rawX.toInt()
            }
            tvBookContent?.onTouchEvent(motionEvent) ?: false
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        observeChapterGesture(ev)
        return super.dispatchTouchEvent(ev)
    }

    /** 滚动模式：章尾继续上滑换下一章，章首下滑换上一章。 */
    private fun observeChapterGesture(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gestureTracking = false
                if (EdgeTapSetting.enabled(this)) return
                if (tvBookContent?.visibility != View.VISIBLE) return
                if (scvCover?.isCoverShown() == true) return
                if (hitView(rlTopBar, ev.rawX, ev.rawY) || hitView(cvBottomBar, ev.rawX, ev.rawY)) return
                gestureDownX = ev.rawX
                gestureDownY = ev.rawY
                gestureDownTime = ev.eventTime
                gestureDownScrollY = hsvView?.scrollY ?: 0
                gestureTracking = true
            }
            MotionEvent.ACTION_UP -> {
                if (!gestureTracking) return
                gestureTracking = false
                val sv = hsvView ?: return
                if (ev.eventTime - gestureDownTime > 800L) return
                val dx = ev.rawX - gestureDownX
                val dy = ev.rawY - gestureDownY
                if (Math.abs(dy) < screenHeight * 0.08f || Math.abs(dy) <= Math.abs(dx) * 1.2f) return
                if (dy < 0f) {
                    val atBottom = !sv.canScrollVertically(1)
                    val pinned = !atBottom && gestureDownScrollY <= 80 && sv.scrollY <= 80
                    if (atBottom || pinned) {
                        sv.fling(0)
                        turnChapter(true)
                    }
                } else if (!sv.canScrollVertically(-1) && !isFirstChapter()) {
                    sv.fling(0)
                    turnChapter(false)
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
        val chapters = book?.bookViews?.bookviews ?: return true
        if (chapters.isEmpty()) return true
        val firstContentId = chapters[if (chapters.size > 1 && chapters[0].id == -1) 1 else 0].id
        return currentDetail.bookView?.id == firstContentId
    }

    /** 原 D()：弹出章节目录。 */
    private fun showChapterDialog() {
        val topBarHeight = (rlTopBar?.measuredHeight ?: 0) +
            ((rlTopBar?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin ?: 0)
        val dialogView = layoutInflater.inflate(R.layout.dialog_book_chapter, null, false)
        dialogView.isFocusable = true
        dialogView.isFocusableInTouchMode = true
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.rv_chapter_list)
        recyclerView.layoutManager = LinearLayoutManager(this)
        val chapters = book?.bookViews?.bookviews ?: ArrayList<BookView>()
        var selectedIndex = 0
        for (i in chapters.indices) {
            if (currentDetail.bookView?.id == chapters[i].id) {
                chapters[i].isSelected = true
                selectedIndex = i
            } else {
                chapters[i].isSelected = false
            }
        }
        val chapterAdapter = BookChapterAdapter(R.layout.item_dialog_book_chapter, chapters)
        recyclerView.adapter = chapterAdapter
        recyclerView.clearFocus()
        recyclerView.scrollToPosition(selectedIndex)
        val popupWindow = PopupWindow(
            dialogView,
            (screenWidth * 3) / 5,
            (screenHeight - (topBarHeight * 3)) - (cvBottomBar?.measuredHeight ?: 0),
            true
        )
        popupWindow.isFocusable = true
        popupWindow.isOutsideTouchable = true
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.animationStyle = R.style.PopWindowAnimationFadeLeftIn
        rlTopBar?.let {
            popupWindow.showAtLocation(it, Gravity.TOP or Gravity.LEFT, 10, topBarHeight * 2)
        }
        chapterAdapter.setOnItemClickListener { _, _, position ->
            popupWindow.dismiss()
            val target = chapterAdapter.getItem(position) ?: return@setOnItemClickListener
            val input = inputBookView
            if (input != null && input.id == target.id) {
                presenter.loadChapter(this, target.id)
            }
            if (!chapterCache.containsKey(target.id)) {
                presenter.loadChapter(this, target.id)
            } else if (currentDetail.bookView?.id != target.id) {
                currentDetail = chapterCache.getValue(target.id)
                renderChapter()
            }
        }
    }

    /** 原 a(View,float,float)：按折叠方向做 translationY 动画。 */
    private fun animateFoldTranslation(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((coverCollapsed && delta < 0.0f) || (!coverCollapsed && delta > 0.0f)) {
            foldAnimating = true
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    coverCollapsed = !coverCollapsed
                    foldAnimating = false
                    if (coverCollapsed || Build.VERSION.SDK_INT > 19) {
                        return
                    }
                    cvBottomBar?.translationY = (cvBottomBar?.cardElevation ?: 0f) * 1.1f
                }
            })
        }
    }

    /** 原 a(boolean)：收起/展开封面。 */
    private fun setCoverCollapsed(collapsed: Boolean) {
        applyCollapsedState(collapsed)
        collapsedFlag = collapsed
    }

    /** 原 b(View,float,float)：状态栏做 translationY 动画。 */
    private fun animateStatusBarTranslation(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((coverCollapsed && delta > 0.0f) || (!coverCollapsed && delta < 0.0f)) {
            AppLog.d("CustomStatusBar", "CustomStatusBar anim")
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
        }
    }

    /** 原 b(boolean)：下一章 / 上一章。 */
    private fun turnChapter(next: Boolean) {
        val chapters = book?.bookViews?.bookviews ?: return
        if (chapters.isEmpty()) {
            return
        }
        val currentId = currentDetail.bookView?.id ?: return
        val lastId = chapters[chapters.size - 1].id
        val firstContentId = chapters[if (chapters[0].id == -1) 1 else 0].id
        val index = indexOfChapter(currentId)
        var targetId: Int
        if (next) {
            if (currentId == lastId) {
                ToastUtils.show(this, "已至书末，您终于阅读完了！")
                targetId = currentId
            } else {
                val i = index + 1
                ToastUtils.show(this, "下一章：" + chapters[i].nameStr)
                targetId = chapters[i].id
            }
        } else if (currentId == firstContentId) {
            ToastUtils.show(this, "已是第一页了哟...")
            targetId = currentId
        } else {
            targetId = currentId
            if (currentId != -1) {
                val i = index - 1
                ToastUtils.show(this, "上一章：" + chapters[i].nameStr)
                targetId = chapters[i].id
            }
        }
        if (targetId != currentId) {
            val input = inputBookView
            if (input != null && input.id == targetId) {
                presenter.loadChapter(this, targetId)
            }
            if (!chapterCache.containsKey(targetId)) {
                presenter.loadChapter(this, targetId)
            } else if (currentDetail.bookView?.id != targetId) {
                currentDetail = chapterCache.getValue(targetId)
                renderChapter()
            }
        }
    }

    /** 原 c(View,float,float)：水平位移动画。 */
    private fun animateHorizontalTranslation(view: View, from: Float, to: Float) {
        val animator = ObjectAnimator.ofFloat(view, "translationX", from, to)
        animator.duration = 300L
        animator.start()
    }

    /** 原 c(String)：拆分「注释」与译文正文。 */
    private fun bindAnnotationText(text: String) {
        if (text.contains("注释")) {
            val parts = text.split("注释")
            if (parts.size <= 1) {
                tvBookFanyi?.setText(parts[0])
                tvBookZhujie?.setText("暂无注解")
                return
            }
            tvBookZhujie?.setText(parts[1])
            tvBookFanyi?.setText(parts[0])
            return
        }
        tvBookZhujie?.setText("暂无注解")
        tvBookFanyi?.setText(text)
    }

    /** 原 c(boolean)：执行封面收起/展开的联动动画。 */
    private fun applyCollapsedState(collapsed: Boolean) {
        llShareFavorite?.visibility =
            if (currentDetail.bookView?.id != -1) View.VISIBLE else View.GONE
        if (collapsed) {
            if (foldAnimating || coverCollapsed) {
                return
            }
            cvBottomBar?.let { animateFoldTranslation(it, 0.0f, foldOffset) }
            if (Build.VERSION.SDK_INT <= 19) {
                customStatusBar?.let { animateStatusBarTranslation(it, 0.0f, -foldOffset / 2.0f) }
            } else {
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
            llShareFavorite?.let { animateHorizontalTranslation(it, 0.0f, shareHideOffset()) }
            return
        }
        if (foldAnimating || !coverCollapsed) {
            return
        }
        cvBottomBar?.let { animateFoldTranslation(it, foldOffset, 0.0f) }
        if (Build.VERSION.SDK_INT <= 19) {
            customStatusBar?.let { animateStatusBarTranslation(it, -foldOffset / 2.0f, 0.0f) }
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        llShareFavorite?.let { animateHorizontalTranslation(it, shareHideOffset(), 0.0f) }
    }

    /** v212：整组移出父容器宽度，避免原先只移 foldOffset/2 时边缘漏出图标。 */
    private fun shareHideOffset(): Float {
        val parentWidth = (llShareFavorite?.parent as? View)?.width ?: 0
        return if (parentWidth > 0) parentWidth.toFloat() else foldOffset
    }

    /** 原 d(int)：切换「原文/注解/译文/赏析」页签。 */
    private fun selectTab(index: Int) {
        tvContent?.isSelected = index == 0
        tvZhujie?.isSelected = index == 1
        tvFanyi?.isSelected = index == 2
        tvShangxi?.isSelected = index == 3

        tvContent?.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 0) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvZhujie?.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 1) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvFanyi?.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 2) R.color.colorAccent else R.color.color_poem_content
            )
        )
        tvShangxi?.setTextColor(
            ContextCompat.getColor(
                this,
                if (index == 3) R.color.colorAccent else R.color.color_poem_content
            )
        )

        tvBookContent?.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvBookZhujie?.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvBookFanyi?.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvBookShangxi?.visibility = if (index == 3) View.VISIBLE else View.GONE

        if (currentDetail.isMutiPage) {
            tvBookPage?.visibility = if (index != 0) View.GONE else View.VISIBLE
        }

        var nameStr = currentDetail.bookView?.nameStr
        if (!StringUtils.isEmpty(currentDetail.bookView?.fenlei)) {
            nameStr = currentDetail.bookView?.fenlei + " • " + nameStr
        }
        var title = book?.bookBaseInfo?.nameStr + " • " + nameStr
        if (index != 0) {
            title += when (index) {
                1 -> " 注解"
                2 -> " 译文"
                else -> " 赏析"
            }
        }
        tvBookTitleSmall?.setText(title)
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 d(String)：选词「翻译」结果弹窗。 */
    private fun showTranslationPopup(text: String) {
        val topBarHeight = (rlTopBar?.measuredHeight ?: 0) +
            ((rlTopBar?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin ?: 0)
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
            (screenHeight - (topBarHeight * 3)) - (cvBottomBar?.measuredHeight ?: 0),
            true
        )
        popupWindow.isFocusable = true
        popupWindow.isOutsideTouchable = false
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.animationStyle = R.style.PopWindowAnimationFadeRightIn
        rlTopBar?.let {
            popupWindow.showAtLocation(it, Gravity.TOP or Gravity.RIGHT, 10, topBarHeight * 2)
        }
        popupWindow.setOnDismissListener {
        }
    }

    /** 原 d(boolean)：统一启停底部页签。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvChapter?.isEnabled != enabled) tvChapter?.isEnabled = enabled
        if (tvContent?.isEnabled != enabled) tvContent?.isEnabled = enabled
        if (tvZhujie?.isEnabled != enabled) tvZhujie?.isEnabled = enabled
        if (tvFanyi?.isEnabled != enabled) tvFanyi?.isEnabled = enabled
        if (tvShangxi?.isEnabled != enabled) tvShangxi?.isEnabled = enabled
        if (tvFavorite?.isEnabled != enabled) tvFavorite?.isEnabled = enabled
    }

    /** 原 e(int)：按抬手位置翻页 / 换章。 */
    private fun turnPageIfNeeded(x: Int) {
        if (x >= (screenWidth * 2) / 3) {
            if (currentPage == pageCount || !currentDetail.isMutiPage) {
                turnChapter(true)
            } else {
                currentPage++
                tvBookContent?.setText(
                    "\n\n" + currentDetail.pageTextList?.get(currentPage - 1) + "\n\n"
                )
                tvBookPage?.setText("•$currentPage/$pageCount•")
                hsvView?.fullScroll(View.FOCUS_UP)
            }
        }
        if (x <= screenWidth / 3) {
            if (currentPage == 1 || !currentDetail.isMutiPage) {
                turnChapter(false)
                return
            }
            currentPage--
            tvBookContent?.setText(
                "\n\n" + currentDetail.pageTextList?.get(currentPage - 1) + "\n\n"
            )
            tvBookPage?.setText("•$currentPage/$pageCount•")
        }
    }

    /** 原 f(int)：章节 id 在目录中的下标。 */
    private fun indexOfChapter(id: Int): Int {
        val chapters = book?.bookViews?.bookviews ?: return -1
        for (i in chapters.indices) {
            if (id == chapters[i].id) {
                return i
            }
        }
        return -1
    }

    /** 原 n()：绑定全部控件。 */
    private fun findViews() {
        ivBack = findViewById(R.id.iv_back)
        tvFavorite = findViewById(R.id.tv_favorite)
        llShareFavorite = findViewById(R.id.ll_share_favorite)
        rlTopBar = findViewById(R.id.rl_topbar)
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

        tvChapter?.setOnClickListener(this)
        tvContent?.setOnClickListener(this)
        tvZhujie?.setOnClickListener(this)
        tvFanyi?.setOnClickListener(this)
        tvShangxi?.setOnClickListener(this)
        tvAsk?.setOnClickListener(this)
        ivBack?.setOnClickListener(this)
        tvFavorite?.setOnClickListener(this)
    }

    /** 原 o()：顶栏与返回键让出状态栏高度。 */
    private fun applyStatusBarInsets() {
        val statusBarHeight = SystemBarHelper.getStatusBarHeight(this)
        (rlTopBar?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = statusBarHeight
        (ivBack?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = statusBarHeight
    }

    /** 原 w()：低版本卡片阴影/圆角兜底。 */
    private fun applyLegacyCardStyle() {
        val cover = cvCover ?: return
        legacyCardElevation(cover, cover.cardElevation.toInt(), false)
        cvBottomBar?.let { legacyCardElevation(it, cover.cardElevation.toInt(), true) }
        legacyCardRadius(cover)
        cvBottomBar?.let { legacyCardRadius(it) }
    }

    /** 原 x()：填充书名/作者，触发章节与典籍数据加载。 */
    private fun bindBookContent() {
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
        var title = PoemFormatter.splitVertical(bookName)
        var authorText = PoemFormatter.splitVertical(author)
        if (!StringUtils.isEmpty(chaodai)) {
            authorText = "︻\n" + PoemFormatter.splitVertical(chaodai) + "\n︼\n " + authorText
        }
        if (StringUtils.isEmpty(title)) {
            title = "NULL"
        }
        tvBookTitle?.setText(title)
        tvAuthor?.setText(authorText)
        tvBookContent?.setCustomActionMenuCallBack(this)
        scvCover?.setOnOffsetChangedListener(this)
        book?.let {
            val chapters = it.bookViews?.bookviews
            if (!chapters.isNullOrEmpty()) {
                presenter.loadChapter(this, chapters[0].id)
            }
        }
        inputBookView?.let { input ->
            currentDetail = BookViewDetail().apply {
                val fanYi = BookViewFanYi().apply { cont = "暂无翻译" }
                val shangXi = BookViewFanYi().apply { cont = "暂无赏析" }
                bookView = input
                fanYiDetail = fanYi
                shangXiDetail = shangXi
            }
            presenter.loadBook(this, input.bookID)
        }
    }

    /** 原 y()：应用阅读字号。 */
    private fun applyTextSize() {
        val size = ReadSettings.textSize.toFloat()
        tvBookContent?.setTextSize(1, size)
        tvBookFanyi?.setTextSize(1, size)
        tvBookZhujie?.setTextSize(1, size)
        tvBookShangxi?.setTextSize(1, size)
    }

    /** 原 z()：渲染当前章节正文、译文、赏析与标题。 */
    private fun renderChapter() {
        val detail = currentDetail
        val bookView = detail.bookView
        if (detail.isMutiPage) {
            tvBookContent?.setText(detail.pageTextList?.get(0))
            currentPage = 1
            pageCount = detail.pageTextList?.size ?: 0
            tvBookPage?.visibility = View.VISIBLE
            tvBookPage?.setText("•1/$pageCount•")
        } else {
            currentPage = 1
            pageCount = 1
            tvBookPage?.visibility = View.GONE
            // 正文首尾都不额外留空行（章首间距由 ScrollView 的 paddingTop 提供，
            // 尾部 1 个空行配合 paddingBottom 约 2-3 行避开底栏）。
            val body = PoemFormatter.formatContent(bookView?.cont, "文言文").trimEnd()
            tvBookContent?.setText(body + "\n")
        }
        tvBookContent?.requestFocus()
        var nameStr = bookView?.nameStr
        if (!StringUtils.isEmpty(bookView?.fenlei)) {
            nameStr = bookView?.fenlei + " • " + nameStr
        }
        var title = book?.bookBaseInfo?.nameStr + " • " + nameStr
        tvBookTitleSmall?.setText(title)
        if (detail.isMutiPage) {
            title += " 节选"
        }
        tvBookTitleInvisible?.setText(title)

        val fanYiDetail = detail.fanYiDetail
        if (fanYiDetail == null || StringUtils.isEmpty(fanYiDetail.cont)) {
            rlZhujie?.visibility = View.GONE
            rlFanyi?.visibility = View.GONE
        } else {
            rlZhujie?.visibility = View.VISIBLE
            rlFanyi?.visibility = View.VISIBLE
            bindAnnotationText(PoemFormatter.formatContent(fanYiDetail.cont, "文言文"))
        }

        val shangXiDetail = detail.shangXiDetail
        if (shangXiDetail == null || StringUtils.isEmpty(shangXiDetail.cont)) {
            rlShangxi?.visibility = View.GONE
        } else {
            rlShangxi?.visibility = View.VISIBLE
            tvBookShangxi?.setText(
                "\n\n\n" + PoemFormatter.formatContent(shangXiDetail.cont, "文言文") + "\n\n\n"
            )
        }

        val chapterCount = book?.bookViews?.bookviews?.size ?: 0
        if (rlZhujie?.visibility == View.GONE &&
            rlFanyi?.visibility == View.GONE &&
            rlShangxi?.visibility == View.GONE &&
            (chapterCount == 0 || chapterCount == 1)
        ) {
            cvBottomBar?.visibility = View.GONE
        }

        selectTab(0)
        refreshFavoriteActivated()
        setupContentClickAndTouch()
        setCoverCollapsed(collapsedFlag)
        val renderedId = bookView?.id ?: -1
        if (renderedId != lastRenderedChapterId) {
            lastRenderedChapterId = renderedId
            hsvView?.post { hsvView?.scrollTo(0, 0) }
        }
        scvCover?.setFirstChapter(isFirstChapter())
        aiSpeech?.shutdown()
        aiSpeech = SystemSpeech.forBook(
            this, tvBookTitleInvisible?.text?.toString(),
            PoemFormatter.formatContent(bookView?.cont, "文言文")
        )
    }

    /** 原 a(float)：封面滑动偏移回调。 */
    override fun onOffsetChanged(factor: Float) {
        AppLog.d(TAG, "offsetFactor： $factor")
        rlAuthor?.alpha = factor
        rlBookContent?.alpha = 1.0f - factor
        setTabsEnabled(factor <= 0.1f)
    }

    /** 原 a(Book)：典籍目录加载完成。 */
    override fun showBook(book: Book) {
        LoadingUtils.dismiss()
        this.book = book
        // 与基准包一致：章节整页显示（正文在 ScrollView 内滚动），不做字符数分页。
        currentDetail.isMutiPage = false
        currentDetail.bookView?.let { chapterCache[it.id] = currentDetail }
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
            // 与基准包一致：章节整页显示（正文在 ScrollView 内滚动），不做字符数分页。
            detail.isMutiPage = false
        }
        detail.bookView?.let { chapterCache[it.id] = detail }
        renderChapter()
    }

    /** 原 a(String,String)：加载失败提示。 */
    override fun onMessage(message: String, action: String?) {
        LoadingUtils.dismiss()
        val tab: Int
        if (action == "fanyi") {
            tvBookFanyi?.setText("好像出问题了哦")
            tvBookZhujie?.setText("好像出问题了哦")
            tab = if (lastSelectedTabId == R.id.tv_zhujie) 1 else 2
        } else if (action != "shangxi") {
            ToastUtils.show(this, message)
            return
        } else {
            tvBookShangxi?.setText("好像出问题了哦")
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
            tvFavorite?.isActivated = success
        } else {
            message = if (success) "取消收藏成功！" else "取消收藏失败！"
            tvFavorite?.isActivated = !success
            if (success) {
                EventHub.post(FavoriteChangedEvent(true, buildFavoriteItem()))
            }
        }
        ToastUtils.show(this, message)
    }

    /** 原 b(String,String)：选字菜单动作（翻译/全选/复制）。 */
    override fun onTextAction(action: String?, text: String?) {
        if (action == "全选") {
            // 原 um_018 统计点（友盟已退役）
        }
        if (action == "复制") {
            // 原 um_019 统计点（友盟已退役）
        }
        if (action == "翻译") {
            // 原 um_020 统计点（友盟已退役）
            val word = text?.replace(" ", "") ?: ""
            if (!StringUtils.isEmpty(word) && word.length <= 4) {
                val meanings = dbHelper?.queryDictMeanings(word)
                if (meanings != null) {
                    var body = ""
                    for ((key, value) in meanings) {
                        body = body + PoemFormatter.colorizeDict(key, value) + "\n\n\n"
                    }
                    if (!StringUtils.isEmpty(body.replace("\n", ""))) {
                        showTranslationPopup(body)
                        return
                    }
                }
            }
            showTranslationPopup("没有结果")
        }
    }

    /** 原 onClick(View)。 */
    @Suppress("DEPRECATION")
    override fun onClick(view: View) {
        when (view.id) {
            R.id.iv_back -> {
                onBackPressed()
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
                if (currentDetail.bookView?.id != -1) {
                    lastSelectedTabId = R.id.tv_fanyi
                    selectTab(2)
                }
            }

            R.id.tv_favorite -> {
                if (tvFavorite?.isActivated == true) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 原 um_021_1 统计点（友盟已退役）
                    presenter.addFavorite(this, buildFavoriteItem())
                }
            }

            R.id.tv_shangxi -> {
                // 原 um_026 统计点（友盟已退役）
                if (currentDetail.bookView?.id != -1) {
                    selectTab(3)
                }
            }

            R.id.tv_ask -> {
                AskEntry.open(
                    this,
                    tvBookTitleSmall?.text?.toString(),
                    tvBookContent?.text?.toString()
                )
            }

            R.id.tv_zhujie -> {
                // 原 um_024 统计点（友盟已退役）
                if (currentDetail.bookView?.id != -1) {
                    lastSelectedTabId = R.id.tv_zhujie
                    selectTab(1)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_book_detail_horienzinal)
        openDictDatabase()
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height
        book = intent.getSerializableExtra("Book") as? Book
        inputBookView = intent.getSerializableExtra("BookView") as? BookView
        presenter = BookDetailPresenter(this)
        findViews()
        applyStatusBarInsets()
        applyLegacyCardStyle()
        applyTextSize()
        bindBookContent()
    }

    override fun onDestroy() {
        aiSpeech?.shutdown()
        closeDatabase()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
    }

    companion object {
        /** 原 M。 */
        private const val TAG = "BookDetailHorienActivity"

        /** 原 static a(AppCompatActivity,Book,List)：带共享元素转场启动（目录/列表入口）。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, book: Book, shared: Array<Pair<View, String>>) {
            val pairs = shared.map {
                androidx.core.util.Pair<View, String>(it.first, it.second)
            }.toTypedArray()
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(activity, *pairs)
            val intent = Intent(activity, BookDetailHorienActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 原 static a(AppCompatActivity,Book,View)：单共享元素启动。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, book: Book, view: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity, view, activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailHorienActivity::class.java)
            intent.putExtra("Book", book)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }

        /** 原 static a(AppCompatActivity,BookView,View)：指定章节启动。 */
        @JvmStatic
        fun start(activity: AppCompatActivity, bookView: BookView, view: View) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity, view, activity.getString(R.string.transition_string_poem_name)
            )
            val intent = Intent(activity, BookDetailHorienActivity::class.java)
            intent.putExtra("BookView", bookView)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }
    }
}
