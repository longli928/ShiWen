package app.zengpu.com.utilskit

import android.content.Context
import android.util.AttributeSet
import android.widget.GridView

/** 不滚动的 GridView（jadx 蓝本：app/zengpu/com/utilskit/NoScrollGridView.java）。 */
class NoScrollGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : GridView(context, attrs, defStyleAttr) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // 与 1.3.2 原版一致：AT_MOST + 0x1fffffff 上限；写成 UNSPECIFIED 会只量出首行高度导致内容被裁。
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(536870911, MeasureSpec.AT_MOST)
        )
    }
}
