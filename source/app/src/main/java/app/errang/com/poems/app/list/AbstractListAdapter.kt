package app.errang.com.poems.app.list

import android.util.SparseArray
import android.view.ViewGroup

/**
 * 多类型列表适配器（jadx 蓝本：app/errang/com/poems/app/a/a.java）。
 *
 * 以 viewType 到布局 id 的映射创建条目的 ViewHolder。
 */
abstract class AbstractListAdapter<T : TransitionElement>(
    data: List<T>?
) : BaseRecyclerAdapter<T>(0, data) {

    private var itemLayouts: SparseArray<Int>? = null

    /** 原 f(int)：取 viewType 对应的布局 id，缺省为 0。 */
    private fun layoutIdOf(viewType: Int): Int = itemLayouts?.get(viewType) ?: 0

    /** 原 b(int,int)：登记 viewType 对应的条目布局。 */
    protected fun setItemLayout(viewType: Int, layoutId: Int) {
        val layouts = itemLayouts ?: SparseArray<Int>().also { itemLayouts = it }
        layouts.put(viewType, layoutId)
    }

    /** 原 c(ViewGroup,int)：按 viewType 布局创建 ViewHolder。 */
    override fun createItemViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        val layoutId = layoutIdOf(viewType)
        require(layoutId > 0) { "未登记 viewType=$viewType 的条目布局" }
        val layoutInflater = inflater ?: android.view.LayoutInflater.from(parent.context)
        return BaseViewHolder(layoutInflater.inflate(layoutId, parent, false))
    }
}
