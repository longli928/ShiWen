package app.errang.com.poems.core.graphics

import android.graphics.Typeface
import java.lang.reflect.Field

/**
 * 系统字体注入器（jadx: a/f.java）。
 * 反射替换 Typeface 静态默认字体，使全局 serif 生效（原版核心字体机制）。
 */
object SystemFontInjector {

    /**
     * 原 f.a(Context, String, String)：把 SERIF/MONOSPACE 替换为 assets 字体（别名参数已无用）。
     * 蓝本通过 Context 拿 classloader，这里直接用本类 classloader，行为一致。
     */
    @JvmStatic
    fun replace(assetFontPath: String): Boolean {
        try {
            val newTypeface = Typeface.createFromAsset(
                app.errang.com.poems.app.MyApplication.context().assets, assetFontPath)
            // v210：不再先访问未使用的 sDefaults（任一字段缺失会导致整段替换失败，SERIF 也注入不上）。
            val serifField: Field = Typeface::class.java.getDeclaredField("SERIF")
            val monospaceField: Field = Typeface::class.java.getDeclaredField("MONOSPACE")
            serifField.isAccessible = true
            monospaceField.isAccessible = true
            serifField.set(null, newTypeface)
            monospaceField.set(null, newTypeface)
            return true
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }
}
