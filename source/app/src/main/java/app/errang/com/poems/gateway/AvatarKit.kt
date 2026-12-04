package app.errang.com.poems.gateway

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 头像加载与绘制：下载（带内存缓存）→ 圆形裁剪；无头像/失败时用首字圆形占位。
 *
 * 调用方：DrawerAccount / LoginActivity / AvatarCropActivity 等（gateway 内静态调用）。
 */
object AvatarKit {
    private const val MAX_PIXELS = 320
    private val CACHE = HashMap<String, Bitmap>()
    private val MAIN = Handler(Looper.getMainLooper())

    /** 异步设置头像：有缓存立即生效；否则后台下载后回主线程；空网址/失败用首字占位。 */
    @JvmStatic
    fun into(view: ImageView?, avatarUrl: String?, fallbackLabel: String?) {
        if (view == null) return
        val url = avatarUrl?.trim() ?: ""
        if (url.isEmpty()) {
            view.setImageDrawable(letter(fallbackLabel))
            return
        }
        val cached: Bitmap?
        synchronized(CACHE) { cached = CACHE[url] }
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        view.setImageDrawable(letter(fallbackLabel))
        Thread(Runnable {
            val loaded = downloadRound(url) ?: return@Runnable // 保留占位图
            MAIN.post { view.setImageBitmap(loaded) }
        }, "cp-avatar").start()
    }

    /** 同步下载并裁成圆形；失败返回 null（结果进缓存，失败不缓存）。 */
    @JvmStatic
    fun downloadRound(url: String?): Bitmap? {
        val cached: Bitmap?
        synchronized(CACHE) { cached = CACHE[url] }
        if (cached != null) return cached
        var result: Bitmap? = null
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10000
                connection.readTimeout = 15000
                val input = connection.inputStream
                try {
                    result = round(decodeBounded(input))
                } finally {
                    input.close()
                }
            } finally {
                connection.disconnect()
            }
        } catch (ignored: Throwable) {
            // 下载失败回落占位图。
        }
        if (result != null) {
            synchronized(CACHE) { CACHE[url!!] = result }
        }
        return result
    }

    /** 限定解码尺寸，避免大图占内存。 */
    private fun decodeBounded(input: InputStream): Bitmap? {
        val probe = BitmapFactory.Options()
        probe.inJustDecodeBounds = true
        val data = readAll(input)
        BitmapFactory.decodeByteArray(data, 0, data.size, probe)
        val options = BitmapFactory.Options()
        val largest = maxOf(probe.outWidth, probe.outHeight)
        var sample = 1
        while (largest / (sample * 2) >= MAX_PIXELS) sample *= 2
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(data, 0, data.size, options)
    }

    private fun readAll(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val read = input.read(chunk)
            if (read == -1) break
            out.write(chunk, 0, read)
        }
        return out.toByteArray()
    }

    /** 裁成圆形位图；非正方形按短边居中裁切。 */
    @JvmStatic
    fun round(source: Bitmap?): Bitmap? {
        if (source == null) return null
        val size = minOf(source.width, source.height)
        if (size <= 0) return null
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val dx = (size - source.width) / 2f
        val dy = (size - source.height) / 2f
        canvas.translate(dx, dy)
        canvas.drawCircle(source.width / 2f, source.height / 2f, size / 2f, paint)
        return output
    }

    /** 首字圆形占位图（昵称/邮箱首字；空则“客”）。 */
    @JvmStatic
    fun letter(label: String?): Drawable {
        val text = label?.trim() ?: ""
        val initial = if (text.isEmpty()) "客" else text.substring(0, 1)
        return Letter(initial)
    }

    /** 圆底白字占位 Drawable。 */
    class Letter internal constructor(initial: String) : Drawable() {
        private val background = Paint(Paint.ANTI_ALIAS_FLAG)
        private val text = Paint(Paint.ANTI_ALIAS_FLAG)
        private val initial: String = initial

        init {
            background.color = 0xffcead53.toInt()
            text.color = 0xffffffff.toInt()
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0 || h <= 0) return
            canvas.drawCircle(w / 2f, h / 2f, minOf(w, h) / 2f, background)
            text.textSize = minOf(w, h) * 0.45f
            val x = w / 2f - text.measureText(initial) / 2f
            val y = h / 2f - (text.ascent() + text.descent()) / 2f
            canvas.drawText(initial, x, y, text)
        }

        override fun setAlpha(alpha: Int) {
            background.alpha = alpha
            text.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(filter: ColorFilter?) {
            text.colorFilter = filter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
