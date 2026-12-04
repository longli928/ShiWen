package app.errang.com.poems.poems.presenter

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.model.PoemParser
import app.errang.com.poems.poems.model.Sentence
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import org.json.JSONObject

/**
 * 「章句」列表 Presenter（jadx 蓝本：app/errang/com/poems/poems/c/b/c.java）。
 *
 * 原实现：RxJava + fastjson；重写版：后台线程 + org.json + 网关 [LegacyAdapter]。
 * v167 已删除 App 层随机页与洗牌：页码原样透传，顺序统一交给适配层确定性打散。
 */
class SentenceListPresenter(context: Context, private val view: View) {

    /** 原 c/c/b.java：列表页回调。 */
    interface View {
        /** 原 a(Poem)：详情加载成功。 */
        fun showPoem(poem: Poem)

        /** 原 a(List,int)：章句数据到达，page 为请求时的页码。 */
        fun onData(list: List<Sentence>, page: Int)

        /** 原 a_(String)：列表加载失败。 */
        fun onLoadFailed(message: String)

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

    /** 原 a(Map)：章句列表主入口（页码顺序透传）。 */
    fun load(params: MutableMap<String, Any>) {
        val page = (params["p"] as? Int) ?: 1
        val category = params["c"] as? String ?: ""
        val type = params["t"] as? String ?: ""
        val fields = HashMap<String, String>()
        fields["c"] = category
        fields["t"] = type
        fields["p"] = page.toString()
        fields["token"] = "gswapi"
        Log.e("GwPage", "名句列表请求 c=$category t=$type p=$page")
        Thread {
            try {
                PoetryApi.auth = TokenStore.session(appContext)
                val adapter = LegacyAdapter(
                    PoetryApi(HttpTransport()),
                    SentenceFilterEntry.scope(appContext)
                )
                val json = adapter.handle("/api/sentence/list", fields)
                post { onList(json, page) }
            } catch (t: Throwable) {
                Log.e("GwPage", "名句列表失败: $t")
                AppLog.e("result", "名句列表失败: $t")
                post { view.onLoadFailed(t.message ?: "加载失败") }
            }
        }.start()
    }

    private fun onList(json: JSONObject, page: Int) {
        val rows = json.optJSONArray("mingjus")
        Log.e("GwPage", "名句列表返回 page=$page rows=${rows?.length() ?: -1}")
        if (rows == null) {
            view.onLoadFailed("加载失败")
            return
        }
        AppLog.d("result", "名句列表 result: $json")
        val list: MutableList<Sentence> = PoemParser.parseSentenceList(rows)
        view.onData(list, page)
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
