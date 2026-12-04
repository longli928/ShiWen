package app.errang.com.poems.books.presenter

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.errang.com.poems.books.model.Book
import app.errang.com.poems.books.model.BookParser
import app.errang.com.poems.books.model.BookViewDetail
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.TokenStore
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import org.json.JSONObject

/**
 * 典籍阅读页 Presenter（jadx 蓝本：books/c/b/a.java）。
 */
class BookDetailPresenter(private val view: View) {

    /** 原 books/c/c/a.java：阅读页回调。 */
    interface View {
        /** 原 a(Book)：典籍详情加载完成。 */
        fun showBook(book: Book)

        /** 原 a(BookViewDetail)：章节加载完成。 */
        fun showChapter(detail: BookViewDetail)

        /** 原 a(String,String)：提示文案 + 动作标记。 */
        fun onMessage(message: String, action: String?)

        /** 原 a(boolean,boolean)：收藏结果（是否加入、是否成功）。 */
        fun onFavoriteResult(add: Boolean, success: Boolean)
    }

    /** 原 a(Context,int)：加载典籍详情。 */
    fun loadBook(context: Context, id: Int) {
        LoadingUtils.show(context)
        val app = context.applicationContext
        Thread {
            try {
                val json = request(app, "/api/book/detail", mapOf("id" to id.toString()))
                AppLog.d("result", "典籍详情 result: $json")
                val book = BookParser.parseBook(json)
                post { view.showBook(book) }
            } catch (t: Throwable) {
                AppLog.e("result", "典籍详情失败: $t")
                post { view.onMessage(t.message ?: "加载失败", "") }
            }
        }.start()
    }

    /** 原 b(Context,int)：加载章节；id == -1 表示前言（本地构造）。 */
    fun loadChapter(context: Context, id: Int) {
        LoadingUtils.show(context)
        if (id == -1) {
            val detail = BookViewDetail()
            detail.isMutiPage = false
            detail.isFanYiLoaded = true
            detail.isShangXiLoaded = true
            detail.bookView = app.errang.com.poems.books.model.BookView().apply {
                this.id = id
                nameStr = "前言"
            }
            view.showChapter(detail)
            return
        }
        val app = context.applicationContext
        Thread {
            try {
                val json = request(app, "/api/book/chapter", mapOf("id" to id.toString()))
                AppLog.d("result", "典籍章节详情 result: $json")
                post { view.showChapter(BookParser.parseChapter(json)) }
            } catch (t: Throwable) {
                AppLog.e("result", "典籍章节失败: $t")
                post { view.onMessage(t.message ?: "加载失败", "") }
            }
        }.start()
    }

    /** 原 a(Context,FavoriteItem)：加入收藏（原实现同步写库）。 */
    fun addFavorite(context: Context, item: FavoriteItem) {
        LoadingUtils.show(context)
        val result = FavoriteRepository(context).insert(item)
        view.onFavoriteResult(true, result)
    }

    /** 原 b(Context,FavoriteItem)：取消收藏。 */
    fun removeFavorite(context: Context, item: FavoriteItem) {
        LoadingUtils.show(context)
        val result = FavoriteRepository(context).deleteFavorite(item)
        view.onFavoriteResult(false, result)
    }

    private fun request(app: Context, path: String, fields: Map<String, String>): JSONObject {
        PoetryApi.auth = TokenStore.session(app)
        val adapter = LegacyAdapter(PoetryApi(HttpTransport()), SentenceFilterEntry.scope(app))
        return adapter.handle(path, fields)
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }
}
