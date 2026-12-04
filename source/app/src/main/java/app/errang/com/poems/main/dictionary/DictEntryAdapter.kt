package app.errang.com.poems.main.dictionary

import android.util.SparseBooleanArray
import android.view.View
import android.widget.TextView
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.data.model.DictEntry
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.widget.textView.ExpandableTextView
import com.ShiWen.R

/**
 * 生字/字典条目适配器（jadx 蓝本：main/a/a.java）。
 *
 * @param favoriteMode true=收藏列表模式（隐藏收藏按钮、正文可长按）；
 *                     false=字典检索模式（显示收藏按钮）。
 */
class DictEntryAdapter(
    itemLayoutId: Int,
    items: List<DictEntry>,
    private val favoriteMode: Boolean = false
) : BaseRecyclerAdapter<DictEntry>(itemLayoutId, items) {

    private val expandStates = SparseBooleanArray()

    /** 收藏列表模式下的正文长按回调。 */
    var onContentLongClick: ((View, Int) -> Boolean)? = null

    override fun bind(holder: BaseViewHolder, position: Int, item: DictEntry) {
        val hanziView = holder.findView<TextView>(R.id.tv_hanzi)
        val pinyinView = holder.findView<TextView>(R.id.tv_hanzi_pinyin)
        val bushouView = holder.findView<TextView>(R.id.tv_hanzi_bushou)
        val contentView = holder.findView<ExpandableTextView>(R.id.tv_content)
        val favoriteView = holder.findView<TextView>(R.id.tv_favorite)

        hanziView.text = item.hanzi
        pinyinView.text = "音节:${item.yinjie ?: ""}"
        bushouView.text = "部首:${item.bushou ?: ""}"
        contentView.setText(PoemFormatter.hanziExplain(item.shiyi), expandStates, position)

        if (favoriteMode) {
            favoriteView.visibility = View.GONE
            contentView.getChildAt(0).setOnLongClickListener { view ->
                onContentLongClick?.invoke(view, position) ?: false
            }
        } else {
            favoriteView.visibility = View.VISIBLE
            favoriteView.isActivated = item.favorited
            holder.clickable(R.id.tv_favorite, ItemClickAction(position))
        }
    }

    /** 原 c(int)：收藏状态变更后局部刷新。 */
    fun notifyItem(position: Int) {
        notifyItemChanged(position)
    }
}
