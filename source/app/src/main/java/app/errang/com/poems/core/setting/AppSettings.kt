package app.errang.com.poems.core.setting

import android.content.Context
import android.content.SharedPreferences
import app.errang.com.poems.app.MyApplication

/**
 * 应用设置（jadx: main/f/b.java，SP 名 Poems_setting）。
 * 网关 ObfuscatedNames.SETTING_NIGHT_CLASS/METHOD（main.f.b.c）的直调替代目标。
 */
object AppSettings {

    private const val SP_NAME = "Poems_setting"
    private const val KEY_FIRST_IN = "key_first_in_app1.3.2"
    private const val KEY_NIGHT_MODE = "key_night_mode"

    /** 原 b.a()。 */
    @JvmStatic
    fun prefs(): SharedPreferences =
        MyApplication.context().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)

    /** 原 b.b() / b.a(boolean)：首次启动标记（版本级，引导页开关）。 */
    var isFirstIn: Boolean
        get() = prefs().getBoolean(KEY_FIRST_IN, true)
        set(value) {
            prefs().edit().putBoolean(KEY_FIRST_IN, value).commit()
        }

    /** 原 b.c() / b.b(boolean)：夜间模式。 */
    var isNightMode: Boolean
        get() = prefs().getBoolean(KEY_NIGHT_MODE, false)
        set(value) {
            prefs().edit().putBoolean(KEY_NIGHT_MODE, value).commit()
        }
}
