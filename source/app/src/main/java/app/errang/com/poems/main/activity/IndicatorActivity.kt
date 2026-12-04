package app.errang.com.poems.main.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.PopupWindow
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import com.ShiWen.R
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.poems.text.PoemFormatter
import app.errang.com.poems.widget.JustifyTextView
import app.errang.com.poems.widget.VerticalSlideCoverView
import app.errang.com.poems.main.guide.GuideContent
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.textView.SelectableTextView

/**
 * 阅读引导页（jadx 蓝本：main/activity/IndicatorActivity.java + smali 补全）。
 *
 * 演示《滕王阁序》四区切换（原文/注解/译文/赏析）、左右点击翻页、
 * 底栏折叠动画、选字「翻译」字典弹窗；首启时顶部/底部文案为引导语气。
 */
class IndicatorActivity : BaseActivity(), View.OnClickListener, SelectableTextView.MenuCallback {

    private var tvFavorite: TextView? = null
    private var rlTopbar: RelativeLayout? = null
    private var civHeader: ImageView? = null
    private var tvAuthor: TextView? = null
    private var rlAuthor: RelativeLayout? = null
    private var rlPoemContent: RelativeLayout? = null
    private var tvTitleSmall: TextView? = null
    private var tvTitleBig: TextView? = null
    private var tvContent: TextView? = null
    private var tvZhujie: TextView? = null
    private var tvFanyi: TextView? = null
    private var tvShangxi: TextView? = null
    private var rlZhujie: RelativeLayout? = null
    private var rlFanyi: RelativeLayout? = null
    private var rlShangxi: RelativeLayout? = null
    private var tvPage: TextView? = null
    private var tvPoemContent: SelectableTextView? = null
    private var tvPoemZhujie: JustifyTextView? = null
    private var tvPoemFanyi: JustifyTextView? = null
    private var tvPoemShangxi: JustifyTextView? = null
    private var cvBottomBar: CardView? = null
    private var scvCover: VerticalSlideCoverView? = null
    private var cvIndicator: CardView? = null
    private var tvTopTip: TextView? = null
    private var tvBottomTip: TextView? = null
    private var rlIndicator: RelativeLayout? = null
    private var tvIndicator0: TextView? = null
    private var tvIndicator1: TextView? = null
    private var tvIndicator2: TextView? = null
    private var tvIndicator3: TextView? = null
    private var tvIndicator4: TextView? = null

    private var width800: Int = 0
    private var height1200: Int = 0
    private var pageTotal: Int = 1
    private var pageCurrent: Int = 1
    private var touchX: Int = 0
    private var covering: Boolean = false
    private var animating: Boolean = false
    private var bottomBarHeight: Float = 500f
    private var pages: MutableList<String>? = null

