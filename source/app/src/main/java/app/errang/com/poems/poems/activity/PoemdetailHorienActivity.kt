package app.errang.com.poems.poems.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.ScrollView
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
import app.errang.com.poems.widget.JustifyTextView
import app.errang.com.poems.widget.VerticalSlideCoverView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import com.ShiWen.R

/**
 * 横排诗文详情页（jadx 蓝本：app/errang/com/poems/poems/activity/PoemdetailHorienActivity.java 全量逐行翻译）。
 *
 * 与原版差异（仅替换退役依赖，行为保持一致）：
 * - Glide + androidx.palette → [BitmapLoader]（成功取主色，失败回落主色背景）；
 * - EventBus → [EventHub]；
 * - 友盟统计 `um_xxx` → 行注释；
 * - 音频播放器 / 分享图 / 诗文格式化 / 加载框 / Toast / 状态栏高度均直调已落地 Kotlin API。
 *
 * 混淆成员「原名 → 新名」对照：
 * - 常量 W → TAG
 * - 字段 k → ivBack；l → tvFavorite；m → tvShare；n → llShareFavorite；o → rlTopBar；
 *   p → civHeader；q → tvAuthor；r → rlAuthor；s → rlPoemContent；t → tvPoemTitleInvisible；
 *   u → tvPoemTitleSmall；v → tvPoemTitleBig；w → tvContent；x → tvZhujie；y → tvFanyi；
 *   z → tvShangxi；A → rlZhujie；B → rlFanyi；C → rlShangxi；D → tvPoemPage；
 *   E → tvPoemContent；F → tvPoemZhujie；G → tvPoemFanyi；H → tvPoemShangxi；
 *   I → cvCover；J → cvBottomBar；K → rlAudioPlay；L → btnPlay；M → btnPause；
 *   N → btnAudio；O → sbBar；S → tvAudioLoadTip；T → scvCover；U → hsvView；V → rlRoot
 * - 字段 X → screenWidth；Y → screenHeight；Z → coverCollapsed；aa → foldAnimating；
 *   ab → foldOffset；ac → lastSelectedTabId；ad → pageCount；ae → currentPage；
 *   af → pageTexts；ag → paginated；ah → pageViewTouchRawX；ai → poem；
 *   aj → translation；ak → appreciation；al → presenter；am → audioPlayer；an → collapsedFlag
 * - 方法 A() → applyTextSize()；B() → bindTranslationAndAppreciation()；
 *   C() → refreshFavoriteActivated()；D() → buildFavoriteItem()；
 *   a(Bitmap) → dominantColorOf(bitmap)；a(View,float,float) → animateFoldTranslation(view,from,to)；
 *   a(AppCompatActivity,Poem,Pair[]) → start(activity,poem,sharedElements)；
 *   a(String) → splitIntoPages(content)；a(boolean) → setCoverCollapsed(collapsed)；
 *   b(View,float,float) → animateStatusBarTranslation(view,from,to)；
 *   b(boolean) → applyCollapsedState(collapsed)；
 *   c(View,float,float) → animateHorizontalTranslation(view,from,to)；
 *   c(String) → bindAnnotationText(text)；c(boolean) → setTabsEnabled(enabled)；
 *   d(int) → turnPageIfNeeded(scrollX)；d(String) → showTranslationPopup(text)；
 *   e(int) → selectTab(index)；n() → findViews()；o() → applyStatusBarInsets()；
 *   w() → applyLegacyCardStyle()；x() → bindPoemContent()；y() → setupClickAndTouch()；
 *   z() → setupAudioVisibility()；a(float) → onOffsetChanged(factor)；
 *   a(Poem) → showPoem(poem)；a(String,boolean,String) → onMessage(message,failed,action)；
 *   a(boolean,int,String) → onAudioProgress(success,progress,path)；
 *   a(boolean,boolean) → onFavoriteResult(success,exists)；
 *   b(String,String) → onAction(action,selected)
 */
