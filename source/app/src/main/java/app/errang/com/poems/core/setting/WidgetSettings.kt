package app.errang.com.poems.core.setting

import android.content.SharedPreferences
import android.text.TextUtils
import app.errang.com.poems.app.MyApplication

/**
 * 小组件设置（jadx: main/f/d.java，SP 名 Poems_widget，MODE_MULTI_PROCESS=4）。
 * MODE_MULTI_PROCESS 已废弃但为保跨进程读写行为原样保留（appwidget/主进程双读）。
 */
@Suppress("DEPRECATION")
object WidgetSettings {

    private const val SP_NAME = "Poems_widget"
    private const val KEY_TEXT_SIZE = "key_appwidget_text_size"
    private const val KEY_POEM_ID_NEW = "key_appwidget_poem_id_new"
    private const val KEY_POEM_SENTENCE = "key_appwidget_poem_sentence"
    private const val KEY_TEXT_COLOR = "key_appwidget_text_color"

    @JvmStatic
    fun prefs(): SharedPreferences =
        MyApplication.context().getSharedPreferences(SP_NAME, 4)

    private fun put(key: String, value: String) {
        prefs().edit().putString(key, value).commit()
    }

    /** 原 d.a(int)：小组件字号（原版默认 28，见 main/f/d.b() 0x1c）。 */
    var textSize: Int
        get() = prefs().getInt(KEY_TEXT_SIZE, 28)
        set(value) {
            prefs().edit().putInt(KEY_TEXT_SIZE, value).commit()
        }

    /** 原 d.a(String) / d.c()：诗文新 id（默认 b0d3f72465ef）。 */
    var poemIdNew: String
        get() = prefs().getString(KEY_POEM_ID_NEW, "b0d3f72465ef") ?: "b0d3f72465ef"
        set(value) = put(KEY_POEM_ID_NEW, value)

    /** 原 d.b(String) / d.d()：小组件展示句子。 */
    var poemSentence: String
        get() = prefs().getString(KEY_POEM_SENTENCE, "晴川历历汉阳树,芳草萋萋鹦鹉洲")
            ?: "晴川历历汉阳树,芳草萋萋鹦鹉洲"
        set(value) = put(KEY_POEM_SENTENCE, value)

    /** 原 d.c(String)：文本颜色（仅接受 #RGB 合法形态才落盘）。 */
    fun setTextColor(value: String) {
        if (isValidColor(value)) put(KEY_TEXT_COLOR, value)
    }

    /** 原 d.e()：文本颜色（非法值回退 #ffffffff）。 */
    val textColor: String
        get() {
            val v = prefs().getString(KEY_TEXT_COLOR, "#ffffffff") ?: "#ffffffff"
            return if (isValidColor(v)) v else "#ffffffff"
        }

    /** 原 d.d(String)：#RGB/#ARGB 形态校验。 */
    private fun isValidColor(value: String): Boolean =
        !TextUtils.isEmpty(value) && value.startsWith("#") &&
            (value.length == 4 || value.length == 5 || value.length == 7 || value.length == 9)
}
