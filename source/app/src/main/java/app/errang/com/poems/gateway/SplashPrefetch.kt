package app.errang.com.poems.gateway

import android.content.Context
import android.util.Log
import org.json.JSONObject

/**
 * v65ba：主页「一首」的预取提前到开屏动画期间。
 * v65bj：预取改为直达新站随机一首（LegacyAdapter 的 cp:random:poem 路由），
 * 不再经「内置库查标题→新站按标题搜」的旧翻译链（更直接、无标题匹配失败风险）。
 * 主页第一个详情请求由 GatewayInterceptor 一次性命中返回（秒开）。
 * 一次性消费，不影响其后的搜索直达/收藏打开。
 *
 * 调用方：SplashPoem.text（开屏触发 prefetchAsync）、LegacyAdapter/GatewayInterceptor（take 一次性消费）。
 */
object SplashPrefetch {
    private const val TAG = "GwPage"
    private const val SP_NAME = "gw_splash"
    private const val KEY_ONE_POEM = "onepoem"

    @Volatile
    private var working = false

    @JvmStatic
    fun prefetchAsync(context: Context) {
        if (working) return
        working = true
        val app = context.applicationContext
        Thread(Runnable {
            try {
                // v65bj：直接走新站随机一首（detail 的 cp:random:poem 分支），
                // 不再经「内置库查标题→新站按标题搜」的旧翻译链。
                PoetryApi.auth = TokenStore.session(app)
                val adapter = LegacyAdapter(
                    PoetryApi(HttpTransport()),
                    SentenceFilterEntry.scope(app)
                )
                val fields = HashMap<String, String>()
                fields["id"] = "cp:random:poem"
                val result: JSONObject = adapter.handle("/api/shiwen/detail", fields)
                app.getSharedPreferences(SP_NAME, 0).edit()
                    .putString(KEY_ONE_POEM, result.toString()).commit()
                Log.e(TAG, "onepoem prefetch ok (new api random)")
            } catch (t: Throwable) {
                Log.e(TAG, "onepoem prefetch fail: $t")
            } finally {
                working = false
            }
        }, "cp-onepoem").start()
    }

    /** 一次性取出预取成品；无或已消费返回 null。 */
    @JvmStatic
    fun take(context: Context): String? {
        return try {
            val sp = context.applicationContext.getSharedPreferences(SP_NAME, 0)
            val value = sp.getString(KEY_ONE_POEM, null)
            if (value != null) sp.edit().remove(KEY_ONE_POEM).commit()
            value
        } catch (t: Throwable) {
            null
        }
    }
}