class PoemdetailHorienActivity : BaseActivity(),
    View.OnClickListener,
    OnePoemPresenter.View,
    VerticalSlideCoverView.OnOffsetChangedListener {

    private var ivBack: ImageView? = null
    private var tvFavorite: TextView? = null
    private var tvShare: TextView? = null
    private var llShareFavorite: LinearLayout? = null
    private var rlTopBar: RelativeLayout? = null
    private var civHeader: ImageView? = null
    private var tvAuthor: TextView? = null
    private var rlAuthor: RelativeLayout? = null
    private var rlPoemContent: RelativeLayout? = null
    private var tvPoemTitleInvisible: TextView? = null
    private var tvPoemTitleSmall: TextView? = null
    private var tvPoemTitleBig: TextView? = null
    private var tvContent: TextView? = null
    private var tvZhujie: TextView? = null
    private var tvFanyi: TextView? = null
    private var tvShangxi: TextView? = null
    private var tvAsk: TextView? = null
    private var rlZhujie: RelativeLayout? = null
    private var rlFanyi: RelativeLayout? = null
    private var rlShangxi: RelativeLayout? = null
    private var tvPoemPage: TextView? = null
    private var tvPoemContent: SelectableTextView? = null
    private var tvPoemZhujie: JustifyTextView? = null
    private var tvPoemFanyi: JustifyTextView? = null
    private var tvPoemShangxi: JustifyTextView? = null
    private var cvCover: CardView? = null
    private var cvBottomBar: CardView? = null
    private var rlAudioPlay: RelativeLayout? = null
    private var btnPlay: Button? = null
    private var btnPause: Button? = null
    private var btnAudio: Button? = null
    private var sbBar: SeekBar? = null
    private var tvAudioLoadTip: TextView? = null
    private var scvCover: VerticalSlideCoverView? = null
    private var hsvView: ScrollView? = null
    private var rlRoot: RelativeLayout? = null

    private var screenWidth = 0
    private var screenHeight = 0

    /** 原 Z：封面是否已收起（false=展开）。 */
    private var coverCollapsed = false

    /** 原 aa：折叠动画进行中。 */
    private var foldAnimating = false

    /** 原 ab：折叠位移基准（500f）。 */
    private val foldOffset = 500.0f

    /** 原 ac：最近一次选中的底部页签 id。 */
    private var lastSelectedTabId = 0

    /** 原 ad：正文分页总数。 */
    private var pageCount = 1

    /** 原 ae：正文当前页（从 1 开始）。 */
    private var currentPage = 1

    /** 原 af：正文分页文本。 */
    private var pageTexts: MutableList<String>? = null

    /** 原 ag：正文是否超长分页。 */
    private var paginated = false

    /** 原 ah：正文区最后一次抬手 rawX。 */
    private var pageViewTouchRawX = 0

    private var poem: Poem? = null
    private var aiSpeech: SystemSpeech? = null
    private var translation: PoemFanYi? = null
    private var appreciation: PoemShangxi? = null
    private lateinit var presenter: OnePoemPresenter
    private var audioPlayer: AudioPlayer? = null

    /** 原 an：折叠状态缓存（原实现赋值后未再读取，保留以对齐结构）。 */
    private var collapsedFlag = false

    /** 原 A()：应用阅读字号。 */
    private fun applyTextSize() {
        val size = ReadSettings.textSize.toFloat()
        tvPoemContent?.setTextSize(1, size)
        tvPoemZhujie?.setTextSize(1, size)
        tvPoemFanyi?.setTextSize(1, size)
        tvPoemShangxi?.setTextSize(1, size)
    }

    /** 原 B()：绑定译文/赏析，处理底部栏与页码可见性。 */
    private fun bindTranslationAndAppreciation() {
        val fanYiList = poem?.poemFanYiList
        if (fanYiList == null || fanYiList.size == 0) {
            // 新站无译文/注解时仍保留底栏入口，避免阅读页只剩「原文」一项。
            rlZhujie?.visibility = View.VISIBLE
            rlFanyi?.visibility = View.VISIBLE
            translation = null
            tvPoemZhujie?.text = "\n\n\n" + FAN_YI_EMPTY + "\n\n\n"
            tvPoemFanyi?.text = "\n\n\n" + FAN_YI_EMPTY + "\n\n\n"
        } else {
            rlZhujie?.visibility = View.VISIBLE
            rlFanyi?.visibility = View.VISIBLE
            val iterator = fanYiList.iterator()
            if (iterator.hasNext()) {
                val next = iterator.next()
                if (next.nameStr?.contains("译文") == true) {
                    translation = next
                }
            }
            if (translation == null) {
                translation = fanYiList[0]
            }
            bindAnnotationText(PoemFormatter.formatContent(translation!!.cont, "文言文"))
        }

        val shangxiList = poem?.poemShangxiList
        if (shangxiList == null || shangxiList.size == 0) {
            rlShangxi?.visibility = View.VISIBLE
            appreciation = null
            tvPoemShangxi?.text = "\n\n\n" + SHANG_XI_EMPTY + "\n\n\n"
        } else {
            rlShangxi?.visibility = View.VISIBLE
            val iterator = shangxiList.iterator()
            if (iterator.hasNext()) {
                val next = iterator.next()
                if (next.nameStr?.contains("赏析") == true) {
                    appreciation = next
                }
            }
            if (appreciation == null) {
                appreciation = shangxiList[0]
            }
            tvPoemShangxi?.text = "\n\n" + PoemFormatter.formatContent(appreciation!!.cont, "文言文")
        }

        if (rlZhujie?.visibility == View.GONE &&
            rlFanyi?.visibility == View.GONE &&
            rlShangxi?.visibility == View.GONE
        ) {
            cvBottomBar?.visibility = View.GONE
        }

        if (paginated) {
            tvPoemPage?.text = "•1/$pageCount•"
        } else {
            tvPoemPage?.visibility = View.GONE
        }

        selectTab(0)
        refreshFavoriteActivated()
    }

    /** 原 C()：刷新收藏按钮激活态。 */
    private fun refreshFavoriteActivated() {
        tvFavorite?.isActivated = FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 D()：构造当前诗文的收藏条目。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val details = poem?.poemDetails ?: return item
        item.name = details.nameStr
        item.author = details.author
        val parts = PoemFormatter.formatContent(details.cont, details.type)
            .split("。")
            .dropLastWhile { it.isEmpty() }
        var cont = parts[0] + "。"
        if (parts.size > 1) {
            cont = cont + parts[1] + "。"
        }
        item.cont = cont.replace("\n", "").replace(" ", "").replace("\u3000\u3000", "")
        item.type = 1
        item.typeId = details.id
        item.dynasty = details.chaodai
        item.typeIdStr = details.idnew
        FavoriteSupport.adjustLocalFavorite(item)
        return item
    }

    /** 原 a(Bitmap)：取图片主色（Palette 等价实现，空色回落 colorPrimaryDark）。 */
    private fun dominantColorOf(bitmap: Bitmap): Int {
        val color = BitmapLoader.dominantColor(bitmap)
        return if (color == 0) {
            ContextCompat.getColor(this, R.color.colorPrimaryDark)
        } else {
            color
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

    /** 原 c(View,float,float)：水平位移动画。 */
    private fun animateHorizontalTranslation(view: View, from: Float, to: Float) {
        val animator = ObjectAnimator.ofFloat(view, "translationX", from, to)
        animator.duration = 300L
        animator.start()
    }

    /** 原 a(boolean)：收起/展开封面。 */
    private fun setCoverCollapsed(collapsed: Boolean) {
        applyCollapsedState(collapsed)
        collapsedFlag = collapsed
    }

    /** 原 b(boolean)：执行封面收起/展开的联动动画。 */
    private fun applyCollapsedState(collapsed: Boolean) {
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

    /** v212：整组移出父容器宽度，避免原先只移 foldOffset/2 时右侧露出一点图标。 */
    private fun shareHideOffset(): Float {
        val parentWidth = (llShareFavorite?.parent as? View)?.width ?: 0
        return if (parentWidth > 0) parentWidth.toFloat() else foldOffset
    }

    /** 原 c(String)：拆分「注释」与译文正文。 */
    private fun bindAnnotationText(text: String) {
        if (text.contains("注释")) {
            val parts = text.split("注释")
            tvPoemZhujie?.text = "\n\n" + parts[1] + "\n\n\n"
            tvPoemFanyi?.text = "\n\n" + parts[0] + "\n\n\n"
        } else {
            tvPoemZhujie?.text = "\n\n\n暂无注解\n\n\n"
            tvPoemFanyi?.text = text
        }
    }

    /** 原 c(boolean)：统一启停底部页签。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvContent?.isEnabled != enabled) tvContent?.isEnabled = enabled
        if (tvZhujie?.isEnabled != enabled) tvZhujie?.isEnabled = enabled
        if (tvFanyi?.isEnabled != enabled) tvFanyi?.isEnabled = enabled
        if (tvShangxi?.isEnabled != enabled) tvShangxi?.isEnabled = enabled
        if (tvFavorite?.isEnabled != enabled) tvFavorite?.isEnabled = enabled
        if (tvShare?.isEnabled != enabled) tvShare?.isEnabled = enabled
    }

    /** 原 d(int)：按抬手位置翻页。 */
    private fun turnPageIfNeeded(scrollX: Int) {
        if (scrollX >= (screenWidth * 2) / 3) {
            if (currentPage == pageCount) {
                ToastUtils.show(this, "已是最后一页")
            } else {
                currentPage++
                tvPoemContent?.setText(pageBody(pageTexts!![currentPage - 1]))
                tvPoemPage?.setText("•$currentPage/$pageCount•")
            }
        }
        if (scrollX <= screenWidth / 3) {
            if (currentPage == 1) {
                ToastUtils.show(this, "已是第一页")
                return
            }
            currentPage--
            tvPoemContent?.setText(pageBody(pageTexts!![currentPage - 1]))
            tvPoemPage?.setText("•$currentPage/$pageCount•")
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
        val anchor = rlTopBar
        if (anchor != null) {
            popupWindow.showAtLocation(anchor, Gravity.TOP or Gravity.RIGHT, 10, topBarHeight * 2)
        }
        popupWindow.setOnDismissListener {
        }
    }

    /** 原 e(int)：切换「原文/注解/译文/赏析」页签。 */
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

        tvPoemContent?.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvPoemZhujie?.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvPoemFanyi?.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvPoemShangxi?.visibility = if (index == 3) View.VISIBLE else View.GONE

        if (paginated) {
            tvPoemPage?.visibility = if (index != 0) View.GONE else View.VISIBLE
        }

        var title = tvPoemTitleBig?.text?.toString() ?: ""
        if (index != 0) {
            title += when (index) {
                1 -> " 注解"
                2 -> " 译文"
                else -> " 赏析"
            }
        }
        tvPoemTitleSmall?.text = title
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 n()：绑定全部控件。 */
    private fun findViews() {
        ivBack = findViewById<ImageView>(R.id.iv_back)
        tvFavorite = findViewById<TextView>(R.id.tv_favorite)
        tvShare = findViewById<TextView>(R.id.tv_share)
        llShareFavorite = findViewById<LinearLayout>(R.id.ll_share_favorite)
        rlTopBar = findViewById<RelativeLayout>(R.id.rl_topbar)
        civHeader = findViewById<ImageView>(R.id.civ_header)
        tvAuthor = findViewById<TextView>(R.id.tv_author_v)
        rlAuthor = findViewById<RelativeLayout>(R.id.rl_author)
        rlPoemContent = findViewById<RelativeLayout>(R.id.rl_poem_content)
        tvPoemTitleInvisible = findViewById<TextView>(R.id.tv_poem_title_invisible)
        tvPoemTitleSmall = findViewById<TextView>(R.id.tv_poem_title_small)
        tvPoemTitleBig = findViewById<TextView>(R.id.tv_poem_title_big)
        tvContent = findViewById<TextView>(R.id.tv_content)
        tvZhujie = findViewById<TextView>(R.id.tv_zhujie)
        tvFanyi = findViewById<TextView>(R.id.tv_fanyi)
        tvShangxi = findViewById<TextView>(R.id.tv_shangxi)
        tvAsk = findViewById<TextView>(R.id.tv_ask)
        rlZhujie = findViewById<RelativeLayout>(R.id.rl_zhujie)
        rlFanyi = findViewById<RelativeLayout>(R.id.rl_fanyi)
        rlShangxi = findViewById<RelativeLayout>(R.id.rl_shangxi)
        tvPoemPage = findViewById<TextView>(R.id.tv_poem_page)
        tvPoemContent = findViewById<SelectableTextView>(R.id.tv_poem_content)
        tvPoemZhujie = findViewById<JustifyTextView>(R.id.tv_poem_zhujie)
        tvPoemFanyi = findViewById<JustifyTextView>(R.id.tv_poem_fanyi)
        tvPoemShangxi = findViewById<JustifyTextView>(R.id.tv_poem_shangxi)
        cvCover = findViewById<CardView>(R.id.cv_cover)
        cvBottomBar = findViewById<CardView>(R.id.cv_bottom_bar)
        rlAudioPlay = findViewById<RelativeLayout>(R.id.rl_audio_play)
        btnPlay = findViewById<Button>(R.id.btn_play)
        btnPause = findViewById<Button>(R.id.btn_pause)
        btnAudio = findViewById<Button>(R.id.btn_audio)
        sbBar = findViewById<SeekBar>(R.id.sb_bar)
        tvAudioLoadTip = findViewById<TextView>(R.id.tv_audio_load_tip)
        scvCover = findViewById<VerticalSlideCoverView>(R.id.scv_cover)
        hsvView = findViewById<ScrollView>(R.id.hsv_view)
        rlRoot = findViewById<RelativeLayout>(R.id.rl_root)

        tvContent?.setOnClickListener(this)
        tvZhujie?.setOnClickListener(this)
        tvFanyi?.setOnClickListener(this)
        tvShangxi?.setOnClickListener(this)
        tvAsk?.setOnClickListener(this)
        ivBack?.setOnClickListener(this)
        btnAudio?.setOnClickListener(this)
        tvFavorite?.setOnClickListener(this)
        tvShare?.setOnClickListener(this)
    }

    /** 原 o()：顶栏与返回键让出状态栏高度。 */
    private fun applyStatusBarInsets() {
        val statusBarHeight = SystemBarHelper.getStatusBarHeight(this)
        val topBarParams = rlTopBar?.layoutParams as? ViewGroup.MarginLayoutParams
        topBarParams?.topMargin = statusBarHeight
        val backParams = ivBack?.layoutParams as? ViewGroup.MarginLayoutParams
        backParams?.topMargin = statusBarHeight
    }

    /** 原 w()：低版本卡片阴影/圆角兜底。 */
    private fun applyLegacyCardStyle() {
        val cover = cvCover ?: return
        legacyCardElevation(cover, cover.cardElevation.toInt(), false)
        cvBottomBar?.let { legacyCardElevation(it, cover.cardElevation.toInt(), true) }
        legacyCardRadius(cover)
        cvBottomBar?.let { legacyCardRadius(it) }
    }

    /** 原 x()：填充诗文信息、正文与作者头像。 */
    private fun bindPoemContent() {
        val poem = this.poem
        if (poem != null) {
            val details = poem.poemDetails
            if (details != null) {
                val nameStr = details.nameStr
                var type = details.type ?: ""
                val title = if (StringUtils.isEmpty(nameStr)) "NULL" else nameStr

                tvPoemTitleInvisible?.text = PoemFormatter.formatTitle(title)
                tvPoemTitleSmall?.text = PoemFormatter.formatTitle(title)
                tvPoemTitleBig?.text = PoemFormatter.formatTitle(title)
                tvAuthor?.text = "[" + details.chaodai + "] " + details.author

                if (type == "曲" && (nameStr?.contains("杂剧") == true || nameStr?.contains("戏文") == true)) {
                    type = "文言文"
                    details.type = "文言文"
                }

                BitmapLoader.load(
                    "https://oss.guwendao.net/authorImg300/" + poem.poemAuthor?.pic + ".jpg",
                    { bitmap ->
                        civHeader?.setImageBitmap(bitmap)
                        rlAuthor?.setBackgroundColor(dominantColorOf(bitmap))
                    },
                    {
                        civHeader?.setImageResource(R.mipmap.ic_launcher)
                        rlAuthor?.setBackgroundColor(
                            ContextCompat.getColor(this, R.color.colorPrimary)
                        )
                    }
                )

                val content = PoemFormatter.formatContent(details.cont, type)
                // v233：横排阅读页正文一律居中（原先文言文走两端对齐，是 v232 漏掉的一处）
                tvPoemContent?.setTextJustify(false)
                tvPoemContent?.gravity = Gravity.CENTER

                if (type == "诗" || type == "词" || type == "曲" || content.length <= 1300) {
                    paginated = false
                    tvPoemContent?.setText(pageBody(content))
                } else {
                    paginated = true
                    splitIntoPages(content)
                    currentPage = 1
                    tvPoemContent?.setText(pageBody(pageTexts!![0]))
                }
            }
        }
        tvPoemContent?.setCustomActionMenuCallBack(this)
        scvCover?.setOnOffsetChangedListener(this)
    }

    /** 原 y()：正文点击翻页/折叠、抬手记录 rawX。 */
    private fun setupClickAndTouch() {
        val clickListener = View.OnClickListener { view ->
            if (view.id == R.id.tv_poem_content && paginated) {
                turnPageIfNeeded(pageViewTouchRawX)
                if (pageViewTouchRawX <= screenWidth / 3 ||
                    pageViewTouchRawX >= (screenWidth * 2) / 3
                ) {
                    return@OnClickListener
                }
            }
            setCoverCollapsed(!coverCollapsed)
        }
        tvPoemContent?.setOnClickListener(clickListener)
        tvPoemZhujie?.setOnClickListener(clickListener)
        tvPoemFanyi?.setOnClickListener(clickListener)
        tvPoemShangxi?.setOnClickListener(clickListener)
        tvPoemContent?.setOnTouchListener { _, motionEvent ->
            if (motionEvent.action == MotionEvent.ACTION_UP && paginated) {
                pageViewTouchRawX = motionEvent.rawX.toInt()
            }
            tvPoemContent?.onTouchEvent(motionEvent) ?: false
        }
    }

    /** 原 z()：无朗诵作者时隐藏音频播放条。 */
    private fun setupAudioVisibility() {
        val currentPoem = poem
        AppLog.d(TAG, " author  " + currentPoem?.langsongAuthor)
        rlAudioPlay?.visibility =
            if (currentPoem == null || currentPoem.poemDetails == null ||
                StringUtils.isEmpty(currentPoem.poemDetails?.langsongAuthor)
            ) {
                View.GONE
            } else {
                View.VISIBLE
            }
    }

    /** 原 a(float)：封面滑动偏移回调。 */
    override fun onOffsetChanged(factor: Float) {
        AppLog.d(TAG, "offsetFactor： $factor")
        rlAuthor?.alpha = factor
        rlPoemContent?.alpha = 1.0f - factor
        setTabsEnabled(factor <= 0.1f)
    }

    /** 原 a(Poem)：加载成功回调（本页数据由 intent 传入，原实现为空）。 */
    override fun showPoem(poem: Poem) {
    }

    /** 原 a(String,boolean,String)：加载失败/分享失败提示。 */
    override fun onMessage(message: String, failed: Boolean, action: String?) {
        LoadingUtils.dismiss()
        val tab: Int
        if (action == "fanyi") {
            tvPoemFanyi?.text = "\n\n\n好像出问题了哦\n\n\n"
            tvPoemZhujie?.text = "\n\n\n好像出问题了哦\n\n\n"
            tab = if (lastSelectedTabId == R.id.tv_zhujie) 1 else 2
        } else if (action != "shangxi") {
            ToastUtils.show(this, message)
            return
        } else {
            tvPoemShangxi?.text = "\n\n\n好像出问题了哦\n\n\n"
            tab = 3
        }
        selectTab(tab)
    }

    /** 原 a(boolean,int,String)：朗诵音频下载进度回调。 */
    override fun onAudioProgress(success: Boolean, progress: Int, path: String?) {
        AppLog.d(TAG, "下载 isComplete： $success  percent: $progress")
        if (isFinishing) {
            return
        }
        if (success) {
            tvAudioLoadTip?.visibility = View.GONE
            audioPlayer = AudioPlayer(
                this, path ?: "", sbBar!!, btnPlay!!, btnPause!!
            )
            audioPlayer?.play()
        } else {
            if (!StringUtils.isEmpty(path) && path == "下载失败") {
                tvAudioLoadTip?.text = "朗诵出现问题，请重试"
                btnAudio?.visibility = View.VISIBLE
                return
            }
            tvAudioLoadTip?.text = "正在准备朗诵..." + progress + "%"
        }
    }

    /** 原 a(boolean,boolean)：收藏/取消收藏结果回调。 */
    override fun onFavoriteResult(success: Boolean, exists: Boolean) {
        LoadingUtils.dismiss()
        val message: String
        if (success) {
            message = if (exists) "收藏成功" else "收藏失败"
            if (exists) {
                EventHub.post(FavoriteChangedEvent(false, null))
            }
            tvFavorite?.isActivated = exists
        } else {
            message = if (exists) "取消收藏成功" else "取消收藏失败"
            tvFavorite?.isActivated = !exists
            if (exists) {
                EventHub.post(FavoriteChangedEvent(true, buildFavoriteItem()))
            }
        }
        ToastUtils.show(this, message)
    }

    /** 原 b(String,String)：选字菜单动作（翻译/全选/复制）。 */
    override fun onAction(action: String, selected: String) {
        if (action == "全选") {
            // 原 um_018 统计点（友盟已退役）
        }
        if (action == "复制") {
            // 原 um_019 统计点（友盟已退役）
        }
        if (action == "翻译") {
            // 原 um_020 统计点（友盟已退役）
            val word = selected.replace(" ", "")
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
            R.id.btn_audio -> {
                // 原 um_012 统计点（友盟已退役）
                btnAudio?.visibility = View.GONE
                tvAudioLoadTip?.visibility = View.VISIBLE
                presenter.downloadAudio(
                    this,
                    "https://song.gushiwen.cn/" + poem?.poemDetails?.langsongAuthorPY +
                        "/" + poem?.poemDetails?.id + ".mp3",
                    tvPoemTitleInvisible?.text?.toString() ?: ""
                )
                return
            }

            R.id.iv_back -> {
                onBackPressed()
                return
            }

            R.id.tv_content -> {
                // 原 um_013 统计点（友盟已退役）
                selectTab(0)
                return
            }

            R.id.tv_fanyi -> {
                // 原 um_015 统计点（友盟已退役）
                lastSelectedTabId = R.id.tv_fanyi
                selectTab(2)
                return
            }

            R.id.tv_favorite -> {
                if (tvFavorite?.isActivated == true) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 原 um_011 统计点（友盟已退役）
                    presenter.addFavorite(this, buildFavoriteItem())
                }
                return
            }

            R.id.tv_shangxi -> {
                // 原 um_017 统计点（友盟已退役）
                selectTab(3)
                return
            }

            R.id.tv_ask -> {
                AskEntry.open(
                    this,
                    tvPoemTitleSmall?.text?.toString(),
                    tvPoemContent?.text?.toString()
                )
                return
            }

            R.id.tv_share -> {
                // v167 起分享改为生成海报
                PosterEntry.open(this, poem)
                return
            }

            R.id.tv_zhujie -> {
                AppLog.d("PoemDetailVerticalActivity", "注解 ")
                // 原 um_014 统计点（友盟已退役）
                lastSelectedTabId = R.id.tv_zhujie
                selectTab(1)
                return
            }
        }
    }

    /**
     * 正文展示文本：首部不再额外留空行（顶部间距由 ScrollView 的 paddingTop 提供），
     * 尾部裁掉所有空白（含 \r、全角空格）后只留 1 个换行——配合 ScrollView 的
     * paddingBottom（约 1 行）合计约 2 行，仅用于避开底栏，避免章尾大片可拉动的空白。
     */
    private fun pageBody(text: String?): String =
        (text ?: "").trimEnd() + "\n"

    /** 原 a(String)：正文按 650 字上限切页。 */
    private fun splitIntoPages(content: String) {
        val pages = pageTexts ?: ArrayList<String>().also { pageTexts = it }
        pages.clear()
        val lines = content.split("\n")
        if (lines.size < 3) {
            pages.add(content)
        } else {
            var sb = "\n"
            for (i in lines.indices) {
                AppLog.d(TAG, "sub text : " + lines[i])
                if (sb.length > 325) {
                    if ((sb + lines[i]).length > 650) {
                        pages.add(sb)
                        sb = ""
                    }
                }
                sb = sb + lines[i] + "\n"
                if (i == lines.size - 1) {
                    pages.add(sb)
                }
            }
        }
        // 末页过短（不足半页）时并入上一页：否则章尾会剩一小段文字 + 大片空白，
        // 用户下拉时只能看到空白行。并入后每页仍可整页滚动，章尾只留避让底栏的 2 行。
        if (pages.size >= 2 && pages[pages.size - 1].trim().length < 325) {
            val tail = pages.removeAt(pages.size - 1)
            pages[pages.size - 1] = pages[pages.size - 1] + tail.trimStart('\n')
        }
        pageCount = pages.size
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(4718592)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_poem_detail_horienzinal)
        openDictDatabase()

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height
        poem = intent.getSerializableExtra("poem") as Poem
        presenter = OnePoemPresenter(this)

        findViews()
        applyStatusBarInsets()
        applyLegacyCardStyle()
        applyTextSize()
        bindPoemContent()
        setupAudioVisibility()
        bindTranslationAndAppreciation()
        setupClickAndTouch()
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
        if (audioPlayer != null && !StringUtils.isEmpty(poem?.poemDetails?.langsongAuthor)) {
            audioPlayer?.release()
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
    }

    companion object {
        /** 原 W。 */
        private const val TAG = "PoemdetailHorienActivity"

        /** 新站暂无译文/注解时的底栏占位说明。 */
        private const val FAN_YI_EMPTY = "新站暂未收录本诗的译文与注解。"

        /** 新站暂无赏析时的底栏占位说明。 */
        private const val SHANG_XI_EMPTY = "新站暂未收录本诗的赏析内容。"

        /**
         * 原 static a(AppCompatActivity,Poem,d[])：带共享元素转场启动。
         * 注：BluePrint 用 androidx.core.util.Pair，这里按项目约定入参 Kotlin Pair，内部转换。
         */
        @JvmStatic
        fun start(
            activity: AppCompatActivity,
            poem: Poem,
            sharedElements: Array<out Pair<View, String>>
        ) {
            val pairs = sharedElements.map {
                androidx.core.util.Pair<View, String>(it.first, it.second)
            }.toTypedArray()
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(activity, *pairs)
            val intent = Intent(activity, PoemdetailHorienActivity::class.java)
            intent.putExtra("poem", poem)
            ActivityCompat.startActivity(activity, intent, options.toBundle())
        }
    }
}
