package app.errang.com.poems.gateway

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import com.ShiWen.R

/**
 * 典籍占位封面（v137 本地化，v313 改为书名封面）。
 *
 * 旧 `song.gushiwen.cn/bookPic` 已整域不可达，网关书目的 pic 也为空，
 * 因此列表直接绘制占位封面：纸色卡面 + 细边框 + 竖排典籍名，
 * 让「诗经 / 楚辞 / 论语 / 四书五经」在列表里一眼可分。
 *
 * 调用方：BooksListAdapter（首页典籍列表）。
 */
object BookCover {

    /** 书名 → 位图缓存（4 本书、尺寸固定，最多几十 KB）。 */
    private val cache = HashMap<String, Bitmap>()

    /** 用典籍名绘制占位封面；名称为空时退回通用占位图。 */
    @JvmStatic
    fun labeled(view: ImageView, name: String?) {
        val label = (name ?: "").trim()
        val density = view.resources.displayMetrics.density
        val params = view.layoutParams
        val width = if (params != null && params.width > 0) params.width
        else Math.round(56f * density)
        val height = if (params != null && params.height > 0) params.height
        else Math.round(80f * density)
        view.colorFilter = null
        if (label.isEmpty()) {
            view.setImageResource(R.drawable.book_pic_default)
            return
        }
        val key = "$label@${width}x$height"
        val cached = cache[key]
        if (cached != null) {
            view.setImageDrawable(BitmapDrawable(view.resources, cached))
            return
        }
        val bitmap = draw(view, label, width, height)
        cache[key] = bitmap
        view.setImageDrawable(BitmapDrawable(view.resources, bitmap))
    }

    private fun draw(view: ImageView, label: String, width: Int, height: Int): Bitmap {
        val density = view.resources.displayMetrics.density
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = 3f * density
        val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())

        paint.style = Paint.Style.FILL
        paint.color = 0xFFF7F1E5.toInt()
        canvas.drawRoundRect(bounds, radius, radius, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = Math.max(1f, 1.2f * density)
        paint.color = 0xFFC9B995.toInt()
        val inset = Math.max(2f, 3f * density)
        canvas.drawRoundRect(
            RectF(inset, inset, width - inset, height - inset),
            radius, radius, paint
        )

        paint.style = Paint.Style.FILL
        paint.color = 0xFF3D3D3D.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = LoginEntry.appFont(view.context)

        val chars = label.toCharArray()
        val padTop = height * 0.13f
        val padBottom = height * 0.13f
        val cell = Math.min((height - padTop - padBottom) / chars.size, width * 0.62f)
        paint.textSize = cell * 0.92f
        val metrics = paint.fontMetrics
        val baseline = -(metrics.ascent + metrics.descent) / 2f
        for (i in chars.indices) {
            val centerY = padTop + cell * (i + 0.5f)
            canvas.drawText(chars[i].toString(), width / 2f, centerY + baseline, paint)
        }
        return bitmap
    }
}
