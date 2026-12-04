package app.errang.com.poems.poems.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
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
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.cardview.widget.CardView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.FavoriteChangedEvent
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.poems.media.AudioPlayer
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.gateway.AskEntry
import app.errang.com.poems.gateway.PosterEntry
import app.errang.com.poems.gateway.SystemSpeech
import app.errang.com.poems.poems.model.PoemFanYi
import app.errang.com.poems.poems.model.PoemShangxi
import app.errang.com.poems.poems.presenter.OnePoemPresenter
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

/**
 * 诗文详情-常规变体（jadx 蓝本：poems/activity/PoemDetailActivity.java 全量逐行翻译）。
 *
 * 折叠头图 + 注解/译文/赏析底部栏 + 朗诵音频 + 收藏 + 正文分页 + 逐字翻译。
 *
 * 与原版差异（仅替换退役依赖，行为保持一致）：
 * - Glide3 + Palette → [BitmapLoader]（成功取主色染 toolbarLayout，失败回落 launcher 图标色）；
 * - EventBus → [EventHub]；友盟 `um_xxx` 统计 → 行注释；
 * - fastjson/Map 字典查询 → `dbHelper.queryDictMeanings`；
 * - 音频播放器 / 分享图 / 诗文排版 / 加载框 / Toast / 状态栏高度直调已落地 Kotlin API。
 * 注：蓝本 [bindSections] 只处理三个栏目的显隐与页签态，未填充注解/译文/赏析正文（原实现即如此）。
 *
 * 混淆成员「原名 → 新名」对照：
 * - 常量 O → TAG
 * - 字段 k → ivBack；l → tvFavorite；m → appBar；n → toolbarLayout；o → toolbar；p → civHeader；
 *   q → tvAuthorV；r → rlAuthor；s → tvPoemTitle；t → tvContent；u → tvZhujie；v → tvFanyi；
 *   w → tvShangxi；x → rlZhujie；y → rlFanyi；z → rlShangxi；A → nsvContent；B → tvPoemContent；
 *   C → tvPoemZhujie；D → tvPoemFanyi；E → tvPoemShangxi；F → cvBottomBar；G → contentProgressBar；
 *   H → rlAudioPlay；I → btnPlay；J → btnPause；K → btnAudio；L → sbBar；M → tvAudioLoadTip；
 *   N → rlRoot
 * - 字段 S/T → screenWidth/screenHeight；ac → pageTexts；af → poem；ag → fanYi；ah → shangXi；
 *   ai → presenter；aj → audioPlayer；U → bottomBarHidden；V → animating；W → bottomBarOffset；
 *   X → titleCollapsed；Y → appBarOffset；Z → lastSelectedTabId；aa → pageCount；ab → currentPage；
 *   ad → paginated；ae → pageTouchRawX
 * - 方法 A() → bindSections()；B() → refreshFavoriteActivated()；C() → buildFavoriteItem()；
 *   a(Bitmap) → dominantColorOf(bitmap)；a(View,float,float) → animateBottomBar(view,from,to)；
 *   a(String) → splitIntoPages(text)；a(boolean) → setTabsEnabled(enabled)；
 *   c(String) → showHanziPopup(text)；d(int) → selectTab(index)；e(int) → handlePageTurn(x)；
 *   n() → findViews()；o() → applyStatusBarInsets()；w() → bindAudioVisibility()；
 *   x() → bindPoem()；y() → bindInteraction()；z() → applyTextSize()；
 *   a(int,int) → animateBottomBarByOffset(verticalOffset,totalScroll)；
 *   a(Poem) → showPoem(poem)；a(AppBarLayout,int) → onOffsetChanged(appBar,verticalOffset)；
 *   a(String,boolean,String) → onMessage(message,failed,action)；
 *   a(boolean,int,String) → onAudioProgress(success,progress,path)；
 *   a(boolean,boolean) → onFavoriteResult(success,exists)；
 *   b(String,String) → onTextAction(action,text)
 */
