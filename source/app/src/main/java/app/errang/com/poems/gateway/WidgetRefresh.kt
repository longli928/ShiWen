package app.errang.com.poems.gateway

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.RemoteViews
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * v65aw：小部件数据源切换「今日诗词」https://v1.jinrishici.com/all.json。
 * 点击小部件 = 刷新拉取（不再跳转 APP）；横版诗句左对齐+落款右对齐；
 * 竖版逐字竖排、诗句列上对齐+落款列下对齐。
 * 原生 appwidget/a.a(Context, AppWidgetManager, boolean) 已整体重定向到 updateWidget。
 *
 * 注入点：app/errang/com/poems/appwidget/a.smali（invoke-static updateWidget）。
 */
object WidgetRefresh {
    private const val TAG = "GwPage"
    private const val SP_NAME = "Poems_widget"
    private const val KEY_CACHE = "gw_widget_jinrishici"
    private const val KEY_SIZE = "key_appwidget_text_size"
    private const val KEY_COLOR = "key_appwidget_text_color"
    private const val API = "https://v1.jinrishici.com/all.json"
    private const val CLS_VERTICAL = "app.errang.com.poems.appwidget.PoemsAppWidgetVertical"
    private const val CLS_HORIZONTAL = "app.errang.com.poems.appwidget.PoemsAppWidgetHorizontal"

    /** v265：点击刷新改走广播（服务启动会被系统以 Background start not allowed 拦截）。 */
    private const val ACTION_REFRESH = "app.errang.com.poems.appwidget.ACTION_REFRESH"
    private const val DEFAULT_CACHE =
        "{\"c\":\"晴川历历汉阳树，芳草萋萋鹦鹉洲\",\"a\":\"崔颢\",\"o\":\"黄鹤楼\"}"

    @Volatile
    private var fetching = false

    /** 渲染一个小部件（横或竖）并触发异步拉取。 */
    @JvmStatic
    fun updateWidget(context: Context?, manager: AppWidgetManager?, vertical: Boolean) {
        try {
            if (context == null) return
            val app = context.applicationContext
            val mgr = manager ?: AppWidgetManager.getInstance(app)
            val cls = if (vertical) CLS_VERTICAL else CLS_HORIZONTAL
            mgr.updateAppWidget(ComponentName(app, cls), build(app, vertical))
        } catch (t: Throwable) {
            Log.e(TAG, "widget update fail: $t")
        }
        fetchAsync(context!!)
    }

