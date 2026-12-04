package app.errang.com.poems.gateway

import android.content.Context
import android.content.SharedPreferences
import app.errang.com.poems.app.MyApplication

/**
 * 登录态持久化：token/邮箱/昵称/头像存 SharedPreferences（gateway_auth）。
 *
 * 调用方：LoginActivity/LoginEntry/DrawerAccount/网关拦截器（gateway 内静态调用）。
 */
object TokenStore {
    private const val FILE = "gateway_auth"
    private const val KEY_TOKEN = "token"
    private const val KEY_EMAIL = "email"
    private const val KEY_NAME = "name"
    private const val KEY_AVATAR = "avatar"

    /** 优先入参的 ApplicationContext，缺省回退 MyApplication.context()（全局 Context）。 */
    private fun prefs(context: Context?): SharedPreferences {
        var app: Context? = context?.applicationContext
        if (app == null) app = MyApplication.context()
        return app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    }

    @JvmStatic
    fun token(context: Context?): String {
        val token = prefs(context).getString(KEY_TOKEN, "")
        return token?.trim() ?: ""
    }

    @JvmStatic
    fun email(context: Context?): String {
        return prefs(context).getString(KEY_EMAIL, "") ?: ""
    }

    @JvmStatic
    fun name(context: Context?): String {
        return prefs(context).getString(KEY_NAME, "") ?: ""
    }

    @JvmStatic
    fun avatar(context: Context?): String {
        val avatar = prefs(context).getString(KEY_AVATAR, "")
        return avatar?.trim() ?: ""
    }

    @JvmStatic
    fun save(context: Context?, token: String?, email: String?, name: String?, avatar: String?) {
        val prefs = prefs(context)
        if (token == null || token.trim().isEmpty()) return
        prefs.edit()
            .putString(KEY_TOKEN, token.trim())
            .putString(KEY_EMAIL, email?.trim() ?: "")
            .putString(KEY_NAME, name?.trim() ?: "")
            .putString(KEY_AVATAR, avatar?.trim() ?: "")
            .apply()
    }

    /** 退出登录或 token 失效（401）时调用。 */
    @JvmStatic
    fun clear(context: Context?) {
        prefs(context).edit().clear().apply()
    }

    /** 供网关拦截器安装到 PoetryApi.auth 的会话实现。 */
    @JvmStatic
    fun session(context: Context?): PoetryApi.AuthSession {
        return object : PoetryApi.AuthSession {
            override fun token(): String = TokenStore.token(context)
            override fun onUnauthorized() = TokenStore.clear(context)
        }
    }
}
