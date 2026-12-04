package app.errang.com.poems.gateway

import android.content.Context
import android.graphics.Typeface
import java.lang.reflect.Field

/**
 * 全局字体统一（v167 gateway/FontGlobal 移植，v210 恢复）。
 *
 * 作用：把 [Typeface.DEFAULT]/DEFAULT_BOLD/SANS_SERIF、Typeface/TextView 的 sDefaults 数组
 * 以及系统字体映射表里的 sans-serif 系列全部指向 app 字体（assets/fonts/LXGWNeoZhiSong.ttf），
 * 使未显式设置字体的控件（Toolbar 标题、列表、弹窗、Switch 等）也统一为霞鹜新致宋。
 *
 * 全部反射均单独 try/catch：任何一项失败都不影响启动，也不影响其余项生效。
 */
object FontGlobal {

    private val SANS_ALIASES = arrayOf(
        "sans-serif",
        "sans-serif-light",
        "sans-serif-medium",
        "sans-serif-condensed",
        "sans-serif-condensed-light",
        "sans-serif-smallcaps"
    )

    /** v167 FontGlobal.apply(Context)。 */
    @JvmStatic
    fun apply(context: Context) {
        try {
            val normal = LoginEntry.appFont(context) ?: return
            val bold = Typeface.create(normal, Typeface.BOLD)

            setField(Typeface::class.java, "DEFAULT", normal)
            setField(Typeface::class.java, "DEFAULT_BOLD", bold)
            setField(Typeface::class.java, "SANS_SERIF", normal)
            replaceArray(Typeface::class.java, "sDefaults", normal, bold)

            try {
                replaceArray(Class.forName("android.widget.TextView"), "sDefaults", normal, bold)
            } catch (_: ClassNotFoundException) {
            }

            remapSystemFonts(normal)
        } catch (_: Throwable) {
        }
    }

    /** 覆盖 Typeface.sSystemFontMap 的 sans-serif 别名，库样式里的 fontFamily="sans-serif" 也跟随。 */
    private fun remapSystemFonts(normal: Typeface) {
        try {
            val field = Typeface::class.java.getDeclaredField("sSystemFontMap")
            field.isAccessible = true
            val current = field.get(null) as? Map<*, *> ?: return
            val remapped = HashMap<String, Typeface>()
            current.forEach { (key, value) ->
                if (key is String && value is Typeface) remapped[key] = value
            }
            SANS_ALIASES.forEach { remapped[it] = normal }
            field.set(null, remapped)
        } catch (_: Throwable) {
        }
    }

    /** 按粗体与否逐项替换静态 Typeface[]（Typeface.sDefaults / TextView.sDefaults）。 */
    private fun replaceArray(cls: Class<*>, name: String, normal: Typeface, bold: Typeface) {
        try {
            val field: Field = cls.getDeclaredField(name)
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val array = field.get(null) as? Array<Typeface?> ?: return
            for (index in array.indices) {
                array[index] = if (array[index]?.isBold == true) bold else normal
            }
        } catch (_: Throwable) {
        }
    }

    /** 静态字段赋值（DEFAULT 等为 static final，失败静默）。 */
    private fun setField(cls: Class<*>, name: String, value: Typeface) {
        try {
            val field = cls.getDeclaredField(name)
            field.isAccessible = true
            field.set(null, value)
        } catch (_: Throwable) {
        }
    }
}
