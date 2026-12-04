package app.errang.com.poems.core.setting

import android.content.Context
import android.content.SharedPreferences
import app.errang.com.poems.app.MyApplication

/**
 * 筛选设置（jadx: main/f/a.java，SP 名 Poems_filter）。
 * 「不限」统一归一为空串（原版语义）。
 */
object FilterSettings {

    private const val SP_NAME = "Poems_filter"
    private const val KEY_POEM_C = "key_filter_poem_c"
    private const val KEY_POEM_T = "key_filter_poem_t"
    private const val KEY_POEM_X = "key_filter_poem_x"
    private const val KEY_SENTENCE_C = "key_filter_sentence_c"
    private const val KEY_SENTENCE_T = "key_filter_sentence_t"
    private const val KEY_BOOK_TYPE = "key_filter_book_type"
    private const val KEY_BOOK_BU = "key_filter_book_bu"

    @JvmStatic
    fun prefs(): SharedPreferences =
        MyApplication.context().getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)

    private fun put(key: String, value: String) {
        prefs().edit().putString(key, value).commit()
    }

    private fun get(key: String): String =
        prefs().getString(key, "") ?: ""

    private fun normalize(value: String): String =
        if (value == "不限") "" else value

    /** 诗文分类（原 a(String)/b()）。 */
    var poemCategory: String
        get() = get(KEY_POEM_C)
        set(value) = put(KEY_POEM_C, normalize(value))

    /** 诗文类型（原 b(String)/c()）。 */
    var poemType: String
        get() = get(KEY_POEM_T)
        set(value) = put(KEY_POEM_T, normalize(value))

    /** 诗文选集（原 c(String)/d()）。 */
    var poemExtra: String
        get() = get(KEY_POEM_X)
        set(value) = put(KEY_POEM_X, normalize(value))

    /** 名句分类（原 d(String)/e()）。 */
    var sentenceCategory: String
        get() = get(KEY_SENTENCE_C)
        set(value) = put(KEY_SENTENCE_C, normalize(value))

    /** 名句类型（原 e(String)/f()）。 */
    var sentenceType: String
        get() = get(KEY_SENTENCE_T)
        set(value) = put(KEY_SENTENCE_T, normalize(value))

    /** 典籍类型（原 f(String)/g()）。 */
    var bookType: String
        get() = get(KEY_BOOK_TYPE)
        set(value) = put(KEY_BOOK_TYPE, normalize(value))

    /** 典籍部类（原 g(String)/h()）。 */
    var bookBu: String
        get() = get(KEY_BOOK_BU)
        set(value) = put(KEY_BOOK_BU, normalize(value))
}