    private fun build(app: Context, vertical: Boolean): RemoteViews {
        val pkg = app.packageName
        val sp: SharedPreferences = app.getSharedPreferences(SP_NAME, 0)
        val cache = readCache(sp)
        var content = cache.optString("c", "")
        val author = cache.optString("a", "")
        val origin = cache.optString("o", "")
        if (content.isEmpty()) content = "晴川历历汉阳树，芳草萋萋鹦鹉洲"
        val size = sp.getInt(KEY_SIZE, 28)
        var color = Color.WHITE
        try {
            color = Color.parseColor(sp.getString(KEY_COLOR, "#ffffffff"))
        } catch (ignored: Throwable) {
        }

        val views = RemoteViews(
            pkg,
            resId(app, if (vertical) "poems_app_widget_v" else "poems_app_widget_h")
        )
        val lines = splitLines(content)
        if (vertical) {
            // 竖版：每句一列、逐字竖排，右起 text0..text3；落款最左列沉底。
            for (i in 0 until 4) {
                val viewId = resId(app, "appwidget_text$i")
                if (i < lines.size) {
                    views.setTextViewText(viewId, verticalText(lines[i]))
                    applySizeColor(views, viewId, size, color)
                    views.setViewVisibility(viewId, 0)
                } else {
                    views.setViewVisibility(viewId, 8)
                }
            }
            // 竖版落款：author 一列、︽origin︾ 一列（竖排书名号），均沉底。
            val signId = resId(app, "appwidget_text_sign")
            if (author.isNotEmpty()) {
                views.setTextViewText(signId, verticalText(author))
                applySizeColor(views, signId, maxOf(12, size - 6), color)
                views.setViewVisibility(signId, 0)
            } else {
                views.setViewVisibility(signId, 8)
            }
            val sign2Id = resId(app, "appwidget_text_sign2")
            if (origin.isNotEmpty()) {
                views.setTextViewText(sign2Id, verticalText("︽$origin︾"))
                applySizeColor(views, sign2Id, maxOf(12, size - 6), color)
                views.setViewVisibility(sign2Id, 0)
            } else {
                views.setViewVisibility(sign2Id, 8)
            }
        } else {
            // 横版：诗句按符号换行、整体左对齐；落款独立一行右对齐。
            val body = StringBuilder()
            for (line in lines) {
                if (body.isNotEmpty()) body.append('\n')
                body.append(line)
            }
            val textId = resId(app, "appwidget_text0")
            views.setTextViewText(textId, body.toString())
            applySizeColor(views, textId, size, color)
            val signId = resId(app, "appwidget_text_sign")
            if (author.isNotEmpty() || origin.isNotEmpty()) {
                views.setTextViewText(signId, signText(author, origin))
                applySizeColor(views, signId, maxOf(12, size - 6), color)
                views.setViewVisibility(signId, 0)
            } else {
                views.setViewVisibility(signId, 8)
            }
        }
        // 点击小部件 = 触发刷新：发广播给自身 Provider（原为启动 PoemsAppWidgetService，
        // 在 Android 8+ 会被判 Background start not allowed，导致点击无反应）。
        try {
            val provider = if (vertical) CLS_VERTICAL else CLS_HORIZONTAL
            val intent = Intent(ACTION_REFRESH).setClassName(app, provider)
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= 23) flags = flags or PendingIntent.FLAG_IMMUTABLE
            val pending = PendingIntent.getBroadcast(app, if (vertical) 1 else 2, intent, flags)
            val clickIds = if (vertical) {
                arrayOf(
                    "ll_root_appwidget", "appwidget_text0", "appwidget_text1",
                    "appwidget_text2", "appwidget_text3",
                    "appwidget_text_sign", "appwidget_text_sign2"
                )
            } else {
                arrayOf("ll_root_appwidget", "appwidget_text0", "appwidget_text_sign")
            }
            for (name in clickIds) {
                val id = resId(app, name)
                if (id != 0) views.setOnClickPendingIntent(id, pending)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "widget click bind fail: $t")
        }
        return views
    }

    /** 设置页「微/平/硕/广」档位值，单位 dip（与原生 setTextViewTextSize 同参）。 */
    private fun applySizeColor(views: RemoteViews, viewId: Int, size: Int, color: Int) {
        views.setTextColor(viewId, color)
        if (Build.VERSION.SDK_INT >= 16) {
            views.setTextViewTextSize(viewId, 1 /* COMPLEX_UNIT_DIP */, size.toFloat())
        }
    }

    private fun signText(author: String, origin: String): String {
        val sign = StringBuilder("——")
        if (author.isNotEmpty()) sign.append(author)
        if (origin.isNotEmpty()) sign.append(" 《").append(origin).append('》')
        return sign.toString()
    }

    /** 竖排：逐字换行（书名号等符号各占一行）。 */
    private fun verticalText(line: String): String {
        val out = StringBuilder()
        for (i in line.indices) {
            if (out.isNotEmpty()) out.append('\n')
            out.append(line[i])
        }
        return out.toString()
    }

    /** 按中英文标点拆行（标点不保留），空段丢弃；全空时原样返回。 */
    @JvmStatic
    fun splitLines(content: String): Array<String> {
        val raw = content.split("[，。！？；、,\\.\\!?;\\s]+".toRegex()).toTypedArray()
        var count = 0
        for (s in raw) if (s.isNotEmpty()) count++
        if (count == 0) return arrayOf(content)
        val result = ArrayList<String>(count)
        for (s in raw) if (s.isNotEmpty()) result.add(s)
        return result.toTypedArray()
    }

    private fun readCache(sp: SharedPreferences): JSONObject {
        return try {
            JSONObject(sp.getString(KEY_CACHE, DEFAULT_CACHE) ?: DEFAULT_CACHE)
        } catch (t: Throwable) {
            JSONObject()
        }
    }

    private fun resId(app: Context, name: String): Int {
        return app.resources.getIdentifier(
            name,
            if (name.startsWith("poems_app_widget")) "layout" else "id",
            app.packageName
        )
    }

    @JvmStatic
    fun fetchAsync(context: Context) {
        fetchAsync(context, null)
    }

    /** v65az：开屏复用拉取；成功后 onUiDone 回到 UI 线程（可为 null）。 */
    @JvmStatic
    fun fetchAsync(context: Context, onUiDone: Runnable?) {
        if (fetching) return
        fetching = true
        Thread(Runnable {
            try {
                val app = context.applicationContext
                val conn = URL(API).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 8000
                conn.setRequestProperty("Accept", "application/json")
                try {
                    if (conn.responseCode != 200) {
                        Log.e(TAG, "jinrishici http " + conn.responseCode)
                        return@Runnable
                    }
                    val out = ByteArrayOutputStream()
                    val input = conn.inputStream
                    val buffer = ByteArray(1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        out.write(buffer, 0, n)
                    }
                    val data = JSONObject(String(out.toByteArray(), charset("UTF-8")))
                    val c = data.optString("content", "")
                    if (c.isEmpty()) {
                        Log.e(TAG, "jinrishici empty content")
                        return@Runnable
                    }
                    val cache = JSONObject()
                        .put("c", c)
                        .put("a", data.optString("author", ""))
                        .put("o", data.optString("origin", ""))
                    app.getSharedPreferences(SP_NAME, 0).edit()
                        .putString(KEY_CACHE, cache.toString()).commit()
                    Log.e(
                        TAG, "jinrishici ok: " + data.optString("author", "")
                            + " " + data.optString("origin", "")
                    )
                    if (onUiDone != null) runUi(context, onUiDone)
                    updateBoth(app)
                } finally {
                    conn.disconnect()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "jinrishici fail: $t")
            } finally {
                fetching = false
            }
        }).start()
    }

    private fun runUi(context: Context, runnable: Runnable) {
        if (context is android.app.Activity) {
            context.runOnUiThread(runnable)
        } else {
            Handler(Looper.getMainLooper()).post(runnable)
        }
    }

    /** v65az：开屏复用缓存。 */
    @JvmStatic
    fun cachedContent(context: Context): String {
        val sp = context.applicationContext.getSharedPreferences(SP_NAME, 0)
        return readCache(sp).optString("c", "")
    }

    private fun updateBoth(app: Context) {
        val mgr = AppWidgetManager.getInstance(app)
        updateWidget(app, mgr, true)
        updateWidget(app, mgr, false)
    }
}
