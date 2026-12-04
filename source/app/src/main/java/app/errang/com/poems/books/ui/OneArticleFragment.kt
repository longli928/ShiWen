package app.errang.com.poems.books.ui

import android.os.Bundle
import android.view.View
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
import app.errang.com.poems.poems.ui.BasePoemFragment
import app.errang.com.poems.widget.RefreshAndLoadNestedScrollView
import app.zengpu.com.utilskit.utils.StringUtils
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase
import app.zengpu.com.utilskit.widget.textView.SelectableTextView

/**
 * 首页「一文」页（jadx 蓝本：books/b/c.java）。
 *
 * 从 pon.db 的 oneArticle 表随机取一篇古文，正文可长按翻译 / 分享 / 点击进详情。
 */
class OneArticleFragment : BasePoemFragment(),
    OnePoemPresenter.View,
    RefreshAndLoadViewBase.OnRefreshListener {

    private var presenter: OnePoemPresenter? = null
    private var poem: Poem? = null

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

    private val textSizeHandler: (ReadSettingsChangedEvent) -> Unit = {
        contentView?.setTextSize(1, ReadSettings.textSize.toFloat())
    }

    override fun layoutId(): Int = R.layout.frag_books_onearticle

    override fun initView() {
        val view = view ?: return
        val activity = activity ?: return

        openDictDb()
        openPonDb()

        titleView = view.findViewById(R.id.tv_book_view_title)
        authorView = view.findViewById(R.id.tv_book_view_author)
        contentView = view.findViewById(R.id.tv_book_view_content)
        contentView?.setCustomActionMenuCallBack(this)
        contentView?.setTextSize(1, ReadSettings.textSize.toFloat())

        scrollView = view.findViewById(R.id.nsv_book_content)
        scrollView?.descendantFocusability = ViewGroupFocusAfterDescendants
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
        EventHub.register(ReadSettingsChangedEvent::class.java, textSizeHandler)

        contentView?.setOnClickListener {
            val current = poem ?: return@setOnClickListener
            val host = activity as? AppCompatActivity ?: return@setOnClickListener
            jumpToDetail(host, current)
        }
    }

    private fun jumpToDetail(activity: AppCompatActivity, poem: Poem) {
        val title = titleView ?: return
        val author = authorView ?: return
        val shared = arrayOf<Pair<View, String>>(
            author to activity.getString(R.string.transition_string_author_name),
            title to activity.getString(R.string.transition_string_poem_name)
        )
        if (ReadSettings.isVertical) {
            PoemDetailVerticalActivity.start(activity, poem, shared)
        } else {
            PoemdetailHorienActivity.start(activity, poem, shared)
        }
    }

    override fun showPoem(poem: Poem) {
        this.poem = poem
        val details = poem.poemDetails
        if (details != null) {
            titleView?.setText(details.nameStr ?: "")
            authorView?.setText("[${details.chaodai ?: ""}] ${details.author ?: ""}")
            val text = PoemFormatter.formatContent(details.cont, details.type)
            contentView?.setText(text)
            contentView?.let { pageType = it.lineCount }
        } else {
            contentView?.setText("好像出问题了哦")
        }
        refreshView?.endRefresh()
    }

    override fun onMessage(message: String, failed: Boolean, action: String?) {
        if (failed) refreshView?.showFailedHint() else LoadingUtils.dismiss()
        val context = activity ?: return
        ToastUtils.show(context, message)
    }

    override fun onAudioProgress(success: Boolean, progress: Int, path: String?) = Unit

    override fun onFavoriteResult(success: Boolean, exists: Boolean) = Unit

    override fun onAction(action: String, selected: String) {
        when (action) {
            "翻译" -> translate(selected)
            "分享" -> {
                // v167 起分享改为生成海报
                val activity = activity ?: return
                PosterEntry.open(activity, poem)
            }
        }
    }

    private fun translate(selected: String) {
        val anchor = contentView ?: return
        val key = selected.replace(" ", "")
        val meanings: Map<String, String>? = dictDb?.queryDictMeanings(key)
        if (StringUtils.isEmpty(key) || key.length > 4 || meanings == null) {
            showTranslatePopup("没有结果", anchor)
            return
        }
        var result = ""
        for (entry in meanings.entries) {
            result = (result + PoemFormatter.colorizeDict(entry.key, entry.value)) + "\n\n\n"
        }
        if (!StringUtils.isEmpty(result.replace("\n", ""))) {
            showTranslatePopup(result, anchor)
        }
    }

    override fun onRefresh() {
        refreshView?.postDelayed({
            val context = activity ?: return@postDelayed
            presenter?.loadPoem(context, "0", OnePoemPresenter.TYPE_ARTICLE, ponDb)
        }, 200L)
    }

    override fun onDestroy() {
        EventHub.unregister(AppBarOffsetEvent::class.java, appBarHandler)
        EventHub.unregister(ReadSettingsChangedEvent::class.java, textSizeHandler)
        closeDbs()
        super.onDestroy()
    }

    companion object {
        /** View.DESCENDANT_FOCUSABILITY 原值（避免直接引用隐藏常量）。 */
        private const val ViewGroupFocusAfterDescendants = 0x00020000

        /** 原静态 c(Bundle)。 */
        @JvmStatic
        fun newInstance(args: Bundle?): OneArticleFragment = OneArticleFragment().apply {
            arguments = args ?: Bundle()
        }
    }
}