class PoemDetailActivity : BaseActivity(),
    View.OnClickListener,
    OnePoemPresenter.View,
    AppBarLayout.OnOffsetChangedListener {

    private lateinit var ivBack: ImageView
    private lateinit var tvFavorite: TextView
    private lateinit var appBar: AppBarLayout
    private lateinit var toolbarLayout: CollapsingToolbarLayout
    private lateinit var toolbar: Toolbar
    private lateinit var civHeader: ImageView
    private lateinit var tvAuthorV: TextView
    private lateinit var rlAuthor: RelativeLayout
    private lateinit var tvPoemTitle: TextView
    private lateinit var tvContent: TextView
    private lateinit var tvZhujie: TextView
    private lateinit var tvFanyi: TextView
    private lateinit var tvShangxi: TextView
    private lateinit var tvAsk: TextView
    private lateinit var rlZhujie: RelativeLayout
    private lateinit var rlFanyi: RelativeLayout
    private lateinit var rlShangxi: RelativeLayout
    private lateinit var nsvContent: NestedScrollView
    private lateinit var tvPoemContent: SelectableTextView
    private lateinit var tvPoemZhujie: TextView
    private lateinit var tvPoemFanyi: TextView
    private lateinit var tvPoemShangxi: TextView
    private lateinit var cvBottomBar: CardView
    private lateinit var contentProgressBar: ProgressBar
    private lateinit var rlAudioPlay: RelativeLayout
    private lateinit var btnPlay: Button
    private lateinit var btnPause: Button
    private lateinit var btnAudio: Button
    private lateinit var sbBar: SeekBar
    private lateinit var tvAudioLoadTip: TextView
    private lateinit var rlRoot: RelativeLayout

    private var screenWidth = 0
    private var screenHeight = 0

    private var pageTexts: MutableList<String>? = null
    private var poem: Poem? = null
    private var aiSpeech: SystemSpeech? = null
    private var fanYi: PoemFanYi? = null
    private var shangXi: PoemShangxi? = null
    private lateinit var presenter: OnePoemPresenter
    private var audioPlayer: AudioPlayer? = null

    /** 原 U：底栏是否已下移隐藏。 */
    private var bottomBarHidden = false

    /** 原 V：底栏位移动画进行中。 */
    private var animating = false

    /** 原 W：底栏下移距离（500f）。 */
    private val bottomBarOffset = 500.0f

    /** 原 X：标题栏是否已完全收起（作者栏透明）。 */
    private var titleCollapsed = false

    /** 原 Y：最近一次 AppBar 偏移（原实现只写不读，保留以对齐结构）。 */
    private var appBarOffset = -1

    /** 原 Z：最近一次点击的「注解/译文」页签 id。 */
    private var lastSelectedTabId = 0

    /** 原 aa：正文分页总数。 */
    private var pageCount = 1

    /** 原 ab：正文当前页（从 1 开始）。 */
    private var currentPage = 1

    /** 原 ad：正文是否超长分页。 */
    private var paginated = false

    /** 原 ae：正文区最后一次抬手 rawX。 */
    private var pageTouchRawX = 0

    /** 原 A()：绑定三栏目可见性、默认页签、收藏态并回到顶部。 */
    private fun bindSections() {
        val fanYiList = poem?.poemFanYiList
        if (fanYiList == null || fanYiList.size == 0) {
            // 新站无译文/注解时仍保留底栏入口，避免阅读页只剩「原文」一项。
            rlZhujie.visibility = View.VISIBLE
            rlFanyi.visibility = View.VISIBLE
            fanYi = null
            tvPoemZhujie.text = FAN_YI_EMPTY
            tvPoemFanyi.text = FAN_YI_EMPTY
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
        }

        val shangXiList = poem?.poemShangxiList
        if (shangXiList == null || shangXiList.size == 0) {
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
        }

        if (rlZhujie.visibility == View.GONE &&
            rlFanyi.visibility == View.GONE &&
            rlShangxi.visibility == View.GONE
        ) {
            cvBottomBar.visibility = View.GONE
        }

        selectTab(0)
        refreshFavoriteActivated()
        nsvContent.scrollTo(0, 0)
    }

    /** 原 B()：刷新收藏按钮激活态。 */
    private fun refreshFavoriteActivated() {
        tvFavorite.isActivated = FavoriteRepository(this).isFavoriteExists(buildFavoriteItem())
    }

    /** 原 C()：构造当前诗文的收藏条目。 */
    private fun buildFavoriteItem(): FavoriteItem {
        val item = FavoriteItem()
        val details = poem?.poemDetails ?: return item
        item.name = details.nameStr
        item.author = details.author
        val parts = PoemFormatter.formatContent(details.cont, details.type).split("。")
        var cont = parts[0] + "。"
        if (parts.size > 1) {
            cont = cont + parts[1] + "。"
        }
        item.cont = cont.replace("\n", "").replace(" ", "").replace("\u3000\u3000", "")
        item.type = 1
        item.typeId = details.id
        item.dynasty = details.chaodai
        // 蓝本此处未赋 type_id_str（收藏去重/删除会按 "null" 查询），与横排/竖排详情页保持一致补 idnew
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

    /** 原 a(String)：把长正文切成若干页（每页上限 1200 字）。 */
    private fun splitIntoPages(text: String) {
        var pages = pageTexts
        if (pages == null) {
            pages = ArrayList()
            pageTexts = pages
        } else {
            pages.clear()
        }
        val lines = text.split("\n")
        if (lines.size < 4) {
            pages.add(text.trimEnd() + "\n")
        } else {
            var buffer = ""
            for (i in lines.indices) {
                AppLog.d(TAG, "sub text : " + lines[i])
                if (buffer.length > 600) {
                    if ((buffer + lines[i]).length > 1200) {
                        pages.add(buffer.trimEnd() + "\n")
                        buffer = ""
                    }
                }
                buffer = buffer + lines[i] + "\n"
                if (i == lines.size - 1) {
                    // 尾部裁掉所有空白后只留 1 个换行（配合 ScrollView paddingBottom 约 2 行），
                    // 去掉 fromHtml 的 </p> 与逐行拼接叠加出的大片空白。
                    pages.add(buffer.trimEnd() + "\n")
                }
            }
        }
        pageCount = pages.size
    }

    /** 原 a(boolean)：统一启停底部栏与收藏按钮。 */
    private fun setTabsEnabled(enabled: Boolean) {
        if (tvContent.isEnabled != enabled) tvContent.isEnabled = enabled
        if (tvZhujie.isEnabled != enabled) tvZhujie.isEnabled = enabled
        if (tvFanyi.isEnabled != enabled) tvFanyi.isEnabled = enabled
        if (tvShangxi.isEnabled != enabled) tvShangxi.isEnabled = enabled
        if (tvFavorite.isEnabled != enabled) tvFavorite.isEnabled = enabled
    }

    /** 原 c(String)：逐字翻译结果弹窗。 */
    @Suppress("DEPRECATION")
    private fun showHanziPopup(text: String) {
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

    /** 原 d(int)：切换「原文/注解/译文/赏析」页签。 */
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

        tvPoemContent.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvPoemZhujie.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvPoemFanyi.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvPoemShangxi.visibility = if (index == 3) View.VISIBLE else View.GONE
        // v322（D-177）：点哪个页签才请求对应 AI 内容，未点不请求。
        when (index) {
            1 -> aiSpeech?.loadZhujie()
            2 -> aiSpeech?.loadTranslation()
            3 -> aiSpeech?.loadAnalysis()
        }
    }

    /** 原 e(int)：按抬手位置翻页（屏幕左/右 1/3 为界）。 */
    private fun handlePageTurn(x: Int) {
        if (x >= (screenWidth * 2) / 3) {
            if (currentPage == pageCount) {
                ToastUtils.show(this, "已是最后一页")
            } else {
                currentPage++
                tvPoemContent.setText(pageTexts!![currentPage - 1])
                tvPoemContent.postInvalidate()
                contentProgressBar.progress = (currentPage * 100) / pageCount
                nsvContent.scrollTo(0, 0)
            }
        }
        if (x <= screenWidth / 3) {
            if (currentPage == 1) {
                ToastUtils.show(this, "已是第一页")
                return
            }
            currentPage--
            tvPoemContent.setText(pageTexts!![currentPage - 1])
            tvPoemContent.postInvalidate()
            contentProgressBar.progress = (currentPage * 100) / pageCount
            nsvContent.scrollTo(0, 0)
        }
    }

    /** 原 n()：绑定全部控件与点击事件。 */
    private fun findViews() {
        ivBack = findViewById(R.id.iv_back)
        tvFavorite = findViewById(R.id.tv_favorite)
        appBar = findViewById(R.id.app_bar)
        toolbarLayout = findViewById(R.id.toolbar_layout)
        toolbar = findViewById(R.id.toolbar)
        civHeader = findViewById(R.id.civ_header)
        tvAuthorV = findViewById(R.id.tv_author_v)
        rlAuthor = findViewById(R.id.rl_author)
        tvPoemTitle = findViewById(R.id.tv_poem_title)
        tvContent = findViewById(R.id.tv_content)
        tvZhujie = findViewById(R.id.tv_zhujie)
        tvFanyi = findViewById(R.id.tv_fanyi)
        tvShangxi = findViewById(R.id.tv_shangxi)
        tvAsk = findViewById(R.id.tv_ask)
        rlZhujie = findViewById(R.id.rl_zhujie)
        rlFanyi = findViewById(R.id.rl_fanyi)
        rlShangxi = findViewById(R.id.rl_shangxi)
        nsvContent = findViewById(R.id.nsv_poem_content)
        tvPoemContent = findViewById(R.id.tv_poem_content)
        tvPoemZhujie = findViewById(R.id.tv_poem_zhujie)
        tvPoemFanyi = findViewById(R.id.tv_poem_fanyi)
        tvPoemShangxi = findViewById(R.id.tv_poem_shangxi)
        cvBottomBar = findViewById(R.id.cv_bottom_bar)
        contentProgressBar = findViewById(R.id.content_progressbar)
        rlAudioPlay = findViewById(R.id.rl_audio_play)
        btnPlay = findViewById(R.id.btn_play)
        btnPause = findViewById(R.id.btn_pause)
        btnAudio = findViewById(R.id.btn_audio)
        sbBar = findViewById(R.id.sb_bar)
        tvAudioLoadTip = findViewById(R.id.tv_audio_load_tip)
        rlRoot = findViewById(R.id.rl_root)

        tvContent.setOnClickListener(this)
        tvZhujie.setOnClickListener(this)
        tvFanyi.setOnClickListener(this)
        tvShangxi.setOnClickListener(this)
        tvAsk.setOnClickListener(this)
        ivBack.setOnClickListener(this)
        btnAudio.setOnClickListener(this)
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

    /** 原 w()：无朗诵作者时隐藏音频入口。 */
    private fun bindAudioVisibility() {
        val currentPoem = poem
        AppLog.d("PoemDetailActivity1", " author  " + currentPoem?.langsongAuthor)
        rlAudioPlay.visibility =
            if (currentPoem == null || currentPoem.poemDetails == null ||
                StringUtils.isEmpty(currentPoem.poemDetails?.langsongAuthor)
            ) {
                View.GONE
            } else {
                View.VISIBLE
            }
    }

    /** 原 x()：填充标题、作者、头图与正文。 */
    private fun bindPoem() {
        val currentPoem = poem
        if (currentPoem != null) {
            val details = currentPoem.poemDetails
            if (details != null) {
                val nameStr = details.nameStr
                var type = details.type ?: ""
                val title = PoemFormatter.formatTitle(
                    if (StringUtils.isEmpty(nameStr)) "NULL" else nameStr!!
                )
                toolbarLayout.setExpandedTitleColor(
                    ContextCompat.getColor(this, R.color.color_000000)
                )
                toolbarLayout.title = title
                tvPoemTitle.text = title
                tvAuthorV.text = "[" + details.chaodai + "] " + details.author

                if (type == "曲" && (nameStr?.contains("杂剧") == true || nameStr?.contains("戏文") == true)) {
                    type = "文言文"
                    details.type = "文言文"
                }

                BitmapLoader.load(
                    "https://oss.guwendao.net/authorImg300/" + currentPoem.poemAuthor?.pic + ".jpg",
                    onSuccess = { bitmap ->
                        civHeader.setImageBitmap(bitmap)
                        toolbarLayout.setBackgroundColor(dominantColorOf(bitmap))
                    },
                    onFailure = {
                        civHeader.setImageResource(R.mipmap.ic_launcher)
                        BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)?.let {
                            toolbarLayout.setBackgroundColor(dominantColorOf(it))
                        }
                    }
                )

                val content = PoemFormatter.formatContent(details.cont, type)
                if (type == "诗" || type == "词" || type == "曲" || content.length <= 1200) {
                    paginated = false
                    tvPoemContent.setText(content.trimEnd() + "\n")
                    // v232：横排阅读页与海报一致，正文居中
                    tvPoemContent.setTextJustify(false)
                    tvPoemContent.gravity = Gravity.CENTER
                } else {
                    paginated = true
                    splitIntoPages(content)
                    currentPage = 1
                    contentProgressBar.progress = 100 / pageCount
                    tvPoemContent.setText(pageTexts?.get(0))
                    tvPoemContent.setTextJustify(false)
                    tvPoemContent.gravity = Gravity.CENTER
                }
                tvPoemContent.invalidate()
            }
        }
        tvPoemContent.setCustomActionMenuCallBack(this)
        contentProgressBar.max = 100
    }

    /** 原 y()：正文点击翻页、抬手记录 rawX。 */
    private fun bindInteraction() {
        val clickListener = View.OnClickListener { view ->
            if (view.id == R.id.tv_poem_content && paginated) {
                handlePageTurn(pageTouchRawX)
            }
        }
        tvPoemContent.setOnClickListener(clickListener)
        tvPoemZhujie.setOnClickListener(clickListener)
        tvPoemFanyi.setOnClickListener(clickListener)
        tvPoemShangxi.setOnClickListener(clickListener)
        tvPoemContent.setOnTouchListener { _, motionEvent ->
            if (motionEvent.action == MotionEvent.ACTION_UP && paginated) {
                pageTouchRawX = motionEvent.rawX.toInt()
            }
            tvPoemContent.onTouchEvent(motionEvent)
        }
    }

    /** 原 z()：应用阅读字号。 */
    private fun applyTextSize() {
        val size = ReadSettings.textSize.toFloat()
        tvPoemContent.setTextSize(1, size)
        tvPoemFanyi.setTextSize(1, size)
        tvPoemZhujie.setTextSize(1, size)
        tvPoemShangxi.setTextSize(1, size)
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

    /** 原 a(Poem)：加载成功回调（本页数据由 intent 传入，原实现为空）。 */
    override fun showPoem(poem: Poem) {
    }

    /** 原 a(AppBarLayout,int)：折叠偏移回调。 */
    override fun onOffsetChanged(appBarLayout: AppBarLayout, verticalOffset: Int) {
        appBarOffset = verticalOffset
        val factor = (verticalOffset /
            (appBarLayout.measuredHeight - toolbar.measuredHeight)).toFloat() + 1.0f
        AppLog.d("appbar", "verticalOffset $verticalOffset")
        AppLog.d("appbar", "alpha $factor")
        rlAuthor.alpha = factor
        titleCollapsed = factor.toDouble() <= 0.1
        setTabsEnabled(titleCollapsed)
        toolbarLayout.setCollapsedTitleTextColor(
            ContextCompat.getColor(
                this,
                if (titleCollapsed) R.color.color_poem_title else R.color.color_000000
            )
        )
        if (titleCollapsed) {
            if (tvFavorite.visibility != View.VISIBLE) {
                tvFavorite.visibility = View.VISIBLE
            }
            if (paginated && contentProgressBar.visibility != View.VISIBLE) {
                contentProgressBar.visibility = View.VISIBLE
            }
            animateBottomBarByOffset(0, 0)
            return
        }
        if (tvFavorite.visibility != View.GONE) {
            tvFavorite.visibility = View.GONE
        }
        if (paginated && contentProgressBar.visibility != View.GONE) {
            contentProgressBar.visibility = View.GONE
        }
        animateBottomBarByOffset(400, 4000)
    }

    /** 原 a(String,boolean,String)：加载/分享失败回调。 */
    override fun onMessage(message: String, failed: Boolean, action: String?) {
        LoadingUtils.dismiss()
        val tab: Int
        if (action == "fanyi") {
            tvPoemZhujie.text = "好像出问题了哦"
            tvPoemFanyi.text = "好像出问题了哦"
            tab = if (lastSelectedTabId == R.id.tv_zhujie) 1 else 2
        } else if (action != "shangxi") {
            ToastUtils.show(this, message)
            return
        } else {
            tvPoemShangxi.text = "好像出问题了哦"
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

    /** 原 a(boolean,boolean)：收藏/取消收藏结果回调。 */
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

    /** 原 b(String,String)：选字菜单动作（全选/复制/翻译/分享）。 */
    override fun onTextAction(action: String?, text: String?) {
        if (action == null || text == null) {
            return
        }
        if (action == "全选") {
            // 原 um_018 统计点（友盟已退役）
        }
        if (action == "复制") {
            // 原 um_019 统计点（友盟已退役）
        }
        if (action == "翻译") {
            // 原 um_020 统计点（友盟已退役）
            val word = text.replace(" ", "")
            if (StringUtils.isEmpty(word) || word.length > 4) {
                showHanziPopup("没有结果")
            } else {
                val meanings = dbHelper?.queryDictMeanings(word)
                if (meanings == null) {
                    showHanziPopup("没有结果")
                } else {
                    var body = ""
                    for ((key, value) in meanings) {
                        body = body + PoemFormatter.colorizeDict(key, value) + "\n\n\n"
                    }
                    if (!StringUtils.isEmpty(body.replace("\n", ""))) {
                        showHanziPopup(body)
                    }
                }
            }
        }
        if (action == "分享") {
            // 原 um_021 统计点（友盟已退役）；v167 起分享改为生成海报
            PosterEntry.open(this, poem)
        }
    }

    /** 原 onClick(View)。 */
    override fun onClick(view: View) {
        when (view.id) {
            R.id.btn_audio -> {
                // 原 um_012 统计点（友盟已退役）
                btnAudio.visibility = View.GONE
                tvAudioLoadTip.visibility = View.VISIBLE
                val details = poem?.poemDetails
                presenter.downloadAudio(
                    this,
                    "https://song.gushiwen.cn/" + details?.langsongAuthorPY +
                        "/" + details?.id + ".mp3",
                    tvPoemTitle.text.toString()
                )
                return
            }

            R.id.iv_back -> {
                finish()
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
                return
            }

            R.id.tv_favorite -> {
                if (tvFavorite.isActivated) {
                    presenter.removeFavorite(this, buildFavoriteItem())
                } else {
                    // 原 um_011 统计点（友盟已退役）
                    presenter.addFavorite(this, buildFavoriteItem())
                }
                return
            }

            R.id.tv_shangxi -> {
                // 原 um_017 统计点（友盟已退役）
                return
            }

            R.id.tv_ask -> {
                AskEntry.open(this, tvPoemTitle.text.toString(), tvPoemContent.text.toString())
                return
            }

            R.id.tv_zhujie -> {
                // 原 um_014 统计点（友盟已退役）
                lastSelectedTabId = R.id.tv_zhujie
                return
            }

            else -> return
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_poem_detail)
        openDictDatabase()

        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        screenWidth = windowManager.defaultDisplay.width
        screenHeight = windowManager.defaultDisplay.height

        poem = intent.getSerializableExtra("poem") as? Poem
        presenter = OnePoemPresenter(this)

        findViews()
        applyStatusBarInsets()
        bindPoem()
        bindInteraction()
        bindAudioVisibility()
        applyTextSize()
        bindSections()
        animateBottomBarByOffset(400, 4000)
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

    override fun onPause() {
        super.onPause()
        appBar.removeOnOffsetChangedListener(this)
    }

    override fun onResume() {
        super.onResume()
        appBar.addOnOffsetChangedListener(this)
    }

    companion object {
        /** 原 O。 */
        private const val TAG = "PoemDetailActivity"

        /** 新站暂无译文/注解时的底栏占位说明。 */
        private const val FAN_YI_EMPTY = "新站暂未收录本诗的译文与注解。"

        /** 新站暂无赏析时的底栏占位说明。 */
        private const val SHANG_XI_EMPTY = "新站暂未收录本诗的赏析内容。"
    }
}
