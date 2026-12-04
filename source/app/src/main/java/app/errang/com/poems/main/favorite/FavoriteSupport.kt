package app.errang.com.poems.main.favorite

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import app.errang.com.poems.books.activity.BookDetailHorienActivity
import app.errang.com.poems.books.activity.BookDetailVerticalActivity
import app.errang.com.poems.books.model.BookParser
import app.errang.com.poems.app.MyApplication
import app.errang.com.poems.core.image.BitmapLoader
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.data.db.FavoriteDbHelper
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.AiPoemStore
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.LoginEntry
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.poems.activity.PoemDetailVerticalActivity
import app.errang.com.poems.poems.activity.PoemdetailHorienActivity
import app.errang.com.poems.poems.model.PoemParser
import app.zengpu.com.utilskit.utils.PinyinUtils
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R
import org.json.JSONObject

/**
 * 收藏链路公共支撑（原网关 FavoriteEntry 的直调化）。
 *
 * 覆盖：type=3 本地收藏的查询/删除/清空、ai:/cp: 详情打开、详情页收藏 type 调整、
 * 诗文详情 JSON 统一打开入口（替代 fastjson 反射组装）。
 */
object FavoriteSupport {

    /** 读本地诗文收藏（type=3）：name/author/cont/type_id_str，新插入在前。 */
    @JvmStatic
    fun queryLocalPoems(context: Context): List<FavoriteItem> {
        val rows = ArrayList<FavoriteItem>()
        try {
            val helper = FavoriteDbHelper(context)
            helper.readableDatabase.use { db ->
                db.rawQuery(
                    "SELECT name,author,cont,type_id_str FROM Favorite WHERE type=3 ORDER BY id DESC",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val item = FavoriteItem()
                        item.name = cursor.getString(0)
                        item.author = cursor.getString(1)
                        item.cont = cursor.getString(2)
                        item.typeIdStr = cursor.getString(3)
                        item.type = 3
                        rows.add(item)
                    }
                }
            }
            helper.close()
        } catch (_: Throwable) {
            // 读失败按空处理。
        }
        return rows
    }

    /** 删本地诗文收藏（type=3）：idKey 为空时全删。 */
    @JvmStatic
    fun deleteLocalPoems(context: Context, idKey: String?) {
        try {
            val helper = FavoriteDbHelper(context)
            if (idKey.isNullOrEmpty()) {
                helper.writableDatabase.delete("Favorite", "type=3", null)
            } else {
                helper.writableDatabase.delete(
                    "Favorite",
                    "type=3 and type_id_str=?",
                    arrayOf(idKey)
                )
            }
            helper.close()
        } catch (_: Throwable) {
            // 删失败下次仍显示，用户可再删。
        }
    }

    /** 清空 type=3 本地收藏。 */
    @JvmStatic
    fun clearLocalFavorites(context: Context) {
        deleteLocalPoems(context, null)
    }

    /** 详情页 buildFavoriteItem 返回前调整：AI 收藏或未登录一律落 type=3（本地收藏）。 */
    @JvmStatic
    fun adjustLocalFavorite(item: FavoriteItem?) {
        if (item == null) return
        val idKey = item.typeIdStr
        if (idKey != null && idKey.startsWith("ai:")) {
            item.type = 3
            return
        }
        if (TokenStore.token(null).isEmpty()) {
            item.type = 3
            return
        }
        // 云端条目的本地键统一为 cp:<新站诗文 id>，与 GET /favorites 的 poemId 对齐。
        if (item.type == 1 && !idKey.isNullOrEmpty() && !idKey.startsWith("cp:")) {
            item.typeIdStr = "cp:$idKey"
        }
    }

    /** 收藏条目的云端 poemId（cp: 前缀去掉后的纯数字串）；无法解析时返回 null。 */
    @JvmStatic
    fun cloudPoemId(item: FavoriteItem?): String? {
        val raw = item?.typeIdStr?.trim().orEmpty()
        val id = if (raw.startsWith("cp:")) raw.substring(3) else raw
        return id.takeIf { it.isNotEmpty() && it.all { ch -> ch in '0'..'9' } }
    }

    /**
     * 上报云端收藏（POST /favorites）。仅登录态、type=1 且能解析 poemId 时调用；阻塞调用，
     * 必须在后台线程执行。失败只影响云端，本地收藏保留并提示原因。
     */
    @JvmStatic
    fun pushCloudFavorite(context: Context?, item: FavoriteItem?) {
        if (item == null || item.type != 1) return
        val app = (context ?: MyApplication.context()).applicationContext
        if (TokenStore.token(app).isEmpty()) return
        val poemId = cloudPoemId(item) ?: return
        try {
            PoetryApi.auth = TokenStore.session(app)
            PoetryApi(HttpTransport()).addFavorite(poemId, item.name, item.author, item.dynasty)
        } catch (failure: Throwable) {
            showToast(app, "已收藏到本地，云端同步失败：" + PoetryApi.userMessage(failure))
        }
    }

    /**
     * 取消云端收藏（DELETE /favorites/{poemId}）。阻塞调用，必须在后台线程执行。
     * 未登录、type≠1 或 poemId 无法解析时静默跳过。
     */
    @JvmStatic
    fun deleteCloudFavorite(context: Context?, item: FavoriteItem?) {
        if (item == null || item.type != 1) return
        val app = (context ?: MyApplication.context()).applicationContext
        if (TokenStore.token(app).isEmpty()) return
        val poemId = cloudPoemId(item) ?: return
        try {
            PoetryApi.auth = TokenStore.session(app)
            PoetryApi(HttpTransport()).removeFavorite(poemId)
            showToast(app, "已同步删除云端收藏")
        } catch (failure: Throwable) {
            showToast(app, PoetryApi.userMessage(failure))
        }
    }

    private fun showToast(context: Context, text: String) {
        Handler(Looper.getMainLooper()).post { ToastUtils.show(context, text) }
    }

    /** 按 idKey（ai:/cp:）打开诗文详情：ai: 读本地仓，cp: 后台取新站详情再打开。 */
    @JvmStatic
    fun openLocalPoem(context: Context, idKey: String?) {
        val key = idKey?.trim().orEmpty()
        val activity = context as? AppCompatActivity ?: return
        if (key.startsWith("ai:")) {
            val saved = AiPoemStore.find(key)
            if (saved == null) {
                ToastUtils.show(activity, "该诗文为 AI 在线搜索的本地数据，已失效或被清理，无法打开。")
                return
            }
            openPoemDetail(activity, saved)
            return
        }
        if (!key.startsWith("cp:")) {
            ToastUtils.show(activity, "此条收藏已失效。")
            return
        }
        ToastUtils.show(activity, "正在打开诗文…")
        Thread({
            try {
                PoetryApi.auth = TokenStore.session(activity.applicationContext)
                val id = key.substring(3).toLongOrNull()
                if (id == null) {
                    activity.runOnUiThread {
                        ToastUtils.show(activity, "打开诗文详情失败，请重试。")
                    }
                } else {
                    val poem = PoetryApi(HttpTransport()).poem(id)
                    activity.runOnUiThread { openPoemDetail(activity, poem) }
                }
            } catch (_: Throwable) {
                activity.runOnUiThread {
                    ToastUtils.show(activity, "打开诗文详情失败，请重试。")
                }
            }
        }, "favorite-open-local").start()
    }

    /** 组装 Poem（LegacyAdapter.detailPayload + PoemParser）并按排版方向打开详情页。 */
    @JvmStatic
    fun openPoemDetail(activity: AppCompatActivity, poemSaved: JSONObject) {
        openPoemDetail(activity, poemSaved, null)
    }

    @JvmStatic
    fun openPoemDetail(activity: AppCompatActivity, poemSaved: JSONObject, sharedView: View?) {
        try {
            val poem = PoemParser.parseDetail(LegacyAdapter.detailPayload(poemSaved))
            if (poem == null) {
                ToastUtils.show(activity, "打开诗文详情失败，请重试。")
                return
            }
            val pairs = if (sharedView == null) {
                emptyArray<Pair<View, String>>()
            } else {
                arrayOf<Pair<View, String>>(
                    Pair(sharedView, activity.getString(R.string.transition_string_poem_name))
                )
            }
            if (ReadSettings.isVertical) {
                PoemDetailVerticalActivity.start(activity, poem, pairs)
            } else {
                PoemdetailHorienActivity.start(activity, poem, pairs)
            }
        } catch (_: Throwable) {
            ToastUtils.show(activity, "打开诗文详情失败，请重试。")
        }
    }

    /** type=2 典籍收藏：后台取章节详情，按排版方向打开典籍详情页。 */
    @JvmStatic
    fun openBookDetail(activity: AppCompatActivity, item: FavoriteItem, sharedView: View) {
        val chapterId = item.typeId
        if (chapterId <= 0) {
            ToastUtils.show(activity, "打开典籍详情失败，请重试。")
            return
        }
        Thread({
            try {
                PoetryApi.auth = TokenStore.session(activity.applicationContext)
                val adapter = LegacyAdapter(PoetryApi(HttpTransport()))
                val payload = adapter.handle("/book/chapter", mapOf("id" to chapterId.toString()))
                val bookView = BookParser.parseChapter(payload).bookView
                activity.runOnUiThread {
                    if (bookView == null) {
                        ToastUtils.show(activity, "打开典籍详情失败，请重试。")
                        return@runOnUiThread
                    }
                    if (ReadSettings.isVertical) {
                        BookDetailVerticalActivity.start(activity, bookView, sharedView)
                    } else {
                        BookDetailHorienActivity.start(activity, bookView, sharedView)
                    }
                }
            } catch (_: Throwable) {
                activity.runOnUiThread {
                    ToastUtils.show(activity, "打开典籍详情失败，请重试。")
                }
            }
        }, "favorite-open-book").start()
    }

    /**
     * 统一 UI 字体：复用 [LoginEntry.appFont] 的进程内缓存（启动时 FontGlobal 已解析过一次）。
     *
     * v317：原实现每次 createFromAsset 都会重新解析整个 TTF；收藏页 3 个 Tab 打开时同步解析 4 次
     * （本地 Tab 在 onCreateView/onViewCreated 各一次），主线程被卡住，抽屉收起动画只播一两帧就冻结。
     */
    @JvmStatic
    fun appFont(context: Context): Typeface = LoginEntry.appFont(context) ?: Typeface.SERIF

    /** 收藏条目预览：去换行/全角空格后截断。 */
    @JvmStatic
    fun preview(cont: String?): String {
        val flat = (cont ?: "").replace("\n", " ").replace("\u3000", "")
        return if (flat.length > 40) flat.substring(0, 40) + "…" else flat
    }

    /** v315：收藏条目与诗文列表共用布局后，按作者名加载同一图床头像。 */
    @JvmStatic
    fun bindAuthorHeader(view: ImageView, author: String?) {
        val name = author.orEmpty()
        if (name.isEmpty()) {
            view.tag = null
            view.setImageResource(R.mipmap.ic_launcher)
            return
        }
        val url = "https://oss.guwendao.net/authorImg300/" +
            PinyinUtils.convert(name).lowercase() + ".jpg"
        view.tag = url
        view.setImageResource(R.mipmap.ic_launcher)
        BitmapLoader.load(
            url,
            onSuccess = { bitmap -> if (view.tag == url) view.setImageBitmap(bitmap) },
            onFailure = { if (view.tag == url) view.setImageResource(R.mipmap.ic_launcher) }
        )
    }
}
