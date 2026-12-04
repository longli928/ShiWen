package app.errang.com.poems.widget

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import androidx.core.widget.NestedScrollView
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.pull_to_refresh_load.core.RefreshAndLoadViewBase

/**
 * 下拉刷新容器 + NestedScrollView（jadx 蓝本：
 * app/errang/com/poems/widget/RefreshAndLoadNestedScrollView.java）。
 */
class RefreshAndLoadNestedScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RefreshAndLoadViewBase<NestedScrollView>(context, attrs, defStyleAttr) {

    override fun onInitContentView() {
        contentView = getChildAt(2) as NestedScrollView
    }

    override fun isAtTop(): Boolean {
        AppLog.d("NestedRefreshAndLoadScrollView", " getScrollY : " + (contentView?.scrollY ?: -1))
        return (contentView?.scrollY ?: 0) == 0
    }

    override fun isAtBottom(): Boolean = false

    override fun isNoMoreData(): Boolean = true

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
