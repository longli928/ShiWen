package app.errang.com.poems.books.ui

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import com.ShiWen.R
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.books.model.BookBaseInfo
import app.errang.com.poems.gateway.BookCover
import app.errang.com.poems.poems.text.PoemFormatter

/**
 * 「典籍」列表条目适配器（jadx 蓝本：books/a/b.java）。
 */
class BooksListAdapter(
    itemLayoutId: Int,
    items: List<BookBaseInfo>
) : BaseRecyclerAdapter<BookBaseInfo>(itemLayoutId, items) {

    override val trimEdgeSpacing: Boolean get() = true
    override val edgeTopSpacingDp: Float get() = 9.1f

    override fun createItemViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder =
        super.createItemViewHolder(parent, viewType).also { holder ->
            // 典籍搜索也用这个 XML；只在首页创建条目时换底、收紧行高，不改共享布局。
            (holder.itemView as CardView).apply {
                setCardBackgroundColor(Color.TRANSPARENT)
                cardElevation = 0f
            }
            val density = holder.itemView.resources.displayMetrics.density
            val row = holder.findView<View>(R.id.ll_book_item)
            row.setBackgroundResource(R.drawable.home_row_glass_pressable)
            // v311：上下内边距 22.7dp → 11.35dp，封面 66.9×95.5dp → 56×80dp，正文上间距 13.6dp → 9.1dp。
            val padV = Math.round(11.35f * density)
            row.setPadding(row.paddingLeft, padV, row.paddingRight, padV)
            val cover = holder.findView<ImageView>(R.id.iv_book_pic)
            val coverParams = cover.layoutParams
            coverParams.width = Math.round(56f * density)
            coverParams.height = Math.round(80f * density)
            cover.layoutParams = coverParams
            val preview = holder.findView<TextView>(R.id.tv_book_content)
            val previewParams = preview.layoutParams as ViewGroup.MarginLayoutParams
            previewParams.topMargin = Math.round(9.1f * density)
            preview.layoutParams = previewParams
        }

    override fun bind(holder: BaseViewHolder, position: Int, item: BookBaseInfo) {
        val cover = holder.findView<ImageView>(R.id.iv_book_pic)
        val nameView = holder.findView<TextView>(R.id.tv_book_name)
        val authorView = holder.findView<TextView>(R.id.tv_book_author)
        val contentView = holder.findView<TextView>(R.id.tv_book_content)

        val name = item.nameStr ?: ""
        nameView.setText(name)
        authorView.setText(item.author)

        // v313：四类典籍使用固定介绍；未收录的名称仍按原 cont 预览兜底。
        val intro = BOOK_INTROS[name]
        if (intro != null) {
            contentView.setText(intro)
        } else {
            val sentences = PoemFormatter.formatContent(item.cont, "文言文").split("。")
            var preview = sentences[0] + "。"
            if (sentences.size > 1) preview = preview + sentences[1] + "。"
            contentView.setText(preview.replace("\u3000\u3000", "").replace("\n", ""))
        }
        contentView.maxLines = 2

        // v313：封面改用典籍名占位（原网络封面域名已整域不可达）。
        BookCover.labeled(cover, name)
        holder.clickable(R.id.ll_book_item, ItemClickAction(position))
    }

    private companion object {
        /** 典籍列表固定介绍（诗经 / 楚辞 / 论语 / 四书五经）。 */
        val BOOK_INTROS = mapOf(
            "诗经" to "中国最早的诗歌总集，收西周初年至春秋中叶诗歌三百余篇。",
            "楚辞" to "战国楚地诗歌总集，以屈原作品为主，想象瑰丽，开浪漫主义先河。",
            "论语" to "孔子及其弟子言行录，儒家最重要的经典之一。",
            "四书五经" to "儒家经典合集，四书与五经核心典籍的汇总读本。"
        )
    }
}
