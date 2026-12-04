package app.errang.com.poems.core.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import app.zengpu.com.utilskit.utils.AppLog
import java.net.HttpURLConnection
import java.net.URL

/**
 * 轻量网络图片加载（替代旧 Glide 3 的 authorImg 场景）。
 *
 * 只服务详情页头像：下载 -> Bitmap -> 主线程回调；同时提供与
 * androidx.palette 等价的「主色」提取（用于作者栏背景着色）。
 */
object BitmapLoader {

    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(
        url: String,
        onSuccess: (Bitmap) -> Unit,
        onFailure: () -> Unit = {}
    ) {
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 15000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                val bitmap = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                mainHandler.post {
                    if (bitmap != null) onSuccess(bitmap) else onFailure()
                }
            } catch (t: Throwable) {
                AppLog.e("BitmapLoader", "load failed: $url $t")
                mainHandler.post { onFailure() }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    /**
     * 主色提取（对应 Palette.from(bitmap).maximumColorCount(24).generate().getDominantSwatch()）。
     * 缩略后按 5bit 通道量化计数，忽略接近纯白/纯黑的色块。
     */
    fun dominantColor(bitmap: Bitmap): Int {
        val scale = 24
        val small = Bitmap.createScaledBitmap(bitmap, scale, scale, false)
        val pixels = IntArray(scale * scale)
        small.getPixels(pixels, 0, scale, 0, 0, scale, scale)
        if (small !== bitmap) small.recycle()

        val counts = HashMap<Int, Int>()
        for (pixel in pixels) {
            val a = pixel ushr 24 and 0xFF
            if (a < 128) continue
            val r = pixel ushr 16 and 0xFF
            val g = pixel ushr 8 and 0xFF
            val b = pixel and 0xFF
            if (r > 240 && g > 240 && b > 240) continue
            if (r < 15 && g < 15 && b < 15) continue
            val key = (r shr 3 shl 10) or (g shr 3 shl 5) or (b shr 3)
            counts[key] = (counts[key] ?: 0) + 1
        }
        val best = counts.maxByOrNull { it.value }?.key ?: return 0xFF303F9F.toInt()
        val r = (best shr 10 and 0x1F) shl 3
        val g = (best shr 5 and 0x1F) shl 3
        val b = (best and 0x1F) shl 3
        return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
    }
}
