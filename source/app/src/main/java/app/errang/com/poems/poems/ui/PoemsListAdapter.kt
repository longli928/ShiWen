package app.errang.com.poems.poems.ui

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.utils.PinyinUtils

/**
 * 「诗文」列表条目适配器（jadx 蓝本：app/errang/com/poems/poems/a/a.java）。
 *
 * 标题 / 作者 / 正文前三句 + 作者头像；点击整行或头像回调列表页。
 */
class PoemsListAdapter(
    itemLayoutId: Int,
    items: List<Poem>
) : BaseRecyclerAdapter<Poem>(itemLayoutId, items) {

    override val trimEdgeSpacing: Boolean get() = true

    override fun createItemViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder =
        super.createItemViewHolder(parent, viewType).also { holder ->
            // 按下状态由两个点击子项传给整行；水纹的起点也要换算到整行坐标。
            val hotspot = View.OnTouchListener { child, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    (child.parent as View).background.setHotspot(child.x + event.x, child.y + event.y)
                }
                false
            }
            holder.findView<View>(R.id.iv_poem_author_header).setOnTouchListener(hotspot)
            holder.findView<View>(R.id.rl_poem).setOnTouchListener(hotspot)
        }

    override fun bind(holder: BaseViewHolder, position: Int, item: Poem) {
        val headerView = holder.findView<ImageView>(R.id.iv_poem_author_header)
        val titleView = holder.findView<TextView>(R.id.tv_poem_title)
        val authorView = holder.findView<TextView>(R.id.tv_poem_author)
        val contentView = holder.findView<TextView>(R.id.tv_poem_content)

        titleView.setText(PoemFormatter.formatTitle(item.nameStr))
        authorView.setText(item.author ?: "")

        val sentences = PoemFormatter.formatContent(item.cont, "文言文").split("。")
        var preview = sentences[0] + "。"
        if (sentences.size > 1) preview = preview + sentences[1] + "。"
        if (sentences.size > 2) preview = preview + sentences[2] + "。"
        contentView.setText(preview.replace("\u3000\u3000", "").replace("\n", ""))

        AppLog.d(TAG, "langsong is: " + item.langsongAuthor)
        val headerUrl = "https://oss.guwendao.net/authorImg300/" +
            PinyinUtils.convert(item.author).lowercase() + ".jpg"
        AppLog.d(TAG, "headerUrl is: $headerUrl")
        headerView.tag = headerUrl
        headerView.setImageResource(R.mipmap.ic_launcher)
        BitmapLoader.load(
            headerUrl,
            onSuccess = { bitmap ->
                item.headerUrl = headerUrl
                if (headerView.tag == headerUrl) headerView.setImageBitmap(bitmap)
            },
            onFailure = {
                item.headerUrl = null
                if (headerView.tag == headerUrl) headerView.setImageResource(R.mipmap.ic_launcher)
            }
        )

        holder.clickable(R.id.iv_poem_author_header, ItemClickAction(position))
            .clickable(R.id.rl_poem, ItemClickAction(position))
    }

    companion object {
        private const val TAG = "PoemsListAdapter"

        /** 原静态字段 e/f：条目类型。 */
        const val TYPE_AUTHOR = 0
        const val TYPE_POEM = 1
    }
}
