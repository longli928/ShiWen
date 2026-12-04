package app.zengpu.com.utilskit.widget.pull_to_refresh_load

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase

/**
 * 下拉刷新容器 + RecyclerView（jadx 蓝本：
 * app/zengpu/com/utilskit/widget/pull_to_refresh_load/RefreshAndLoadRecyclerView.java）。
 */
class RefreshAndLoadRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RefreshAndLoadViewBase<RecyclerView>(context, attrs, defStyleAttr) {

    /** 原 a()：内容视图固定为第 3 个子 View。 */
    override fun onInitContentView() {
        contentView = getChildAt(2) as RecyclerView
    }

    /** 原 b()：内容是否在顶部。 */
    override fun isAtTop(): Boolean {
        val recyclerView = contentView ?: return true
        return !recyclerView.canScrollVertically(-1)
    }

    /** 原 c()：内容是否在底部。 */
    override fun isAtBottom(): Boolean {
        val recyclerView = contentView ?: return false
        return !recyclerView.canScrollVertically(1)
    }

    /** 原 d()：首尾条目均可见即视为没有更多数据。 */
    override fun isNoMoreData(): Boolean {
        val recyclerView = contentView ?: return false
        val layoutManager = recyclerView.layoutManager as? GridLayoutManager ?: return false
        val adapter = recyclerView.adapter ?: return false
        return layoutManager.findFirstVisibleItemPosition() == 0 &&
            layoutManager.findLastVisibleItemPosition() == adapter.itemCount - 1
    }

    /** 原 e()：刷新头/加载尾文案与配色。 */
    override fun createDefaultStyle(): Style = Style()
        .headerBg(0)
        .headerText(Color.parseColor("#808080"))
        .headerTextSize(13)
        .footerBg(0)
        .footerText(Color.parseColor("#808080"))
        .footerTextSize(13)
        .refreshFailed("刷新失败，点击重新获取")
        .refreshDone("数据已最新")
        .loadFailed("加载失败，点击重新获取")
        .noMore("没有更多了")
}
