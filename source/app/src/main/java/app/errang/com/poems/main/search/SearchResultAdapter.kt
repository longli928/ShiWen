package app.errang.com.poems.main.search

import android.content.Context
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.widget.ImageView
import android.widget.TextView
import app.errang.com.poems.app.list.AbstractListAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.utils.PinyinUtils
import com.ShiWen.R

/**
 * 搜索结果适配器（jadx 蓝本：main/a/e.java）。
 *
 * 三类条目：诗文 / 典籍 / 典籍章节，按 [SearchItem.type] 选择布局。
 */
class SearchResultAdapter(
    context: Context,
    items: List<SearchItem>
) : AbstractListAdapter<SearchItem>(items) {

    private val appContext: Context = context.applicationContext

    init {
        setItemLayout(1, R.layout.item_activity_search_poem)
        setItemLayout(2, R.layout.item_frag_bookslist)
        setItemLayout(3, R.layout.item_activity_search_bookview)
    }

    override fun getItemViewType(position: Int): Int =
        items?.getOrNull(position)?.type ?: 1

    override fun bind(holder: BaseViewHolder, position: Int, item: SearchItem) {
        when (item.type) {
            1 -> bindPoem(holder, position, item)
            2 -> bindBook(holder, position, item)
            3 -> bindBookView(holder, position, item)
        }
    }

    /** 原 case 1：诗文条目。 */
    private fun bindPoem(holder: BaseViewHolder, position: Int, item: SearchItem) {
        val poem = item.poem ?: return
        val header = holder.findView<ImageView>(R.id.iv_poem_author_header)
        val titleView = holder.findView<TextView>(R.id.tv_poem_view_title)
        val authorView = holder.findView<TextView>(R.id.tv_poem_view_author)
        val contentView = holder.findView<TextView>(R.id.tv_poem_view_content)

        titleView.setText(PoemFormatter.formatTitle(poem.nameStr))
        authorView.setText(poem.author ?: "")
        contentView.setText(preview(poem.cont))

        val headerUrl = "https://oss.guwendao.net/authorImg300/" +
            PinyinUtils.convert(poem.author).lowercase() + ".jpg"
        header.tag = headerUrl
        header.setImageResource(R.mipmap.ic_launcher)
        BitmapLoader.load(
            headerUrl,
            onSuccess = { bitmap ->
                if (header.tag == headerUrl) header.setImageBitmap(bitmap)
            },
            onFailure = {
                if (header.tag == headerUrl) header.setImageResource(R.mipmap.ic_launcher)
            }
        )

        holder.clickable(R.id.iv_poem_author_header, ItemClickAction(position))
            .clickable(R.id.rl_poem_view, ItemClickAction(position))
    }

    /** 原 case 2：典籍条目。 */
    private fun bindBook(holder: BaseViewHolder, position: Int, item: SearchItem) {
        val book = item.bookBaseInfo ?: return
        val cover = holder.findView<ImageView>(R.id.iv_book_pic)
        val nameView = holder.findView<TextView>(R.id.tv_book_name)
        val authorView = holder.findView<TextView>(R.id.tv_book_author)
        val contentView = holder.findView<TextView>(R.id.tv_book_content)

        nameView.setText(book.nameStr)
        authorView.setText(book.author)
        contentView.setText(preview(book.cont))

        cover.setImageResource(R.drawable.book_pic_default)
        val pic = book.pic
        if (!pic.isNullOrEmpty()) {
            val url = "https://song.gushiwen.cn/bookPic/$pic.jpg"
            BitmapLoader.load(
                url,
                onSuccess = { bitmap -> cover.setImageBitmap(bitmap) },
                onFailure = { cover.setImageResource(R.drawable.book_pic_default) }
            )
        }
        cover.colorFilter = PorterDuffColorFilter(
            appContext.resources.getColor(R.color.color_26CEAD53), PorterDuff.Mode.SRC_IN
        )

        holder.clickable(R.id.ll_book_item, ItemClickAction(position))
    }

    /** 原 case 3：典籍章节条目。 */
    private fun bindBookView(holder: BaseViewHolder, position: Int, item: SearchItem) {
        val bookView = item.bookView ?: return
        val titleView = holder.findView<TextView>(R.id.tv_book_view_title)
        val authorView = holder.findView<TextView>(R.id.tv_book_view_author)
        val contentView = holder.findView<TextView>(R.id.tv_book_view_content)

        var title = bookView.bookName ?: ""
        if (!bookView.fenlei.isNullOrEmpty()) title = "$title • ${bookView.fenlei}"
        if (!bookView.nameStr.isNullOrEmpty()) title = "$title • ${bookView.nameStr}"
        titleView.setText(title)
        authorView.setText(bookView.author ?: "")
        contentView.setText(preview(bookView.cont))

        holder.clickable(R.id.rl_book_view, ItemClickAction(position))
    }

    /** 原 j.a(cont,"文言文") 后取前两句拼接。 */
    private fun preview(cont: String?): String {
        val sentences = PoemFormatter.formatContent(cont, "文言文").split("。")
        var result = sentences[0] + "。"
        if (sentences.size > 1) result = result + sentences[1] + "。"
        return result.replace("\u3000\u3000", "").replace("\n", "")
    }

    /** 追加一页数据并局部刷新。 */
    fun append(newItems: List<SearchItem>) {
        val current = items ?: emptyList()
        val start = current.size
        items = current + newItems
        notifyItemRangeInserted(start, newItems.size)
    }
}
