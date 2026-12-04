package app.errang.com.poems.poems.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FavoriteChangedEvent
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.AskEntry
import app.errang.com.poems.gateway.PosterEntry
import app.errang.com.poems.gateway.SystemSpeech
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.poems.media.AudioPlayer
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.model.PoemFanYi
import app.errang.com.poems.poems.model.PoemShangxi
import app.errang.com.poems.poems.presenter.OnePoemPresenter
import app.errang.com.poems.poems.text.PoemFormatter
import app.errang.com.poems.widget.SlideCoverView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.imageview.CircleImageView
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import app.zengpu.com.utilskit.widget.textView.VerticalTextView
import com.ShiWen.R

/**
 * 竖排诗文详情页（jadx 蓝本：app/errang/com/poems/poems/activity/PoemDetailVerticalActivity.java）。
 *
 * 竖排正文 + 左右滑动封面 + 注解/译文/赏析三栏 + 朗诵音频 + 收藏 + 逐字翻译。
 *
 * 混淆成员「原名 → 新名」对照（字段）：
 * - k → ivBack；l → tvFavorite；m → tvShare；n → llShareFavorite；o → rlTopbar；
 *   p → civHeader；q → tvAuthorV；r → rlAuthor；s → rlPoemContent；t → tvPoemTitleInvisible；
 *   u → tvPoemTitleSmall；v → tvPoemTitleBig；w → tvContent；x → tvZhujie；y → tvFanyi；
 *   z → tvShangxi；A → rlZhujie；B → rlFanyi；C → rlShangxi；D → tvPoemPage；
 *   E → tvPoemContent；F → tvPoemZhujie；G → tvPoemFanyi；H → tvPoemShangxi；
 *   I → cvCover；J → cvBottomBar；K → rlAudioPlay；L → btnPlay；M → btnPause；N → btnAudio；
 *   O → sbBar；S → tvAudioLoadTip；T → scvCover；U → hsvView；V → rlRoot；
 *   X/Y → screenWidth/screenHeight；Z → coverExpanded；aa → animating；ab → COVER_OFFSET；
 *   ac → lastTabId；ad → pageCount；ae → currentPage；af → pageTexts；ag → paged；
 *   ah → lastTouchRawX；ai → poem；aj → fanYi；ak → shangXi；al → presenter；am → audioPlayer；
 *   an → lastCoverExpandedState
 *
 * 混淆方法「原名 → 新名」：
 * - A() → applyReadSettings()；B() → bindParagraphs()；C() → refreshFavoriteState()；
 *   D() → buildFavoriteItem()；a(Bitmap) → dominantColorOrFallback(bitmap)；
 *   a(int,boolean,boolean) → selectTab(index, initScroll, fullScroll)；
 *   a(View,float,float) → animateCoverIfNeeded(view, from, to)；
 *   static a(...) → start(...)；a(String) → splitPages(text)；
 *   a(boolean) → setCoverExpanded(expanded)；b(View,float,float) → animateVertical(view, from, to)；
 *   b(boolean) → applyCoverState(expanded)；c(View,float,float) → animateHorizontal(view, from, to)；
 *   c(String) → bindFanYi(text)；c(boolean) → setTabsEnabled(enabled)；
 *   d(int) → handlePageTurn(rawX)；d(String) → showHanziPopup(text)；
 *   n() → findViews()；o() → applyStatusBarInsets()；w() → applyLegacyCards()；
 *   x() → bindPoem()；y() → bindInteraction()；z() → bindAudioVisibility()；
 *   a(float) → onOffsetChanged(factor)；a(String,boolean,String) → onMessage(...)；
 *   a(boolean,int,String) → onAudioProgress(...)；a(boolean,boolean) → onFavoriteResult(...)；
 *   c(String,String)（VerticalTextView 回调）→ onTextAction(...)
 */
