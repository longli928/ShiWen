package app.errang.com.poems.app.list

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/**
 * 通用 RecyclerView 适配器（jadx 蓝本：app/errang/com/poems/app/a/b.java）。
 *
 * @param itemLayoutId 单类型条目的布局 id；为 0 时由 [createViewHolder] 按 viewType 决定
 * @param initialData 数据源
 */
abstract class BaseRecyclerAdapter<T>(
    protected val itemLayoutId: Int = 0,
    protected var items: List<T>? = null
) : RecyclerView.Adapter<BaseViewHolder>() {

    /** 原字段 a：上下文（首次创建 ViewHolder 时补齐）。 */
    protected var context: Context? = null

    /** 原字段 b：布局加载器。 */
    protected var inflater: LayoutInflater? = null

    private var itemClickListener: OnItemClickListener? = null

    /** 原内部接口 b：条目点击回调。 */
    fun interface OnItemClickListener {
        fun onItemClick(adapter: BaseRecyclerAdapter<*>, view: View, position: Int)
    }

    /** 原内部类 a：携带 position 的点击转发器。 */
    protected inner class ItemClickAction(private val position: Int) : View.OnClickListener {
        override fun onClick(view: View) {
            itemClickListener?.onItemClick(this@BaseRecyclerAdapter, view, position)
        }
    }

    /** 原 a(b.InterfaceC0047b)：设置条目点击回调。 */
    fun setOnItemClickListener(listener: OnItemClickListener?) {
        itemClickListener = listener
    }

    override fun getItemCount(): Int = items?.size ?: 0

    /** 首页三类列表置 true：末条去掉下外边距，首条与中间条目保留原上外边距（v310 起）。 */
    protected open val trimEdgeSpacing: Boolean get() = false

    /** 条目上下外边距（dp），仅 [trimEdgeSpacing] 为 true 时用于还原中间条目。 */
    protected open val edgeTopSpacingDp: Float get() = 4.5f
    protected open val edgeBottomSpacingDp: Float get() = 4.5f

    override fun onBindViewHolder(holder: BaseViewHolder, position: Int) {
        if (trimEdgeSpacing) trimEdgeSpacing(holder.itemView, position)
        val item = items?.getOrNull(position) ?: return
        bind(holder, position, item)
    }

    private fun trimEdgeSpacing(view: View, position: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val density = view.resources.displayMetrics.density
        val top = Math.round(edgeTopSpacingDp * density)
        val bottom = if (position == itemCount - 1) 0 else Math.round(edgeBottomSpacingDp * density)
        if (lp.topMargin == top && lp.bottomMargin == bottom) return
        lp.topMargin = top
        lp.bottomMargin = bottom
        view.layoutParams = lp
    }

    /** 原抽象方法 a(c,int,T)：绑定数据。 */
    protected abstract fun bind(holder: BaseViewHolder, position: Int, item: T)

    /** 原 c(ViewGroup,int)：按布局 id 创建 ViewHolder。 */
    protected open fun createItemViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        val layout = itemLayoutId
        require(layout > 0) { "未指定条目布局" }
        val layoutInflater = inflater ?: LayoutInflater.from(parent.context)
        return BaseViewHolder(layoutInflater.inflate(layout, parent, false))
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        if (context == null) {
            context = parent.context
            inflater = LayoutInflater.from(parent.context)
        }
        return createItemViewHolder(parent, viewType)
    }

    /** 原 e(int)：越界返回 null。 */
    fun getItem(position: Int): T? {
        val data = items ?: return null
        if (position < 0 || position >= data.size) return null
        return data[position]
    }
}
