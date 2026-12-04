package app.errang.com.poems.books.presenter

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.books.model.BookBaseInfo
import app.errang.com.poems.books.model.BookParser
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.TokenStore
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import org.json.JSONArray
import org.json.JSONObject

/**
 * 「典籍」列表 Presenter（jadx 蓝本：books/c/b/b.java）。
 *
 * 原实现随机页码翻页；网关的古籍目录只有 4 类且一次性返回，故固定按页请求
 * （第 1 页返回全部，第 2 页起为空 → 列表页显示「已加载全部」）。
 */
class BooksListPresenter(context: Context, private val view: View) {

    /** 原 books/c/c/b.java：列表页回调。 */
    interface View {
        /** 原 a(Book)：典籍详情（用于跳转阅读页）。 */
        fun showBook(book: Book)

        /** 原 a(List,int)：列表数据到达。 */
        fun onData(list: List<BookBaseInfo>, page: Int)

        /** 原 b(String)：加载失败。 */
        fun onLoadFailed(message: String)

        /** 原 c(String)：Toast 提示。 */
        fun showMessage(message: String)
    }

    private val appContext: Context = context.applicationContext

    /** 原 a(Context,int)：加载典籍详情（跳转前取目录）。 */
    fun loadBook(context: Context, id: Int) {
        LoadingUtils.show(context)
        Thread {
            try {
                val json = request("/api/book/detail", mapOf("id" to id.toString()))
                val book = BookParser.parseBook(json)
                post { view.showBook(book) }
            } catch (t: Throwable) {
                AppLog.e("result", "典籍详情失败: $t")
                post { view.showMessage(t.message ?: "加载失败") }
            }
        }.start()
    }

    /** 原 a(Map)：加载列表。 */
    fun load(params: MutableMap<String, Any>) {
        val page = (params["p"] as? Int) ?: 1
        val type = params["type"] as? String ?: ""
        val fields = mapOf("p" to page.toString(), "type" to type, "token" to "gswapi")
        Thread {
            try {
                val json = request("/api/book/list", fields)
                AppLog.d("result", "典籍列表 result: $json")
                val rows: JSONArray = json.optJSONArray("books")
                    ?: run { post { view.onLoadFailed("加载失败") }; return@Thread }
                val list = ArrayList<BookBaseInfo>()
                for (i in 0 until rows.length()) {
                    rows.optJSONObject(i)?.let { list.add(BookParser.parseBaseInfo(it)) }
                }
                post { view.onData(list, page) }
            } catch (t: Throwable) {
                AppLog.e("result", "典籍列表失败: $t")
                post { view.onLoadFailed(t.message ?: "加载失败") }
            }
        }.start()
    }

    private fun request(path: String, fields: Map<String, String>): JSONObject {
        PoetryApi.auth = TokenStore.session(appContext)
        val adapter = LegacyAdapter(PoetryApi(HttpTransport()), SentenceFilterEntry.scope(appContext))
        return adapter.handle(path, fields)
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
