package app.errang.com.poems.core.setting

import android.content.Context
import android.content.SharedPreferences
import app.errang.com.poems.app.MyApplication

/**
 * 阅读设置（jadx: main/f/c.java，SP 名 Poems_read）。
 * 网关 ObfuscatedNames.LAYOUT_HABIT_RIGHT_METHOD（main.f.c.d）的直调替代目标。
 */
object ReadSettings {

    private const val SP_NAME = "Poems_read"
    private const val KEY_TEXT_SIZE = "key_text_size"
    private const val KEY_TEXT_VERTICAL = "key_text_vertical"
    private const val KEY_TEXT_LEFT_TO_RIGHT = "key_text_left_to_right"
    // 注意：三项在原版就是大写键名（main/f/c.java），原位升级必须逐字一致，勿"修正"为小写。
    private const val KEY_TEXT_UNDER_LINE = "KEY_TEXT_UNDER_LINE"
    private const val KEY_TEXT_LINE_SPACING = "KEY_TEXT_LINE_SPACING"
    private const val KEY_TEXT_CHAR_SPACING = "KEY_TEXT_CHAR_SPACING"

    /** 原 c.a()。 */
    @JvmStatic
    fun prefs(): SharedPreferences =
        MyApplication.context().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)

    /** 原 c.b() / c.a(int)：正文字号（默认 18）。 */
    var textSize: Int
        get() = prefs().getInt(KEY_TEXT_SIZE, 18)
        set(value) {
            prefs().edit().putInt(KEY_TEXT_SIZE, value).commit()
        }

    /** 原 c.c() / c.a(boolean)：竖排模式（默认 false）。 */
    var isVertical: Boolean
        get() = prefs().getBoolean(KEY_TEXT_VERTICAL, false)
        set(value) {
            prefs().edit().putBoolean(KEY_TEXT_VERTICAL, value).commit()
        }

    /** 原 c.d() / c.b(boolean)：点按习惯——从左到右读（默认 false=右侧下一页）。 */
    var isLeftToRight: Boolean
        get() = prefs().getBoolean(KEY_TEXT_LEFT_TO_RIGHT, false)
        set(value) {
            prefs().edit().putBoolean(KEY_TEXT_LEFT_TO_RIGHT, value).commit()
        }

    /** 原 c.e() / c.c(boolean)：下划线（默认 true）。 */
    var isUnderLine: Boolean
        get() = prefs().getBoolean(KEY_TEXT_UNDER_LINE, true)
        set(value) {
            prefs().edit().putBoolean(KEY_TEXT_UNDER_LINE, value).commit()
        }

    /** 原 c.f() / c.b(int)：行距（默认 15）。 */
    var lineSpacing: Int
        get() = prefs().getInt(KEY_TEXT_LINE_SPACING, 15)
        set(value) {
            prefs().edit().putInt(KEY_TEXT_LINE_SPACING, value).commit()
        }

    /** 原 c.g() / c.c(int)：字距（默认 2）。 */
    var charSpacing: Int
        get() = prefs().getInt(KEY_TEXT_CHAR_SPACING, 2)
        set(value) {
            prefs().edit().putInt(KEY_TEXT_CHAR_SPACING, value).commit()
        }
}
