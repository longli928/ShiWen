package app.errang.com.poems.main.favorite

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.main.activity.FavoriteActivity
import com.ShiWen.R

/**
 * 本地收藏 tab（网关 FavoriteEntry/LocalFavoriteFragment 的正常 Fragment 重写）。
 *
 * 数据为 Favorite 表 type=3；支持打开 ai:/cp: 详情、长按按 type_id_str 删除、
 * 底部灰字提示暂不支持同步云端。
 */
class LocalFavoriteFragment : Fragment() {

    private var listView: ListView? = null
    private var emptyView: TextView? = null
    private var localAdapter: LocalAdapter? = null
    private var font: Typeface = Typeface.SERIF

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val context = requireContext()
        font = FavoriteSupport.appFont(context)
        val root = FrameLayout(context)
        val list = ListView(context)
        list.id = R.id.rv_list
        // v315：条目改用诗文列表玻璃行；ListView 不吃条目外边距，用列表内边距与分隔线补间距。
        val density = resources.displayMetrics.density
        val side = (7.3f * density).toInt()
        list.setPadding(side, side, side, side)
        list.divider = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        list.dividerHeight = (4.5f * density).toInt()
        list.selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        root.addView(
            list,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        listView = list

        val empty = TextView(context)
        empty.id = R.id.tv_empty
        empty.text = "空空如也"
        empty.gravity = Gravity.CENTER
        empty.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            // v284：原 dimen x50（xN×0.4549dp）的直接换算
            50 * 0.4549f * resources.displayMetrics.density
        )
        empty.setTextColor(ContextCompat.getColor(context, R.color.color_poem_title))
        empty.typeface = font
        empty.visibility = View.GONE
        root.addView(
            empty,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        emptyView = empty

        val note = TextView(context)
        note.text = "暂不支持同步到云端"
        note.setTextSize(TypedValue.COMPLEX_UNIT_PX, 13f * resources.displayMetrics.density)
        note.setTextColor(Color.parseColor("#A5A5A5"))
        note.typeface = font
        note.gravity = Gravity.CENTER
        val noteParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        noteParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        noteParams.bottomMargin = (12f * resources.displayMetrics.density).toInt()
        root.addView(note, noteParams)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        font = FavoriteSupport.appFont(requireContext())
        val adapter = LocalAdapter()
        localAdapter = adapter
        listView?.adapter = adapter
        listView?.setOnItemClickListener { _, _, position, _ ->
            val item = adapter.getItem(position)
            FavoriteSupport.openLocalPoem(requireContext(), item.typeIdStr)
        }
        listView?.setOnItemLongClickListener { _, _, position, _ ->
            confirmDelete(adapter.getItem(position))
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    fun hasItems(): Boolean = (localAdapter?.count ?: 0) > 0

    fun refresh() {
        val host = activity ?: return
        Thread({
            val rows = FavoriteSupport.queryLocalPoems(host.applicationContext)
            host.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                localAdapter?.replace(rows)
                updateEmptyState()
                (activity as? FavoriteActivity)?.refreshMenuState()
            }
        }, "favorite-local-load").start()
    }

    private fun updateEmptyState() {
        val empty = (localAdapter?.count ?: 0) == 0
        emptyView?.visibility = if (empty) View.VISIBLE else View.GONE
        listView?.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun confirmDelete(item: FavoriteItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("删除此条收藏")
            .setPositiveButton("意已决") { _, _ -> delete(item) }
            .setNegativeButton("三思之", null)
            .show()
    }

    private fun delete(item: FavoriteItem) {
        val host = activity ?: return
        Thread({
            FavoriteSupport.deleteLocalPoems(host.applicationContext, item.typeIdStr)
            host.runOnUiThread { refresh() }
        }, "favorite-local-delete").start()
    }

    /** 原网关内 ListView 适配器（v315 起与诗文列表共用条目布局）。 */
    private inner class LocalAdapter : BaseAdapter() {

        private val rows = ArrayList<FavoriteItem>()

        fun replace(data: List<FavoriteItem>) {
            rows.clear()
            rows.addAll(data)
            notifyDataSetChanged()
        }

        override fun getCount(): Int = rows.size

        override fun getItem(position: Int): FavoriteItem = rows[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(parent?.context ?: requireContext())
                .inflate(R.layout.item_frag_poemslist, parent, false)
            val item = rows[position]

            val title = view.findViewById<TextView>(R.id.tv_poem_title)
            title.text = item.name
            title.typeface = font

            val author = view.findViewById<TextView>(R.id.tv_poem_author)
            author.text = item.author?.takeIf { it.isNotEmpty() } ?: "佚名"
            author.typeface = font

            val content = view.findViewById<TextView>(R.id.tv_poem_content)
            content.text = FavoriteSupport.preview(item.cont)
            content.typeface = font

            val header = view.findViewById<ImageView>(R.id.iv_poem_author_header)
            FavoriteSupport.bindAuthorHeader(header, item.author)
            return view
        }
    }
}
