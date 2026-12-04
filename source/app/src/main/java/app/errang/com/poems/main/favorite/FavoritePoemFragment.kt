package app.errang.com.poems.main.favorite

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import app.errang.com.poems.app.list.BaseRecyclerAdapter
import app.errang.com.poems.app.list.BaseViewHolder
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.main.activity.FavoriteActivity
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R

/**
 * 云端收藏 tab（jadx 蓝本：main/c/c.java + 网关 FavoriteEntry 云端同步）。
 *
 * 只展示 type=1 云端诗文 / type=2 典籍；type=3 本地收藏（AI/未登录）归第三 tab。
 * 下拉刷新同步云端；长按删除 cp: 条目时同步删除云端。
 */
class FavoritePoemFragment : Fragment() {

    private var emptyView: TextView? = null
    private var recyclerView: RecyclerView? = null
    private var swipeRefresh: SwipeRefreshLayout? = null
    private var poemAdapter: PoemAdapter? = null
    private var font: Typeface = Typeface.SERIF

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.frag_favorite_poem, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        font = FavoriteSupport.appFont(requireContext())
        emptyView = view.findViewById(R.id.tv_empty)
        recyclerView = view.findViewById(R.id.rv_list)
        recyclerView?.layoutManager = LinearLayoutManager(requireContext())
        val adapter = PoemAdapter()
        poemAdapter = adapter
        recyclerView?.adapter = adapter
        adapter.setOnItemClickListener { _, clicked, position ->
            val item = adapter.getItem(position) ?: return@setOnItemClickListener
            openItem(item, clicked.rootView.findViewById(R.id.tv_poem_title))
        }
        swipeRefresh = view.findViewById(R.id.swipe_refresh)
        swipeRefresh?.setOnRefreshListener {
            refresh()
            val host = activity as? FavoriteActivity
            if (host != null) {
                host.syncFromCloud { swipeRefresh?.isRefreshing = false }
            } else {
                swipeRefresh?.isRefreshing = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    fun hasItems(): Boolean = (poemAdapter?.itemCount ?: 0) > 0

    /** 后台重读云端收藏（type=1/2）并刷新列表/空态。 */
    fun refresh() {
        val host = activity ?: return
        Thread({
            val rows = FavoriteRepository(host.applicationContext).listCloudFavorites()
            host.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                poemAdapter?.replace(rows)
                updateEmptyState()
                refreshMenuState()
            }
        }, "favorite-poem-load").start()
    }

    private fun updateEmptyState() {
        val empty = (poemAdapter?.itemCount ?: 0) == 0
        emptyView?.visibility = if (empty) View.VISIBLE else View.GONE
        recyclerView?.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun refreshMenuState() {
        (activity as? FavoriteActivity)?.refreshMenuState()
    }

    private fun openItem(item: FavoriteItem, sharedView: View) {
        val host = activity as? AppCompatActivity ?: return
        when (item.type) {
            1 -> openCloudPoem(host, item, sharedView)
            2 -> FavoriteSupport.openBookDetail(host, item, sharedView)
            3 -> FavoriteSupport.openLocalPoem(host, item.typeIdStr)
        }
    }

    /** type=1：新站详情 -> Poem -> 按排版方向打开详情页。 */
    private fun openCloudPoem(host: AppCompatActivity, item: FavoriteItem, sharedView: View) {
        val raw = item.typeIdStr?.trim().orEmpty()
        val poemId = when {
            raw.startsWith("cp:") -> raw.substring(3).toLongOrNull()
            raw.isNotEmpty() -> raw.toLongOrNull()
            else -> null
        } ?: item.typeId.takeIf { it > 0 }?.toLong()
        if (poemId == null) {
            ToastUtils.show(host, "此条收藏已失效。")
            return
        }
        ToastUtils.show(host, "正在打开诗文…")
        Thread({
            try {
                PoetryApi.auth = TokenStore.session(host.applicationContext)
                val poem = PoetryApi(HttpTransport()).poem(poemId)
                host.runOnUiThread {
                    if (isAdded) FavoriteSupport.openPoemDetail(host, poem, sharedView)
                }
            } catch (_: Throwable) {
                host.runOnUiThread {
                    if (isAdded) ToastUtils.show(host, "打开诗文详情失败，请重试。")
                }
            }
        }, "favorite-poem-open").start()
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
            FavoriteRepository(host.applicationContext).deleteFavorite(item)
            host.runOnUiThread { refresh() }
            // 云端条目同步删除（DELETE /favorites/{poemId}）。
            FavoriteSupport.deleteCloudFavorite(host, item)
        }, "favorite-poem-delete").start()
    }

    /** 原 main/a/a.java 的条目适配器；v315 起与诗文列表共用条目布局。 */
    private inner class PoemAdapter :
        BaseRecyclerAdapter<FavoriteItem>(R.layout.item_frag_poemslist) {

        fun replace(data: List<FavoriteItem>) {
            items = data
            notifyDataSetChanged()
        }

        override fun bind(holder: BaseViewHolder, position: Int, item: FavoriteItem) {
            val title = holder.findView<TextView>(R.id.tv_poem_title)
            title.text = item.name
            title.typeface = font

            val author = holder.findView<TextView>(R.id.tv_poem_author)
            author.text = item.author ?: ""
            author.typeface = font

            val content = holder.findView<TextView>(R.id.tv_poem_content)
            content.text = FavoriteSupport.preview(item.cont)
            content.typeface = font

            val header = holder.findView<ImageView>(R.id.iv_poem_author_header)
            FavoriteSupport.bindAuthorHeader(header, item.author)

            holder.clickable(R.id.rl_poem, ItemClickAction(position))
                .clickable(R.id.iv_poem_author_header, ItemClickAction(position))
            val delete = View.OnLongClickListener {
                confirmDelete(item)
                true
            }
            holder.findView<View>(R.id.rl_poem).setOnLongClickListener(delete)
            header.setOnLongClickListener(delete)
            holder.itemView.setOnLongClickListener(delete)
        }
    }
}
