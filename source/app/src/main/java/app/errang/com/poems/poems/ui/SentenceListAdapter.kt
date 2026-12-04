package app.errang.com.poems.poems.ui

import android.widget.TextView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.poems.model.Sentence
import app.errang.com.poems.poems.text.PoemFormatter

/**
 * 「章句」列表条目适配器（jadx 蓝本：app/errang/com/poems/poems/a/b.java）。
 *
 * 正文 + 出处；点击入口整行回调。
 */
class SentenceListAdapter(
    itemLayoutId: Int,
    items: List<Sentence>
) : BaseRecyclerAdapter<Sentence>(itemLayoutId, items) {

    override val trimEdgeSpacing: Boolean get() = true

    override fun bind(holder: BaseViewHolder, position: Int, item: Sentence) {
        val contentView = holder.findView<TextView>(R.id.tv_sentence_content)
        val authorView = holder.findView<TextView>(R.id.tv_sentence_author)
        val titleView = holder.findView<TextView>(R.id.tv_sentence_title)

        contentView.setText(PoemFormatter.stripHtml(item.nameStr ?: ""))
        authorView.setText(item.author ?: "")
        titleView.setText(" " + (item.shiName ?: ""))

        holder.clickable(R.id.rl_sentence, ItemClickAction(position))
    }
}