    /** 原 a(View,float,float)：底栏折叠/展开动画（300ms）。 */
    private fun animateFoldTranslation(view: View?, from: Float, to: Float) {
        val delta = to - from
        val goExpand = !covering && delta > 0f
        val goCollapse = covering && delta < 0f
        if (goExpand || goCollapse) {
            animating = true
            val animator = ObjectAnimator.ofFloat(view, "translationY", from, to)
            animator.duration = 300L
            animator.start()
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    covering = !covering
                    animating = false
                }
            })
        }
    }

    /** 原 a(String)：把长文案切成页（>250 字/页，超 500 字另起页）。 */
    private fun splitPages(text: String) {
        val list = mutableListOf<String>()
        pages = list
        val parts = text.split("\n")
        if (parts.size < 3) {
            list.add(text)
        } else {
            var buffer = "\n"
            for (i in parts.indices) {
                AppLog.d(TAG, "sub text : ${parts[i]}")
                if (buffer.length > 250) {
                    val next = buffer + parts[i]
                    if (next.length > 500) {
                        list.add(buffer)
                        buffer = ""
                    }
                }
                buffer += parts[i] + "\n"
                if (i == parts.lastIndex) {
                    list.add(buffer)
                }
            }
        }
        pageTotal = list.size
    }

    /** 原 a(boolean)：底栏各标签启用态。 */
    private fun setBarEnabled(enabled: Boolean) {
        tvContent?.isEnabled = enabled
        tvZhujie?.isEnabled = enabled
        tvFanyi?.isEnabled = enabled
        tvShangxi?.isEnabled = enabled
        tvFavorite?.isEnabled = enabled
    }

    /** 原 b(String)：选字翻译弹窗（dialog_hanzi_fanyi）。 */
    private fun showDictPopup(content: String) {
        val inflated = layoutInflater.inflate(R.layout.dialog_hanzi_fanyi, null, false)
        inflated.isFocusable = true
        inflated.isFocusableInTouchMode = true
        val textView = inflated.findViewById<SelectableTextView>(R.id.tv_content)!!
        textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, xdp(50).toFloat())
        textView.setLineSpacing(1f, 1f)
        textView.setText(content)
        if (content.contains("没有结果")) {
            textView.setTextJustify(false)
            textView.gravity = android.view.Gravity.CENTER
        }
        val popup = PopupWindow(inflated, width800 / 2, height1200 / 2, true)
        popup.isFocusable = true
        popup.isOutsideTouchable = false
        popup.setBackgroundDrawable(ColorDrawable(0))
        popup.showAsDropDown(
            rlTopbar, xdp(50), -xdp(200), 53
        )
    }

    /** v284：xN / yN 刻度已换绝对 dp，这里按同一口径取像素。 */
    private fun xdp(value: Int): Int = (value * 0.4549f * resources.displayMetrics.density).toInt()
    private fun ydp(value: Int): Int = (value * 0.4250f * resources.displayMetrics.density).toInt()

    /** 原 d(int)：左右点击翻页（右 2/3 下一页，左 1/3 上一页）。 */
    private fun flipPage(touchXPos: Int) {
        AppLog.d(TAG, "touchPosition : $touchXPos")
        if (touchXPos >= width800 * 2 / 3) {
            if (pageCurrent == pageTotal) {
                ToastUtils.show(this, "已是最后一页")
            } else {
                pageCurrent++
                tvPoemContent?.setText(pages!![pageCurrent - 1])
                tvPage?.text = "•$pageCurrent/$pageTotal•"
            }
        }
        if (touchXPos <= width800 / 3) {
            if (pageCurrent == 1) {
                ToastUtils.show(this, "已是第一页")
            } else {
                pageCurrent--
                tvPoemContent?.setText(pages!![pageCurrent - 1])
                tvPage?.text = "•$pageCurrent/$pageTotal•"
            }
        }
    }

    /** 原 e(int)：0 原文 / 1 注解 / 2 译文 / 3 赏析。 */
    private fun switchTab(index: Int) {
        tvContent?.isSelected = index == 0
        tvZhujie?.isSelected = index == 1
        tvFanyi?.isSelected = index == 2
        tvShangxi?.isSelected = index == 3
        val selected = resources.getColor(R.color.colorAccent)
        val normal = resources.getColor(R.color.color_poem_content)
        tvContent?.setTextColor(if (index == 0) selected else normal)
        tvZhujie?.setTextColor(if (index == 1) selected else normal)
        tvFanyi?.setTextColor(if (index == 2) selected else normal)
        tvShangxi?.setTextColor(if (index == 3) selected else normal)
        tvPoemContent?.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvPoemZhujie?.visibility = if (index == 1) View.VISIBLE else View.GONE
        tvPoemFanyi?.visibility = if (index == 2) View.VISIBLE else View.GONE
        tvPoemShangxi?.visibility = if (index == 3) View.VISIBLE else View.GONE
        tvIndicator2?.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvIndicator3?.visibility = if (index == 0) View.VISIBLE else View.GONE
        tvPage?.visibility = if (index != 0) View.GONE else View.VISIBLE
        val titleBase = tvTitleBig?.text?.toString() ?: ""
        tvTitleSmall?.text = when (index) {
            1 -> "$titleBase 注解"
            2 -> "$titleBase 译文"
            3 -> "$titleBase 赏析"
            else -> titleBase
        }
    }

    /** 原 n()：绑视图与示例数据。 */
    private fun bindViews() {
        tvFavorite = findViewById(R.id.tv_favorite)
        rlTopbar = findViewById(R.id.rl_topbar)
        civHeader = findViewById(R.id.civ_header)
        tvAuthor = findViewById(R.id.tv_author_v)
        rlAuthor = findViewById(R.id.rl_author)
        rlPoemContent = findViewById(R.id.rl_poem_content)
        tvTitleSmall = findViewById(R.id.tv_poem_title_small)
        tvTitleBig = findViewById(R.id.tv_poem_title_big)
        tvContent = findViewById(R.id.tv_content)
        tvZhujie = findViewById(R.id.tv_zhujie)
        tvFanyi = findViewById(R.id.tv_fanyi)
        tvShangxi = findViewById(R.id.tv_shangxi)
        rlZhujie = findViewById(R.id.rl_zhujie)
        rlFanyi = findViewById(R.id.rl_fanyi)
        rlShangxi = findViewById(R.id.rl_shangxi)
        tvPage = findViewById(R.id.tv_poem_page)
        tvPoemContent = findViewById(R.id.tv_poem_content)
        tvPoemZhujie = findViewById(R.id.tv_poem_zhujie)
        tvPoemFanyi = findViewById(R.id.tv_poem_fanyi)
        tvPoemShangxi = findViewById(R.id.tv_poem_shangxi)
        cvBottomBar = findViewById(R.id.cv_bottom_bar)
        scvCover = findViewById(R.id.scv_cover)
        cvIndicator = findViewById(R.id.cv_indicator)
        tvTopTip = findViewById(R.id.tv_top_tip)
        tvBottomTip = findViewById(R.id.tv_bottom_tip)
        rlIndicator = findViewById(R.id.rl_indicator)
        tvIndicator0 = findViewById(R.id.tv_indicator_0)
        tvIndicator1 = findViewById(R.id.tv_indicator_1)
        tvIndicator2 = findViewById(R.id.tv_indicator_2)
        tvIndicator3 = findViewById(R.id.tv_indicator_3)
        tvIndicator4 = findViewById(R.id.tv_indicator_4)

        tvContent?.setOnClickListener(this)
        tvZhujie?.setOnClickListener(this)
        tvFanyi?.setOnClickListener(this)
        tvShangxi?.setOnClickListener(this)
        tvFavorite?.setOnClickListener(this)
        tvBottomTip?.setOnClickListener(this)
        legacyCardRadius(cvIndicator!!)
        legacyCardRadius(cvBottomBar!!)
        tvTopTip?.setPadding(0, SystemBarHelper.getStatusBarHeight(this), 0, 0)
        if (AppSettings.isFirstIn) {
            tvTopTip?.text = "在开始之前，您可能需要一些引导，\n以获得更好的阅读体验。"
            tvBottomTip?.text = "点击这里开启古诗文之旅"
        } else {
            tvTopTip?.text = "这是一份阅读引导，\n可以使您获得更好的阅读体验。"
            tvBottomTip?.text = "点击这里关闭"
        }
        width800 = xdp(800)
        height1200 = ydp(1200)
        tvTitleSmall?.text = PoemFormatter.formatTitle("滕王阁序")
        tvTitleBig?.text = PoemFormatter.formatTitle("滕王阁序")
        tvAuthor?.text = "[唐代] 王勃"
        BitmapLoader.load(
            "https://oss.guwendao.net/authorImg300/wangbo.jpg",
            onSuccess = { bitmap -> civHeader?.setImageBitmap(bitmap) }
        )
        splitPages(PoemFormatter.formatContent(GuideContent.ORIGINAL, "文言文"))
        pageCurrent = 1
        tvPoemContent?.setText("\n" + pages!![0])
        tvPoemZhujie?.text = "\n" + PoemFormatter.formatContent(GuideContent.ANNOTATION, "文言文")
        tvPoemFanyi?.text = "\n" + PoemFormatter.formatContent(GuideContent.TRANSLATION, "文言文")
        tvPoemShangxi?.text = "\n" + PoemFormatter.formatContent(GuideContent.APPRECIATION, "文言文")
        tvPage?.text = "•1/$pageTotal•"
        tvFavorite?.isActivated = false
        switchTab(0)
        tvPoemContent?.setCustomActionMenuCallBack(this)
        scvCover?.setOnOffsetChangedListener(VerticalSlideCoverView.OnOffsetChangedListener { factor -> onOffsetChanged(factor) })
        bindClickTargets()
        animateIntro()
    }

    /** 原 o()：正文/四区的点击切换与触摸翻页。 */
    private fun bindClickTargets() {
        val toggle = View.OnClickListener { v ->
            if (v.id == R.id.tv_poem_content) {
                flipPage(touchX)
                if (pageCurrent > pageTotal / 3 && pageCurrent < pageTotal * 2 / 3 && covering) {
                    showReadingArea()
                } else if (!covering) {
                    hideReadingArea()
                }
            } else if (covering) {
                showReadingArea()
            } else {
                hideReadingArea()
            }
        }
        tvPoemContent?.setOnClickListener(toggle)
        tvPoemZhujie?.setOnClickListener(toggle)
        tvPoemFanyi?.setOnClickListener(toggle)
        tvPoemShangxi?.setOnClickListener(toggle)
        tvPoemContent?.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                touchX = event.x.toInt()
            }
            tvPoemContent?.onTouchEvent(event) ?: false
        }
    }

    /** 原 $1 后半：展开阅读区（显示底栏/收藏/指示）。 */
    private fun showReadingArea() {
        animateFoldTranslation(cvBottomBar, 0f, bottomBarHeight)
        tvIndicator0?.visibility = View.VISIBLE
        tvIndicator1?.visibility = View.VISIBLE
        tvIndicator2?.visibility = View.VISIBLE
    }

    private fun hideReadingArea() {
        animateFoldTranslation(cvBottomBar, bottomBarHeight, 0f)
        tvIndicator0?.visibility = View.GONE
        tvIndicator1?.visibility = View.GONE
        tvIndicator2?.visibility = View.GONE
    }

    /** 原 w()：进场淡入动画（顶提示 → 卡片 → 底提示闪烁）。 */
    private fun animateIntro() {
        val topTip = ObjectAnimator.ofFloat(tvTopTip, "alpha", 0f, 1f).apply {
            duration = 1000L
            startDelay = 333L
        }
        val card = ObjectAnimator.ofFloat(cvIndicator, "alpha", 0f, 1f).apply {
            duration = 1000L
        }
        val bottomTip = ObjectAnimator.ofFloat(tvBottomTip, "alpha", 0.1f, 1f).apply {
            duration = 1500L
            repeatMode = android.animation.ValueAnimator.RESTART
            repeatCount = android.animation.ValueAnimator.INFINITE
            startDelay = 2000L
        }
        topTip.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(animation: Animator) {
                tvTopTip?.visibility = View.VISIBLE
            }
        })
        card.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                cvIndicator?.visibility = View.VISIBLE
            }

            override fun onAnimationStart(animation: Animator) {
                tvBottomTip?.visibility = View.VISIBLE
                tvBottomTip?.alpha = 1f
            }
        })
        AnimatorSet().apply {
            playSequentially(topTip, card, bottomTip)
            start()
        }
    }

    /** 原 a(float)：封面滑动偏移 → 作者/正文两层交叉透明 + 底栏启用。 */
    fun onOffsetChanged(factor: Float) {
        AppLog.d(TAG, "offsetFactor： $factor")
        rlAuthor?.alpha = factor
        rlPoemContent?.alpha = 1f - factor
        setBarEnabled(factor <= 0.1f)
    }

    override fun onClick(v: View) {
        when (v.id) {
            R.id.tv_content -> switchTab(0)
            R.id.tv_zhujie -> switchTab(1)
            R.id.tv_fanyi -> switchTab(2)
            R.id.tv_shangxi -> switchTab(3)
            R.id.tv_favorite -> v.isActivated = !v.isActivated
            R.id.tv_bottom_tip -> {
                if (AppSettings.isFirstIn) {
                    MainActivity.start(this)
                }
                finish()
            }
        }
    }

    /** 原 b(String,String)：选字菜单「翻译」（字典查 ghydict，≤4 字）。 */
    override fun onAction(action: String, selected: String) {
        if (action == "翻译") {
            val key = selected.replace(" ", "")
            if (StringUtils.isEmpty(key) || key.length > 4) {
                showDictPopup("没有结果")
                return
            }
            val meanings = dbHelper?.queryDictMeanings(key)
            if (meanings.isNullOrEmpty()) {
                showDictPopup("没有结果")
                return
            }
            var out = ""
            for ((k, v) in meanings) {
                out += PoemFormatter.colorizeDict(k, v) + "\n\n\n"
            }
            out = out.replace("\n", "")
            if (StringUtils.isEmpty(out)) {
                showDictPopup("没有结果")
            } else {
                showDictPopup(out)
            }
        }
    }

    override fun onBackPressed() {
        if (!AppSettings.isFirstIn) {
            super.onBackPressed()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_indicator)
        openDictDatabase()
        bindViews()
    }

    override fun onDestroy() {
        closeDatabase()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "IndicatorActivity"

        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, IndicatorActivity::class.java))
        }
    }
}
