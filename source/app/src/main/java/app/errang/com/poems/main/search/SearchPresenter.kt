package app.errang.com.poems.main.search

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.books.model.BookParser
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.model.PoemParser
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils

/**
 * 搜索 Presenter（jadx 蓝本：main/e/b/d.java）。
 *
 * 原实现 fastjson + RxJava；重写版 org.json + 网关 [LegacyAdapter]。
 */
class SearchPresenter(context: Context, private val view: View) {

    /** 原 main/e/c/d.java：搜索页回调。 */
    interface View {
        /** 原 a(List,int)：一页搜索结果。 */
        fun onData(list: List<SearchItem>, page: Int)

        /** 原 a(String)：加载失败提示。 */
        fun onLoadFailed(message: String)

        /** 原 a(Poem)：诗文详情加载成功。 */
        fun showPoem(poem: Poem)

        /** 原 a(Book)：典籍详情加载成功。 */
        fun showBook(book: Book)

        /** 原 b(String)：Toast 提示。 */
        fun showMessage(message: String)
    }

    private val appContext: Context = context.applicationContext

    private fun adapter(): LegacyAdapter {
        PoetryApi.auth = TokenStore.session(appContext)
        return LegacyAdapter(PoetryApi(HttpTransport()), SentenceFilterEntry.scope(appContext))
    }

    /** 原 a(int,String,String)：搜索一页（type=title/author/guwen）。 */
    fun search(page: Int, type: String, value: String) {
        Thread {
            try {
                val json = adapter().handle(
                    "/api/search",
                    mapOf(
                        "page" to page.toString(),
                        "token" to "gswapi",
                        "type" to type,
                        "value" to value
                    )
                )
                AppLog.d("result", "搜索 result: $json")
                if (!json.has("gushiwens")) {
                    post { view.onLoadFailed("加载失败") }
                    return@Thread
                }
                val list = ArrayList<SearchItem>()
                json.optJSONArray("gushiwens")?.let { rows ->
                    for (i in 0 until rows.length()) {
                        rows.optJSONObject(i)?.let { list.add(SearchItem(1, poem = PoemParser.parsePoem(it))) }
                    }
                }
                json.optJSONArray("books")?.let { rows ->
                    for (i in 0 until rows.length()) {
                        rows.optJSONObject(i)?.let { list.add(SearchItem(2, bookBaseInfo = BookParser.parseBaseInfo(it))) }
                    }
                }
                json.optJSONArray("bookviews")?.let { rows ->
                    for (i in 0 until rows.length()) {
                        rows.optJSONObject(i)?.let { list.add(SearchItem(3, bookView = BookParser.parseView(it))) }
                    }
                }
                post { view.onData(list, page) }
            } catch (t: Throwable) {
                AppLog.e("result", "搜索失败: $t")
                post { view.onLoadFailed("加载失败") }
            }
        }.start()
    }

    /** 原 a(Context,String)：加载诗文详情。 */
    fun loadPoemDetail(context: Context, id: String?) {
        if (id.isNullOrEmpty()) return
        LoadingUtils.show(context)
        Thread {
            try {
                val json = adapter().handle("/api/shiwen/detail", mapOf("id" to id))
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

    /** 原 a(Context,int)：加载典籍详情。 */
    fun loadBookDetail(context: Context, id: Int) {
        LoadingUtils.show(context)
        Thread {
            try {
                val json = adapter().handle("/api/book/detail", mapOf("id" to id.toString()))
                val book = BookParser.parseBook(json)
                post { view.showBook(book) }
            } catch (t: Throwable) {
                AppLog.e("result", "典籍详情失败: $t")
                post { view.showMessage(t.message ?: "加载失败") }
            }
        }.start()
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
