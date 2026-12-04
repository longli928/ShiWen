package app.zengpu.com.utilskit.widget.imageview

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.util.AttributeSet
import android.widget.ImageView

/**
 * 会回收旧图层的 ImageView（jadx 蓝本：
 * app/zengpu/com/utilskit/widget/imageview/RecyclerImageView.java）。
 */
open class RecyclerImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ImageView(context, attrs, defStyleAttr) {

    override fun setImageDrawable(drawable: Drawable?) {
        val old = this.drawable
        super.setImageDrawable(drawable)
        recycleLayer(drawable, true)
        recycleLayer(old, false)
    }

    private fun recycleLayer(drawable: Drawable?, recycle: Boolean) {
        if (drawable is LayerDrawable) {
            for (i in 0 until drawable.numberOfLayers) {
                recycleLayer(drawable.getDrawable(i), recycle)
            }
        }
    }
}
