package app.errang.com.poems.screenlocker.data

import android.app.Activity
import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 锁屏诗句数据层（jadx 蓝本：screenlocker/a/b.java→y() + 网关 LockScreenPoem 源码）。
 *
 * 诗句来源：今日诗词 API（与桌面小部件同接口、独立缓存 `gw_splash/locker_jinrishici`），
 * 与 v167 网关一致：`next()` 同步返回缓存并异步拉新，到货后刷 UI；
 * `refresh()`（点击诗句）强制拉新。
 */
object LockScreenPoem {

    private const val TAG = "GwPage"
    private const val SP_NAME = "gw_splash"
    private const val KEY_LOCKER = "locker_jinrishici"
    private const val KEY_LOCKER_DATE = "locker_jinrishici_date"
    private const val API = "https://v1.jinrishici.com/all.json"
    private const val DEFAULT_JSON =
        "{\"c\":\"欲买桂花同载酒，终不似、少年游\",\"a\":\"刘过\",\"o\":\"唐多令·芦叶满汀洲\"}"

    @Volatile
    private var fetching = false

    /** 对应原 y()：返回缓存诗句，并异步拉新。 */
    @JvmStatic
    fun next(activity: Activity, onRefreshed: (Sentence) -> Unit): Sentence {
        fetchAsync(activity, false, onRefreshed)
        return sentence(readCache(activity))
    }

    /**
     * 每日一诗（v255 新增）：当天已取过就不再联网换句，未取过（或跨天）才拉新。
     * 旧缓存 `locker_jinrishici` 与其它模块共用，只新增日期键 `locker_jinrishici_date`。
     */
    @JvmStatic
    fun daily(activity: Activity, onRefreshed: (Sentence) -> Unit): Sentence {
        val cached = readCache(activity)
        val today = todayKey()
        val cacheDate = try {
            activity.applicationContext.getSharedPreferences(SP_NAME, 0)
                .getString(KEY_LOCKER_DATE, "") ?: ""
        } catch (ignored: Throwable) {
            ""
        }
        val hasContent = cached.optString("c", "").isNotEmpty()
        if (!hasContent || cacheDate != today) {
            fetchAsync(activity, true, onRefreshed)
        }
        return sentence(cached)
    }

    /** 点击诗句 = 换一句（原跳转 WidgetPoemTempActivity 已随 v167 退役）。 */
    @JvmStatic
    fun refresh(activity: Activity, onRefreshed: (Sentence) -> Unit) {
        fetchAsync(activity, true, onRefreshed)
    }

    private fun fetchAsync(activity: Activity, force: Boolean, onRefreshed: (Sentence) -> Unit) {
        if (fetching && !force) return
        fetching = true
        val app = activity.applicationContext
        Thread {
            try {
                val conn = URL(API).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/json")
                try {
                    if (conn.responseCode != 200) {
                        Log.e(TAG, "locker jinrishici http ${conn.responseCode}")
                        return@Thread
                    }
                    val out = ByteArrayOutputStream()
                    conn.inputStream.use { input ->
                        val buffer = ByteArray(1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                    val data = JSONObject(String(out.toByteArray(), charset("UTF-8")))
                    val content = data.optString("content", "")
                    if (content.isEmpty()) return@Thread
                    val cache = JSONObject()
                        .put("c", content)
                        .put("a", data.optString("author", ""))
                        .put("o", data.optString("origin", ""))
                    app.getSharedPreferences(SP_NAME, 0).edit()
                        .putString(KEY_LOCKER, cache.toString())
                        .putString(KEY_LOCKER_DATE, todayKey())
                        .commit()
                    Log.e(TAG, "locker jinrishici ok: ${data.optString("author", "")} ${data.optString("origin", "")}")
                    activity.runOnUiThread {
                        if (!activity.isFinishing) onRefreshed(sentence(readCache(activity)))
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "locker jinrishici fail: $t")
            } finally {
                fetching = false
            }
        }.apply { name = "cp-locker" }.start()
    }

    private fun readCache(context: Context): JSONObject {
        return try {
            val sp = context.applicationContext.getSharedPreferences(SP_NAME, 0)
            JSONObject(sp.getString(KEY_LOCKER, DEFAULT_JSON) ?: DEFAULT_JSON)
        } catch (t: Throwable) {
            JSONObject()
        }
    }

    private fun sentence(cache: JSONObject): Sentence = Sentence(
        nameStr = cache.optString("c", ""),
        author = cache.optString("a", ""),
        shiName = cache.optString("o", "")
    )

    /** 本地日期键（yyyy-MM-dd），用于「每日一诗」判断是否跨天。 */
    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        return String.format(
            java.util.Locale.US,
            "%04d-%02d-%02d",
            cal.get(java.util.Calendar.YEAR),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }
}

/** 锁屏诗句模型（与 poems/model/Sentence 同形，去混淆）。 */
data class Sentence(
    val nameStr: String = "",
    val author: String = "",
    val shiName: String = "",
    val shiID: Int = 0
)
