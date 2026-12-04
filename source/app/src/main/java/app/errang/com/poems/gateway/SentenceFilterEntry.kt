package app.errang.com.poems.gateway

import android.content.Context
import android.content.SharedPreferences

/**
 * 章句的「朝代 / 体裁」筛选持久化（jadx 原注入类 SentenceFilterEntry 的数据部分）。
 *
 * 原类另含 inject 逻辑（attach/group/Cells：向原厂 FilterActivity 动态插入两组筛选格），
 * 重写版筛选页 M6 将原生实现，届时直接复用本类读写方法，不再需要反射注入，
 * 故此处仅保留数据访问层（决策 D-020）。
 */
object SentenceFilterEntry {
    private const val PREFS = "Poems_filter"
    private const val KEY_DYNASTY = "key_filter_sentence_dynasty"
    private const val KEY_TYPE = "key_filter_sentence_type"

    @JvmStatic
    fun dynasty(context: Context): String = stored(context, KEY_DYNASTY)

    @JvmStatic
    fun type(context: Context): String = stored(context, KEY_TYPE)

    @JvmStatic
    fun setDynasty(context: Context, value: String) {
        store(context, KEY_DYNASTY, value)
    }

    @JvmStatic
    fun setType(context: Context, value: String) {
        store(context, KEY_TYPE, value)
    }

    /** 网关用的章句过滤来源。 */
    @JvmStatic
    fun scope(context: Context): LegacyAdapter.SentenceScope {
        return object : LegacyAdapter.SentenceScope {
            override fun dynasty(): String = stored(context, KEY_DYNASTY)
            override fun type(): String = stored(context, KEY_TYPE)
        }
    }

    private fun stored(context: Context, key: String): String {
        return try {
            val preferences: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val value = preferences.getString(key, "")?.trim { it <= ' ' } ?: ""
            // v277：旧版把「不限」原样存盘，网关会当作真实筛选值请求（服务端 500），
            // 与 FilterSettings 的归一语义保持一致，这里读出即转为空串。
            if (value == "不限" || value == "全部") "" else value
        } catch (ignored: Throwable) {
            ""
        }
    }

    private fun store(context: Context, key: String, value: String) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(key, value).apply()
        } catch (ignored: Throwable) {
        }
    }
}