class PoemDetailVerticalActivity : BaseActivity(), View.OnClickListener,
    OnePoemPresenter.View, SlideCoverView.OnOffsetChangedListener {

    private lateinit var ivBack: ImageView
    private lateinit var tvFavorite: TextView
    private lateinit var tvShare: TextView
    private lateinit var llShareFavorite: LinearLayout
    private lateinit var rlTopbar: RelativeLayout
    private lateinit var civHeader: CircleImageView
    private lateinit var tvAuthorV: TextView
    private lateinit var rlAuthor: RelativeLayout
    private lateinit var rlPoemContent: RelativeLayout
    private lateinit var tvPoemTitleInvisible: TextView
    private lateinit var tvPoemTitleSmall: TextView
    private lateinit var tvPoemTitleBig: TextView
    private lateinit var tvContent: TextView
    private lateinit var tvZhujie: TextView
    private lateinit var tvFanyi: TextView
    private lateinit var tvShangxi: TextView
    private lateinit var tvAsk: TextView
    private lateinit var rlZhujie: RelativeLayout
    private lateinit var rlFanyi: RelativeLayout
    private lateinit var rlShangxi: RelativeLayout
    private lateinit var tvPoemPage: TextView
    private lateinit var tvPoemContent: VerticalTextView
    private lateinit var tvPoemZhujie: VerticalTextView
    private lateinit var tvPoemFanyi: VerticalTextView
    private lateinit var tvPoemShangxi: VerticalTextView
    private lateinit var cvCover: CardView
    private lateinit var cvBottomBar: CardView
    private lateinit var rlAudioPlay: RelativeLayout
    private lateinit var btnPlay: Button
    private lateinit var btnPause: Button
    private lateinit var btnAudio: Button
    private lateinit var sbBar: SeekBar
    private lateinit var tvAudioLoadTip: TextView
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
    private var pageTexts: MutableList<String>? = null
    private var paged = false
    private var lastTouchRawX = 0

    private var poem: Poem? = null
    private var aiSpeech: SystemSpeech? = null
    private var fanYi: PoemFanYi? = null
    private var shangXi: PoemShangxi? = null
    private lateinit var presenter: OnePoemPresenter
    private var audioPlayer: AudioPlayer? = null

    /** 原 an：记录最近一次展开状态（原实现写后未读，保留以对齐行为）。 */
    private var lastCoverExpandedState = false

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(4718592)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_poem_detail_vertical)
        openDictDatabase()
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height
        poem = intent.getSerializableExtra("poem") as? Poem
        presenter = OnePoemPresenter(this)
        findViews()
        applyStatusBarInsets()
        applyLegacyCards()
        applyReadSettings()
        bindPoem()
        bindAudioVisibility()
        bindParagraphs()
        bindInteraction()
        // v322（D-177）：AI 注解/译文/赏析改为点页签按需请求，这里只构造 SystemSpeech。
        aiSpeech?.shutdown()
        val details = poem?.poemDetails
        aiSpeech = SystemSpeech.forBook(
            this, details?.nameStr,
            PoemFormatter.formatContent(details?.cont, details?.type)
        )
    }

    override fun onDestroy() {
        aiSpeech?.shutdown()
        closeDatabase()
        val currentPoem = poem
        if (audioPlayer != null && !StringUtils.isEmpty(currentPoem?.poemDetails?.langsongAuthor)) {
            audioPlayer?.release()
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
    }

    /** 原 A()：按阅读设置初始化正文控件（字号、行距、字距、下划线、菜单）。 */
    private fun applyReadSettings() {
        val leftToRight = ReadSettings.isLeftToRight
        val textSize = ReadSettings.textSize.toFloat()
        val lineSpacing = ReadSettings.lineSpacing.toFloat()
        val charSpacing = ReadSettings.charSpacing.toFloat()
        val underLine = ReadSettings.isUnderLine
        val accent = ContextCompat.getColor(this, R.color.colorAccent)
        scvCover.setLeftToRight(leftToRight)
        tvPoemContent.setTextSize(1, textSize)
        tvPoemFanyi.setTextSize(1, textSize)
        tvPoemZhujie.setTextSize(1, textSize)
        tvPoemShangxi.setTextSize(1, textSize)
        tvPoemContent
            .setTextLeftToRight(leftToRight)
            .setLineSpacingExtraDp(lineSpacing)
            .setCharSpacingExtraDp(charSpacing)
            .setUnderLine(underLine)
            .setShowActionMenu(true)
            .setUnderLineColor(accent)
            .setUnderLineWidth(0.5f)
            .setUnderLineOffsetDp(3.0f)
            .setTextHeightLightColor(accent)
        applyReadStyle(tvPoemFanyi, leftToRight, lineSpacing, charSpacing, underLine, accent)
        applyReadStyle(tvPoemZhujie, leftToRight, lineSpacing, charSpacing, underLine, accent)
        applyReadStyle(tvPoemShangxi, leftToRight, lineSpacing, charSpacing, underLine, accent)
    }

    /** 原 A() 中 F/G/H 的样式链（showActionMenu=false + 按方向设置 gravity）。 */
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

    /** 原 B()：绑定译文/赏析并默认选中正文页。 */
    private fun bindParagraphs() {
        val currentPoem = poem
        val fanYiList = currentPoem?.poemFanYiList
        if (fanYiList == null || fanYiList.isEmpty()) {
            // 新站无译文/注解时仍保留底栏入口，避免阅读页只剩「原文」一项。
            rlZhujie.visibility = View.VISIBLE
            rlFanyi.visibility = View.VISIBLE
            fanYi = null
            bindFanYi(FAN_YI_EMPTY)
        } else {
            rlZhujie.visibility = View.VISIBLE
            rlFanyi.visibility = View.VISIBLE
            val iterator = fanYiList.iterator()
            if (iterator.hasNext()) {
                val next = iterator.next()
                if (next.nameStr?.contains("译文") == true) {
                    fanYi = next
                }
            }
            if (fanYi == null) {
                fanYi = fanYiList[0]
            }
            bindFanYi(PoemFormatter.formatVertical(fanYi?.cont, "文言文"))
        }
        val shangXiList = currentPoem?.poemShangxiList
        if (shangXiList == null || shangXiList.isEmpty()) {
            rlShangxi.visibility = View.VISIBLE
            shangXi = null
            tvPoemShangxi.text = SHANG_XI_EMPTY
        } else {
            rlShangxi.visibility = View.VISIBLE
            val iterator = shangXiList.iterator()
            if (iterator.hasNext()) {
                val next = iterator.next()
                if (next.nameStr?.contains("赏析") == true) {
                    shangXi = next
                }
            }
            if (shangXi == null) {
                shangXi = shangXiList[0]
            }
            tvPoemShangxi.text = PoemFormatter.formatVertical(shangXi?.cont, "文言文")
        }
        if (rlZhujie.visibility == View.GONE && rlFanyi.visibility == View.GONE &&
            rlShangxi.visibility == View.GONE
        ) {
            cvBottomBar.visibility = View.GONE
        }
        if (paged) {
            tvPoemPage.text = "•1/$pageCount•"
        } else {
            tvPoemPage.visibility = View.GONE
        }
        selectTab(0, true, true)
        refreshFavoriteState()
    }

    /** 原 C()：刷新收藏按钮状态。 */
    private fun refreshFavoriteState() {
        tvFavorite.isActivated = FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 D()：构造收藏项（type 固定 1）。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val details = poem?.poemDetails
        item.name = details?.nameStr
        item.author = details?.author
        val parts = PoemFormatter.formatContent(details?.cont, details?.type).split("。")
        var cont = parts[0] + "。"
        if (parts.size > 1) {
            cont = cont + parts[1] + "。"
        }
        item.cont = cont.replace("\n", "").replace(" ", "").replace("\u3000\u3000", "")
        item.type = 1
        item.typeId = details?.id ?: 0
        item.dynasty = details?.chaodai
        item.typeIdStr = details?.idnew
        FavoriteSupport.adjustLocalFavorite(item)
        return item
    }

    /** 原 a(Bitmap)：封面主色（BitmapLoader.dominantColor 内部已含回退色）。 */
    private fun dominantColorOrFallback(bitmap: Bitmap): Int = BitmapLoader.dominantColor(bitmap)

    /** 原 a(int, boolean, boolean)：切换底部栏目并同步正文/标题/页码状态。 */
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
        tvPoemContent.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvPoemZhujie.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvPoemFanyi.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvPoemShangxi.visibility = if (index == 3) View.VISIBLE else View.GONE
        if (paged) {
            tvPoemPage.visibility = if (index != 0) View.GONE else View.VISIBLE
        }
        var title = tvPoemTitleBig.text.toString()
        if (index != 0) {
            title += when (index) {
                1 -> " 注解"
                2 -> " 译文"
                else -> " 赏析"
            }
        }
        tvPoemTitleSmall.text = title
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 a(View, float, float)：展开/收起封面的纵向动画（带结束回调）。 */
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

    /** 原 a(String)：把长正文按 650 字上限切页（每行以 \n 结尾）。 */
    private fun splitPages(text: String) {
        var pages = pageTexts
        if (pages == null) {
            pages = ArrayList()
            pageTexts = pages
        } else {
            pages.clear()
        }
        val parts = text.split("\n")
        if (parts.size < 3) {
            pages.add(text)
        } else {
            var current = "\n"
            for (index in parts.indices) {
                AppLog.d(TAG, "sub text : " + parts[index])
                if (current.length > 325) {
                    if ((current + parts[index]).length > 650) {
                        pages.add(current)
                        current = ""
                    }
                }
                current = current + parts[index] + "\n"
                if (index == parts.size - 1) {
                    pages.add(current)
                }
            }
        }
        pageCount = pages.size
    }

    /** 原 a(boolean)：记录展开态后执行显隐。 */
    private fun setCoverExpanded(expanded: Boolean) {
        applyCoverState(expanded)
        lastCoverExpandedState = expanded
    }

    /** 原 b(View, float, float)：无回调的纵向动画（状态栏用）。 */
    private fun animateVertical(view: View, from: Float, to: Float) {
        val delta = to - from
        if ((coverExpanded && delta > 0f) || (!coverExpanded && delta < 0f)) {
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
        }
    }

    /** 原 b(boolean)：展开/收起封面时底栏、状态栏、分享按钮的联动。 */
    private fun applyCoverState(expanded: Boolean) {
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

    /** 原 c(View, float, float)：横向 300ms 动画。 */
    private fun animateHorizontal(view: View, from: Float, to: Float) {
        val animator = ObjectAnimator.ofFloat(view, "translationX", from, to)
        animator.duration = 300L
        animator.start()
    }

    /** 原 c(String)：拆分「注释」并把译文/注解分别填到对应控件。 */
    private fun bindFanYi(text: String) {
        if (text.contains("注释")) {
            val parts = text.split("注释")
            tvPoemZhujie.text = parts.getOrNull(1) ?: ""
            tvPoemFanyi.text = parts[0]
        } else {
            tvPoemZhujie.text = "暂无注解"
            tvPoemFanyi.text = text
        }
    }

    /** 原 c(boolean)：控制底部栏目与收藏/分享按钮可用性。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvContent.isEnabled != enabled) tvContent.isEnabled = enabled
        if (tvZhujie.isEnabled != enabled) tvZhujie.isEnabled = enabled
        if (tvFanyi.isEnabled != enabled) tvFanyi.isEnabled = enabled
        if (tvShangxi.isEnabled != enabled) tvShangxi.isEnabled = enabled
        if (tvFavorite.isEnabled != enabled) tvFavorite.isEnabled = enabled
        if (tvShare.isEnabled != enabled) tvShare.isEnabled = enabled
    }

    /** 原 d(int)：竖排翻页（按屏幕宽度 1/3、2/3 分界）。 */
    private fun handlePageTurn(rawX: Int) {
        val pages = pageTexts ?: return
        if (ReadSettings.isLeftToRight) {
            if (rawX >= (screenWidth * 2) / 3) {
                if (currentPage == pageCount) {
                    ToastUtils.show(this, "已是最后一页")
                } else {
                    currentPage++
                    tvPoemContent.text = pages[currentPage - 1]
                    scvCover.setFullScroll(true)
                    tvPoemPage.text = "•$currentPage/$pageCount•"
                    tvPoemContent.requestLayout()
                }
            }
            if (rawX <= screenWidth / 3) {
                if (currentPage != 1) {
                    currentPage--
                    tvPoemContent.text = pages[currentPage - 1]
                    scvCover.setFullScroll(true)
                    tvPoemPage.text = "•$currentPage/$pageCount•"
                    tvPoemContent.requestLayout()
                    return
                }
                ToastUtils.show(this, "已是第一页")
            }
            return
        }
        if (rawX <= screenWidth / 3) {
            if (currentPage == pageCount) {
                ToastUtils.show(this, "已是最后一页")
            } else {
                currentPage++
                tvPoemContent.text = pages[currentPage - 1]
                scvCover.setFullScroll(true)
                tvPoemPage.text = "•$currentPage/$pageCount•"
                tvPoemContent.requestLayout()
            }
        }
        if (rawX >= (screenWidth * 2) / 3) {
            if (currentPage != 1) {
                currentPage--
                tvPoemContent.text = pages[currentPage - 1]
                scvCover.setFullScroll(true)
                tvPoemPage.text = "•$currentPage/$pageCount•"
                tvPoemContent.requestLayout()
                return
            }
            ToastUtils.show(this, "已是第一页")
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

    /** 原 n()：找控件并挂点击监听。 */
    private fun findViews() {
        ivBack = findViewById(R.id.iv_back)
        tvFavorite = findViewById(R.id.tv_favorite)
        tvShare = findViewById(R.id.tv_share)
        llShareFavorite = findViewById(R.id.ll_share_favorite)
        rlTopbar = findViewById(R.id.rl_topbar)
        civHeader = findViewById(R.id.civ_header)
        tvAuthorV = findViewById(R.id.tv_author_v)
        rlAuthor = findViewById(R.id.rl_author)
        rlPoemContent = findViewById(R.id.rl_poem_content)
        tvPoemTitleInvisible = findViewById(R.id.tv_poem_title_invisible)
        tvPoemTitleSmall = findViewById(R.id.tv_poem_title_small)
        tvPoemTitleBig = findViewById(R.id.tv_poem_title_big)
        tvContent = findViewById(R.id.tv_content)
        tvZhujie = findViewById(R.id.tv_zhujie)
        tvFanyi = findViewById(R.id.tv_fanyi)
        tvShangxi = findViewById(R.id.tv_shangxi)
        tvAsk = findViewById(R.id.tv_ask)
        rlZhujie = findViewById(R.id.rl_zhujie)
        rlFanyi = findViewById(R.id.rl_fanyi)
        rlShangxi = findViewById(R.id.rl_shangxi)
        tvPoemPage = findViewById(R.id.tv_poem_page)
        tvPoemContent = findViewById(R.id.tv_poem_content)
        tvPoemZhujie = findViewById(R.id.tv_poem_zhujie)
        tvPoemFanyi = findViewById(R.id.tv_poem_fanyi)
        tvPoemShangxi = findViewById(R.id.tv_poem_shangxi)
        cvCover = findViewById(R.id.cv_cover)
        cvBottomBar = findViewById(R.id.cv_bottom_bar)
        rlAudioPlay = findViewById(R.id.rl_audio_play)
        btnPlay = findViewById(R.id.btn_play)
        btnPause = findViewById(R.id.btn_pause)
        btnAudio = findViewById(R.id.btn_audio)
        sbBar = findViewById(R.id.sb_bar)
        tvAudioLoadTip = findViewById(R.id.tv_audio_load_tip)
        scvCover = findViewById(R.id.scv_cover)
        hsvView = findViewById(R.id.hsv_view)
        rlRoot = findViewById(R.id.rl_root)
        tvContent.setOnClickListener(this)
        tvZhujie.setOnClickListener(this)
        tvFanyi.setOnClickListener(this)
        tvShangxi.setOnClickListener(this)
        tvAsk.setOnClickListener(this)
        ivBack.setOnClickListener(this)
        btnAudio.setOnClickListener(this)
        tvFavorite.setOnClickListener(this)
        // v217：竖排布局里 tv_share 原为 gone 且无点击响应（横排一直有），按用户要求加回来：
        // 显式置 VISIBLE + 换分享图标 + 挂监听（onClick 里走海报入口）。
        tvShare.visibility = View.VISIBLE
        tvShare.setBackgroundResource(R.drawable.ic_share_poem)
        tvShare.setOnClickListener(this)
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

    /** 原 x()：标题、作者头像与正文排版。 */
    private fun bindPoem() {
        val currentPoem = poem
        if (currentPoem != null) {
            val details = currentPoem.poemDetails
            val nameStr = details?.nameStr ?: ""
            var type = details?.type ?: ""
            val title = PoemFormatter.formatTitle(if (StringUtils.isEmpty(nameStr)) "NULL" else nameStr)
            tvPoemTitleInvisible.text = title
            tvPoemTitleSmall.text = title
            tvPoemTitleBig.text = title
            tvAuthorV.text = "[" + details?.chaodai + "] " + details?.author
            if (type == "曲" && (nameStr.contains("杂剧") || nameStr.contains("戏文"))) {
                type = "文言文"
                details?.type = "文言文"
            }
            val pic = currentPoem.poemAuthor?.pic
            BitmapLoader.load(
                "https://oss.guwendao.net/authorImg300/$pic.jpg",
                onSuccess = { bitmap ->
                    civHeader.setImageBitmap(bitmap)
                    rlAuthor.setBackgroundColor(dominantColorOrFallback(bitmap))
                },
                onFailure = {
                    civHeader.setImageResource(R.mipmap.ic_launcher)
                    BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)?.let {
                        rlAuthor.setBackgroundColor(dominantColorOrFallback(it))
                    }
                }
            )
            val content = PoemFormatter.formatVertical(details?.cont, type)
            if (type == "诗" || type == "词" || type == "曲" || content.length <= 650) {
                paged = false
                tvPoemContent.text = content
            } else {
                paged = true
                splitPages(content)
                currentPage = 1
                tvPoemContent.gravity = (if (ReadSettings.isLeftToRight) {
                    Gravity.LEFT
                } else {
                    Gravity.RIGHT
                }) or Gravity.CENTER_VERTICAL
                tvPoemContent.text = pageTexts?.get(0)
            }
        }
        if (!ReadSettings.isLeftToRight) {
            val smallParams = tvPoemTitleSmall.layoutParams as RelativeLayout.LayoutParams
            smallParams.addRule(RelativeLayout.ALIGN_PARENT_RIGHT, R.id.rl_topbar)
            smallParams.topMargin = xdp(30)
            smallParams.leftMargin = xdp(50)
            smallParams.rightMargin = xdp(50)
            tvPoemTitleSmall.layoutParams = smallParams
            tvPoemTitleSmall.gravity = Gravity.RIGHT
            val shareParams = llShareFavorite.layoutParams as RelativeLayout.LayoutParams
            shareParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT, R.id.rl_topbar)
            shareParams.topMargin = xdp(40)
            shareParams.leftMargin = xdp(50)
            shareParams.rightMargin = xdp(50)
            llShareFavorite.layoutParams = shareParams
        }
        tvPoemContent.setCustomActionMenuCallBack(verticalMenuCallback)
        scvCover.setOnOffsetChangedListener(this)
    }

    /** v284：xN 刻度已换绝对 dp（xN×0.4549dp），这里按同一口径取像素。 */
    private fun xdp(value: Int): Int = (value * 0.4549f * resources.displayMetrics.density).toInt()

    /** 原 y()：正文区域点击/触摸（翻页、展开封面）。 */
    private fun bindInteraction() {
        val clickListener = View.OnClickListener { view ->
            if (scvCover.isInitScrollEnabled()) {
                scvCover.setInitScroll(false)
            }
            if (scvCover.isFullScrollEnabled()) {
                scvCover.setFullScroll(false)
            }
            if (view.id == R.id.tv_poem_content && paged) {
                handlePageTurn(lastTouchRawX)
                if (lastTouchRawX <= screenWidth / 3 || lastTouchRawX >= (screenWidth * 2) / 3) {
                    return@OnClickListener
                }
            }
            setCoverExpanded(!coverExpanded)
        }
        tvPoemContent.setOnClickListener(clickListener)
        tvPoemZhujie.setOnClickListener(clickListener)
        tvPoemFanyi.setOnClickListener(clickListener)
        tvPoemShangxi.setOnClickListener(clickListener)
        tvPoemContent.setOnTouchListener { _, motionEvent ->
            if (scvCover.isInitScrollEnabled()) {
                scvCover.setInitScroll(false)
            }
            if (scvCover.isFullScrollEnabled()) {
                scvCover.setFullScroll(false)
            }
            if (motionEvent.action == MotionEvent.ACTION_UP && paged) {
                lastTouchRawX = motionEvent.rawX.toInt()
            }
            tvPoemContent.onTouchEvent(motionEvent)
        }
    }

    /** 原 z()：有朗诵音频时才显示音频入口。 */
    private fun bindAudioVisibility() {
        val currentPoem = poem
        AppLog.d(TAG, " author  " + currentPoem?.langsongAuthor)
        val visible = currentPoem?.poemDetails?.langsongAuthor
        rlAudioPlay.visibility = if (StringUtils.isEmpty(visible)) View.GONE else View.VISIBLE
    }

    /** 原 a(float)：封面滑动偏移回调。 */
    override fun onOffsetChanged(factor: Float) {
        AppLog.d(TAG, "offsetFactor： $factor")
        rlAuthor.alpha = factor
        rlPoemContent.alpha = 1.0f - factor
        setTabsEnabled(factor.toDouble() <= 0.1)
    }

    override fun showPoem(poem: Poem) {
    }

    override fun onMessage(message: String, failed: Boolean, action: String?) {
        LoadingUtils.dismiss()
        if (action == "fanyi") {
            tvPoemZhujie.text = "好像出问题了哦"
            tvPoemFanyi.text = "好像出问题了哦"
            selectTab(if (lastTabId == R.id.tv_zhujie) 1 else 2, false, true)
        } else if (action == "shangxi") {
            tvPoemShangxi.text = "好像出问题了哦"
            selectTab(3, false, true)
        } else {
            ToastUtils.show(this, message)
        }
    }

    override fun onAudioProgress(success: Boolean, progress: Int, path: String?) {
        AppLog.d(TAG, "下载 isComplete： $success  percent: $progress")
        if (isFinishing) {
            return
        }
        if (success) {
            tvAudioLoadTip.visibility = View.GONE
            audioPlayer = AudioPlayer(this, path ?: "", sbBar, btnPlay, btnPause)
            audioPlayer?.play()
        } else {
            if (!StringUtils.isEmpty(path) && path == "下载失败") {
                tvAudioLoadTip.text = "朗诵出现问题，请重试"
                btnAudio.visibility = View.VISIBLE
                return
            }
            tvAudioLoadTip.text = "正在准备朗诵...$progress%"
        }
    }

    override fun onFavoriteResult(success: Boolean, exists: Boolean) {
        LoadingUtils.dismiss()
        val message: String
        if (success) {
            message = if (exists) "收藏成功" else "收藏失败"
            if (exists) {
                EventHub.post(FavoriteChangedEvent(false, null))
            }
            tvFavorite.isActivated = exists
        } else {
            message = if (exists) "取消收藏成功" else "取消收藏失败"
            tvFavorite.isActivated = !exists
            if (exists) {
                EventHub.post(FavoriteChangedEvent(true, buildFavoriteItem()))
            }
        }
        ToastUtils.show(this, message)
    }

    /** 原 c(String, String)：选字菜单动作（全选/复制/翻译）。 */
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
            R.id.btn_audio -> {
                // 友盟打点：um_012
                scvCover.setInitScroll(false)
                btnAudio.visibility = View.GONE
                tvAudioLoadTip.visibility = View.VISIBLE
                val details = poem?.poemDetails
                presenter.downloadAudio(
                    this,
                    "https://song.gushiwen.cn/${details?.langsongAuthorPY}/${details?.id}.mp3",
                    tvPoemTitleInvisible.text.toString()
                )
            }
            R.id.iv_back -> onBackPressed()
            R.id.tv_content -> {
                // 友盟打点：um_013
                selectTab(0, false, true)
            }
            R.id.tv_fanyi -> {
                // 友盟打点：um_015
                lastTabId = R.id.tv_fanyi
                selectTab(2, false, true)
            }
            R.id.tv_favorite -> {
                if (tvFavorite.isActivated) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 友盟打点：um_011
                    presenter.addFavorite(this, buildFavoriteItem())
                }
            }
            R.id.tv_shangxi -> {
                // 友盟打点：um_017
                selectTab(3, false, true)
            }
            R.id.tv_share -> {
                // v167 起分享改为生成海报；v217 补回竖排页入口
                PosterEntry.open(this, poem)
            }
            R.id.tv_ask -> {
                AskEntry.open(this, tvPoemTitleSmall.text.toString(), tvPoemContent.text.toString())
            }
            R.id.tv_zhujie -> {
                // 友盟打点：um_014
                lastTabId = R.id.tv_zhujie
                selectTab(1, false, true)
            }
        }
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

    companion object {
        private const val TAG = "PoemDetailVerticalActivity"

        /** 新站暂无译文/注解时的底栏占位说明。 */
        private const val FAN_YI_EMPTY = "新站暂未收录本诗的译文与注解。"

        /** 新站暂无赏析时的底栏占位说明。 */
        private const val SHANG_XI_EMPTY = "新站暂未收录本诗的赏析内容。"

        /** 原 static a(AppCompatActivity, Poem, Pair<View,String>[])：带共享元素的启动器。 */
        @JvmStatic
        fun start(
            activity: AppCompatActivity,
            poem: Poem,
            sharedElements: Array<Pair<View, String>>
        ) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                activity,
                *sharedElements.map {
                    androidx.core.util.Pair<View, String>(it.first, it.second)
                }.toTypedArray()
            )
            val intent = Intent(activity, PoemDetailVerticalActivity::class.java)
            intent.putExtra("poem", poem)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }
    }
}
