package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.util.Log

/**
 * 开屏诗词：与桌面小组件共用「今日诗词」缓存（v167 gateway/SplashPoem 直调化）。
 *
 * 先返回缓存诗句并异步刷新今日诗词，到货后回调让开屏竖排文字实时替换；
 * 开屏设置 gw_splash.poem=0 时不显示诗句。
 */
object SplashPoem {
    private const val TAG = "GwPage"
    private const val DEFAULT_TEXT = "晴川历历汉阳树\n芳草萋萋鹦鹉洲"

    /** 开屏取词入口：返回缓存文本，并异步拉新、到货即回调新文本。 */
    @JvmStatic
    @JvmOverloads
    fun text(activity: Activity, onRefresh: ((String) -> Unit)? = null): String {
        // 主页「一首」预取提前到开屏（与诗句开关无关，始终预取）。
        SplashPrefetch.prefetchAsync(activity)
        if ("0" == activity.getSharedPreferences("gw_splash", 0).getString("poem", "1")) {
            return "" // 开屏诗词=关：不显示诗句。
        }
        val cached = displayText(activity)
        WidgetRefresh.fetchAsync(activity, Runnable {
            if (activity.isFinishing) return@Runnable
            val latest = displayText(activity)
            onRefresh?.invoke(latest)
            Log.e(TAG, "splash poem refreshed")
        })
        return cached
    }

    /** 缓存诗句按符号换行；无缓存用默认句。 */
    @JvmStatic
    fun displayText(context: Context): String {
        val content = WidgetRefresh.cachedContent(context)
        if (content.isEmpty()) return DEFAULT_TEXT
        val lines = WidgetRefresh.splitLines(content)
        val out = StringBuilder()
        for (line in lines) {
            if (out.length > 0) out.append('\n')
            out.append(line)
        }
        return out.toString()
    }
}
