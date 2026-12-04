package app.errang.com.poems.app.list

import android.util.SparseArray
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/**
 * 通用 ViewHolder（jadx 蓝本：app/errang/com/poems/app/a/c.java）。
 *
 * 内部按 viewId 缓存子 View，避免重复 findViewById。
 */
open class BaseViewHolder(view: View) : RecyclerView.ViewHolder(view) {

    /** 原字段 q：item 根视图。 */
    val rootView: View = view

    private val viewCache = SparseArray<View>()

    /** 原 a(int,b.a)：给子 View 绑定点击回调。 */
    fun clickable(viewId: Int, listener: View.OnClickListener): BaseViewHolder {
        findView<View>(viewId).setOnClickListener(listener)
        return this
    }

    /** 原 c(int)：带缓存的 findViewById。 */
    @Suppress("UNCHECKED_CAST")
    fun <V : View> findView(viewId: Int): V {
        val cached = viewCache.get(viewId)
        if (cached != null) return cached as V
        val found = rootView.findViewById<View>(viewId)
        viewCache.put(viewId, found)
        return found as V
    }
}
