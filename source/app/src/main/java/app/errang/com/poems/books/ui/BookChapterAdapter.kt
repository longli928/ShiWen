package app.errang.com.poems.books.ui

import android.widget.TextView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.books.model.BookView
import app.zengpu.com.utilskit.utils.StringUtils

/**
 * 典籍目录条目适配器（jadx 蓝本：books/a/a.java）。
 */
class BookChapterAdapter(
    itemLayoutId: Int,
    items: List<BookView>
) : BaseRecyclerAdapter<BookView>(itemLayoutId, items) {

    override fun bind(holder: BaseViewHolder, position: Int, item: BookView) {
        val textView = holder.findView<TextView>(R.id.tv_chapter)
        var name = item.nameStr ?: ""
        val fenlei = item.fenlei
        if (!StringUtils.isEmpty(fenlei)) name = "$fenlei • $name"
        textView.setText(name)
        textView.setTextColor(
            context?.resources?.getColor(
                if (item.isSelected) R.color.colorAccent else R.color.color_ffffff
            ) ?: 0
        )
        holder.rootView.setOnClickListener(ItemClickAction(position))
    }
}
