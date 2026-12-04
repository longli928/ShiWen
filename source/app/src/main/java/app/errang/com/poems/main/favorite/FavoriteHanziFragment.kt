package app.errang.com.poems.main.favorite

import android.graphics.Typeface
import android.os.Bundle
import android.util.SparseBooleanArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.DictEntry
import app.errang.com.poems.main.activity.FavoriteActivity
import app.errang.com.poems.poems.text.PoemFormatter
import app.zengpu.com.utilskit.widget.textView.ExpandableTextView
import com.ShiWen.R

/**
 * 收藏的文字 tab（jadx 蓝本：main/c/b.java + main/a/b.java）。
 *
 * 大字 + 音节/部首 + ExpandableTextView 释义（圈码前补换行后展示），长按删除。
 */
class FavoriteHanziFragment : Fragment() {

    private var emptyView: TextView? = null
    private var recyclerView: RecyclerView? = null
    private var hanziAdapter: HanziAdapter? = null
    private var font: Typeface = Typeface.SERIF

    /** 展开状态跨刷新保留（与原 b/p/q 字段语义一致）。 */
    private val expandedStates = SparseBooleanArray()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.frag_favorite_hanzi, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        font = FavoriteSupport.appFont(requireContext())
        emptyView = view.findViewById(R.id.tv_empty)
        recyclerView = view.findViewById(R.id.rv_list)
        recyclerView?.layoutManager = LinearLayoutManager(requireContext())
        val adapter = HanziAdapter()
        hanziAdapter = adapter
        recyclerView?.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    fun hasItems(): Boolean = (hanziAdapter?.itemCount ?: 0) > 0

    fun refresh() {
        val host = activity ?: return
        Thread({
            val rows = FavoriteRepository(host.applicationContext).listDictChars()
            host.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                hanziAdapter?.replace(rows)
                updateEmptyState()
                (activity as? FavoriteActivity)?.refreshMenuState()
            }
        }, "favorite-hanzi-load").start()
    }

    private fun updateEmptyState() {
        val empty = (hanziAdapter?.itemCount ?: 0) == 0
        emptyView?.visibility = if (empty) View.VISIBLE else View.GONE
        recyclerView?.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun confirmDelete(entry: DictEntry) {
        AlertDialog.Builder(requireContext())
            .setTitle("删除此条收藏")
            .setPositiveButton("意已决") { _, _ -> delete(entry) }
            .setNegativeButton("三思之", null)
            .show()
    }

    private fun delete(entry: DictEntry) {
        val host = activity ?: return
        Thread({
            FavoriteRepository(host.applicationContext).deleteDictChar(entry)
            host.runOnUiThread { refresh() }
        }, "favorite-hanzi-delete").start()
    }

    /** 原 main/a/b.java 的生字条目适配器；v315 起使用与诗文列表一致的条目布局。 */
    private inner class HanziAdapter :
        BaseRecyclerAdapter<DictEntry>(R.layout.item_favorite_hanzi) {

        fun replace(data: List<DictEntry>) {
            items = data
            notifyDataSetChanged()
        }

        override fun bind(holder: BaseViewHolder, position: Int, item: DictEntry) {
            val hanzi = holder.findView<TextView>(R.id.tv_hanzi)
            hanzi.text = item.hanzi
            hanzi.typeface = font

            val pinyin = holder.findView<TextView>(R.id.tv_hanzi_pinyin)
            pinyin.text = "音节:" + (item.yinjie ?: "")
            pinyin.typeface = font

            val bushou = holder.findView<TextView>(R.id.tv_hanzi_bushou)
            bushou.text = "部首:" + (item.bushou ?: "")
            bushou.typeface = font

            val content = holder.findView<ExpandableTextView>(R.id.tv_content)
            content.setText(PoemFormatter.hanziExplain(item.shiyi), expandedStates, position)
            for (i in 0 until content.childCount) {
                (content.getChildAt(i) as? TextView)?.typeface = font
            }
            // 长按绑在正文子 View 上（与原适配器 tv_content 子 View 一致）。
            content.getChildAt(0)?.setOnLongClickListener {
                confirmDelete(item)
                true
            }
        }
    }
}
