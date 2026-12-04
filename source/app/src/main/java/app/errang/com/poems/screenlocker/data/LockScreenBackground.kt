package app.errang.com.poems.screenlocker.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import app.errang.com.poems.screenlocker.setting.LockScreenSettings
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 锁屏壁纸来源（v255 简化：只读系统壁纸）。
 *
 * 原版有四种来源（跟随系统 / 纯色 / 自定义图 / 必应），v255 按决策统一为：
 * 1. 优先 `WallpaperManager.getDrawable()` 读系统壁纸（与「跟随系统」一致）；
 * 2. 读取失败（未授予存储权限、实时壁纸、厂商限制等）回落用户设置的底色 [fallbackColor]。
 *
 * 必应壁纸、自定义图、纯色选择页与相关 DB/缓存已下线，旧文件保留不删除（避免误删用户数据）。
 */
object LockScreenBackground {

    /** 读系统壁纸；失败返回 null（由 UI 回落底色）。 */
    @JvmStatic
    fun loadSystemBitmap(context: Context): Bitmap? {
        return try {
            val drawable = WallpaperManager.getInstance(context).drawable ?: return null
            drawable.toBitmapSafe()
        } catch (t: Throwable) {
            // 未授予 READ_EXTERNAL_STORAGE 时 getDrawable() 抛 SecurityException（D-035）。
            AppLog.d(TAG, "load system wallpaper fail: $t")
            null
        }
    }

    /** 失败回落底色（默认 #fffdfbf8）。 */
    @JvmStatic
    fun fallbackColor(): Int = try {
        Color.parseColor(LockScreenSettings.bgColor())
    } catch (ignored: Throwable) {
        Color.WHITE
    }

    private fun Drawable.toBitmapSafe(): Bitmap? {
        if (this is BitmapDrawable) {
            bitmap?.let { return it }
        }
        val width = if (intrinsicWidth > 0) intrinsicWidth else 1080
        val height = if (intrinsicHeight > 0) intrinsicHeight else 1920
        if (width <= 0 || height <= 0) return null
        val bitmap = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            return null
        }
        val canvas = Canvas(bitmap)
        setBounds(0, 0, width, height)
        draw(canvas)
        return bitmap
    }

    private const val TAG = "LockBackground"
}
