package app.errang.com.poems.poems.ui

import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.ShiWen.R
import app.errang.com.poems.core.event.AppBarOffsetEvent
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.ReadSettingsChangedEvent
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.gateway.PosterEntry
import app.errang.com.poems.poems.activity.PoemDetailVerticalActivity
import app.errang.com.poems.poems.activity.PoemdetailHorienActivity
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.presenter.OnePoemPresenter
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import app.errang.com.poems.widget.RefreshAndLoadNestedScrollView
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase

/**
 * 首页「一首」（jadx 蓝本：app/errang/com/poems/poems/b/a.java）。
 */
class OnePoemFragment : BasePoemFragment(),
    OnePoemPresenter.View, RefreshAndLoadViewBase.OnRefreshListener {

    private var presenter: OnePoemPresenter? = null
    private var currentPoem: Poem? = null
    private var refreshView: RefreshAndLoadNestedScrollView? = null
    private var scrollView: NestedScrollView? = null
    private var titleView: TextView? = null
    private var authorView: TextView? = null
    private var contentView: SelectableTextView? = null

    private val appBarHandler: (AppBarOffsetEvent) -> Unit = { event ->
        if (refreshView?.isRefreshing() != true) {
            refreshView?.setCanRefresh(event.offset == 0)
        }
    }

    private val readSettingsHandler: (ReadSettingsChangedEvent) -> Unit = {
        applyTypography()
    }

    override fun layoutId(): Int = R.layout.frag_poems_onepoem

    override fun initView() {
        val view = view ?: return
        val activity = activity ?: return
        titleView = view.findViewById(R.id.tv_poem_view_title)
        authorView = view.findViewById(R.id.tv_poem_view_author)
        contentView = view.findViewById(R.id.tv_poem_view_content)

        contentView?.setCustomActionMenuCallBack(this)
        applyTypography()

        scrollView = view.findViewById(R.id.nsv_poem_content)
        scrollView?.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        scrollView?.isFocusable = true
        scrollView?.isFocusableInTouchMode = true
        scrollView?.setOnTouchListener { v, _ ->
            v.requestFocusFromTouch()
            false
        }

        refreshView = view.findViewById(R.id.rlnsv_list)
        refreshView?.setOnRefreshListener(this)
        refreshView?.setCanLoad(false)

        presenter = OnePoemPresenter(this)
        refreshView?.startRefresh()

        EventHub.register(AppBarOffsetEvent::class.java, appBarHandler)
        EventHub.register(ReadSettingsChangedEvent::class.java, readSettingsHandler)

        contentView?.setOnClickListener {
            val poem = currentPoem ?: return@setOnClickListener
            val authorV = authorView ?: return@setOnClickListener
            val titleV = titleView ?: return@setOnClickListener
            // 原 um_006 统计点（友盟退役）
            val shared = arrayOf<Pair<View, String>>(
                authorV to activity.getString(R.string.transition_string_author_name),
                titleV to activity.getString(R.string.transition_string_poem_name)
            )
            if (ReadSettings.isVertical) {
                PoemDetailVerticalActivity.start(activity as AppCompatActivity, poem, shared)
            } else {
                PoemdetailHorienActivity.start(activity as AppCompatActivity, poem, shared)
            }
        }
    }

    /**
     * v272：一首页排版独立于阅读设置。正文 25sp、作者 22sp、诗词名 32sp；
     * 标题-作者间距 26.25sp（37.5sp 再缩 30%），作者-正文间距 48sp（1.5×标题号）。
     */
    private fun applyTypography() {
        titleView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SP)
        titleView?.letterSpacing = 0.1f
        authorView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, AUTHOR_SP)
        authorView?.letterSpacing = 0.05f
        contentView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_SP)
        contentView?.letterSpacing = 0.05f

        val dm = resources.displayMetrics
        setTopMargin(authorView, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TITLE_AUTHOR_GAP_SP, dm).toInt())
        setTopMargin(contentView, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, AUTHOR_BODY_GAP_SP, dm).toInt())
    }

    private fun setTopMargin(view: View?, margin: Int) {
        val lp = view?.layoutParams as? RelativeLayout.LayoutParams ?: return
        lp.topMargin = margin
        view.layoutParams = lp
    }

    override fun showPoem(poem: Poem) {
        currentPoem = poem
        val details = poem.poemDetails
        val title = titleView
        val author = authorView
        val content = contentView
        if (details != null && title != null && author != null && content != null) {
            if (StringUtils.isEmpty(details.cont)) {
                title.setText("黄鹤楼")
                author.setText("[唐代]崔颢")
                content.setText(PoemFormatter.formatContent(
                    "昔人已乘黄鹤去，此地空余黄鹤楼。黄鹤一去不复返，白云千载空悠悠。" +
                        "晴川历历汉阳树，芳草萋萋鹦鹉洲。日暮乡关何处是？烟波江上使人愁。",
                    "诗"
                ))
                content.setCustomActionMenuCallBack(null)
            } else {
                val nameStr = details.nameStr ?: ""
                var type = details.type ?: ""
                title.setText(PoemFormatter.formatTitle(nameStr))
                author.setText("[" + details.chaodai + "] " + details.author)
                if (type == "曲" && (nameStr.contains("杂剧") || nameStr.contains("戏文"))) {
                    type = "文言文"
                }
                content.setText(PoemFormatter.formatContent(details.cont, type))
                content.setCustomActionMenuCallBack(this)
            }
        }
        refreshView?.endRefresh()
    }

    override fun onMessage(message: String, failed: Boolean, action: String?) {
        if (failed) {
            refreshView?.showFailedHint()
        } else {
            LoadingUtils.dismiss()
        }
        ToastUtils.show(requireContext(), message)
    }

    override fun onAudioProgress(success: Boolean, progress: Int, path: String?) = Unit

    override fun onFavoriteResult(success: Boolean, exists: Boolean) = Unit

    override fun onAction(action: String, selected: String) {
        if (action == "翻译") {
            val word = selected.replace(" ", "")
            val meanings = if (StringUtils.isEmpty(word) || word.length > 4) {
                null
            } else {
                dictDb?.queryDictMeanings(word)
            }
            if (meanings == null) {
                contentView?.let { showTranslatePopup("没有结果", it) }
            } else {
                val builder = StringBuilder()
                for ((key, value) in meanings) {
                    builder.append(PoemFormatter.colorizeDict(key, value)).append("\n\n\n")
                }
                val result = builder.toString()
                if (!StringUtils.isEmpty(result.replace("\n", ""))) {
                    contentView?.let { showTranslatePopup(result, it) }
                }
            }
        }
        if (action == "分享") {
            // v167 起分享改为生成海报
            val activity = activity ?: return
            PosterEntry.open(activity, currentPoem)
        }
    }

    /** 原 c()：下拉刷新（延迟 200ms，等 AppBar 状态稳定）。 */
    override fun onRefresh() {
        refreshView?.postDelayed({
            presenter?.loadPoem(
                requireContext(), "0", OnePoemPresenter.TYPE_POEM, ponDb
            )
        }, 200L)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        openDictDb()
        openPonDb()
    }

    override fun onDestroy() {
        EventHub.unregister(AppBarOffsetEvent::class.java, appBarHandler)
        EventHub.unregister(ReadSettingsChangedEvent::class.java, readSettingsHandler)
        closeDbs()
        super.onDestroy()
    }

    companion object {
        private const val BODY_SP = 25f
        private const val AUTHOR_SP = 22f
        private const val TITLE_SP = 32f
        private const val TITLE_AUTHOR_GAP_SP = 26.25f
        private const val AUTHOR_BODY_GAP_SP = 48f

        @JvmStatic
        fun newInstance(bundle: Bundle): OnePoemFragment {
            bundle.putString("fragment_tag", "OnePoemFragment")
            val fragment = OnePoemFragment()
            fragment.arguments = bundle
            return fragment
        }
    }
}
