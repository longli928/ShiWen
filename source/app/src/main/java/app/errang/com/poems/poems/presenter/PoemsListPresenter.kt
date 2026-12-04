package app.errang.com.poems.poems.presenter

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.model.PoemParser
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import org.json.JSONArray
import org.json.JSONObject

/**
 * 「诗文」列表 Presenter（jadx 蓝本：app/errang/com/poems/poems/c/b/b.java）。
 *
 * 原实现：RxJava + fastjson；重写版：后台线程 + org.json + 网关 [LegacyAdapter]。
 * v167 已删除 App 层随机页与 Collections.shuffle，列表顺序统一由 [LegacyAdapter]
 * 的「100 行窗口确定性洗牌 + 同作者轮转」负责，下拉刷新（page=1）即换一批。
 */
class PoemsListPresenter(context: Context, private val view: View) {

    /** 原 c/c/a.java：列表页回调。 */
    interface View {
        /** 原 a(Poem)：详情加载成功。 */
        fun showPoem(poem: Poem)

        /** 原 b(String)：列表加载失败（页面显示失败提示）。 */
        fun onLoadFailed(message: String)

        /** 原 b(List,int)：列表数据到达，page 为请求时的页码。 */
        fun onData(list: List<Poem>, page: Int)

        /** 原 c(String)：Toast 提示。 */
        fun showMessage(message: String)
    }

    private val appContext: Context = context.applicationContext

    /** 原 a(Context,String)：加载详情并回调详情页。 */
    fun loadDetail(context: Context, id: String) {
        LoadingUtils.show(context)
        Thread {
            try {
                PoetryApi.auth = TokenStore.session(appContext)
                val adapter = LegacyAdapter(
                    PoetryApi(HttpTransport()),
                    SentenceFilterEntry.scope(appContext)
                )
                val json = adapter.handle("/api/shiwen/detail", mapOf("id" to id))
                AppLog.d("result", "诗文详情 result: $json")
                if (!json.has("tb_gushiwen")) {
                    post { view.showMessage("好像出问题了哦") }
                    return@Thread
                }
                val poem = PoemParser.parseDetail(json)
                if (poem != null) post { view.showPoem(poem) }
                else post { view.showMessage("好像出问题了哦") }
            } catch (t: Throwable) {
                AppLog.e("result", "诗文详情失败: $t")
                post { view.showMessage(t.message ?: "加载失败") }
            }
        }.start()
    }

    /** 原 a(Map)：按给定页码直接请求一页。 */
    fun request(params: MutableMap<String, Any>) {
        val page = (params["p"] as? Int) ?: 1
        val fields = HashMap<String, String>()
        fields["c"] = params["c"] as? String ?: ""
        fields["t"] = params["t"] as? String ?: ""
        fields["xstr"] = params["xstr"] as? String ?: ""
        fields["page"] = page.toString()
        fields["token"] = "gswapi"
        requestList(fields) { json ->
            val rows = json.optJSONArray("gushiwens")
            if (rows == null) {
                view.onLoadFailed("加载失败")
                return@requestList
            }
            view.onData(parsePoems(rows), page)
        }
    }

    /** 原 b(Map)：列表页主入口（页码顺序透传）。 */
    fun load(params: MutableMap<String, Any>) {
        val page = (params["page"] as? Int) ?: 1
        val category = params["c"] as? String ?: ""
        val type = params["t"] as? String ?: ""
        val extra = params["xstr"] as? String ?: ""
        val fields = HashMap<String, String>()
        fields["c"] = category
        fields["t"] = type
        fields["xstr"] = extra
        fields["page"] = page.toString()
        fields["token"] = "gswapi"
        requestList(fields) { json ->
            val rows = json.optJSONArray("gushiwens")
            if (rows == null) {
                view.onLoadFailed("加载失败")
                return@requestList
            }
            AppLog.d("result", "诗文列表 result: $json")
            view.onData(parsePoems(rows), page)
        }
    }

    private fun parsePoems(rows: JSONArray): MutableList<Poem> {
        val list = ArrayList<Poem>()
        for (i in 0 until rows.length()) {
            val row: JSONObject = rows.optJSONObject(i) ?: continue
            list.add(PoemParser.parsePoem(row))
        }
        return list
    }

    private fun requestList(fields: Map<String, String>, onSuccess: (JSONObject) -> Unit) {
        Thread {
            try {
                PoetryApi.auth = TokenStore.session(appContext)
                val adapter = LegacyAdapter(
                    PoetryApi(HttpTransport()),
                    SentenceFilterEntry.scope(appContext)
                )
                val json = adapter.handle("/api/shiwen/list", fields)
                post { onSuccess(json) }
            } catch (t: Throwable) {
                AppLog.e("result", "诗文列表失败: $t")
                post { view.onLoadFailed(t.message ?: "加载失败") }
            }
        }.start()
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
