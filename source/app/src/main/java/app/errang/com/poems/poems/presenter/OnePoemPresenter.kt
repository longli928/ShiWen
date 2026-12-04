package app.errang.com.poems.poems.presenter

import android.app.DownloadManager
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.MimeTypeMap
import app.errang.com.poems.core.app.AppCache
import app.errang.com.poems.data.db.AssetsDatabaseHelper
import app.errang.com.poems.data.db.FavoriteRepository
import app.errang.com.poems.data.model.FavoriteItem
import app.errang.com.poems.gateway.HttpTransport
import app.errang.com.poems.gateway.LegacyAdapter
import app.errang.com.poems.gateway.PoetryApi
import app.errang.com.poems.gateway.SentenceFilterEntry
import app.errang.com.poems.gateway.SplashPrefetch
import app.errang.com.poems.gateway.TokenStore
import app.errang.com.poems.main.favorite.FavoriteSupport
import app.errang.com.poems.poems.model.Poem
import app.errang.com.poems.poems.model.PoemParser
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.LoadingUtils
import org.json.JSONObject
import java.io.File
import java.util.Random

/**
 * 「一首」页 Presenter（jadx 蓝本：app/errang/com/poems/poems/c/b/a.java）。
 *
 * 原实现：RxJava + fastjson + 旧 gswapi；重写版：后台线程 + org.json + 网关
 * [LegacyAdapter]（返回同形状 JSON，字段与旧接口一致）。
 */
class OnePoemPresenter(private val view: View) {

    /** 原 c/c/c.java：页面回调。 */
    interface View {
        /** 原 a(Poem)：加载成功。 */
        fun showPoem(poem: Poem)

        /** 原 a(String,boolean,String)：提示文案 + 是否失败。 */
        fun onMessage(message: String, failed: Boolean, action: String?)

        /** 原 a(boolean,int,String)：音频下载进度。 */
        fun onAudioProgress(success: Boolean, progress: Int, path: String?)

        /** 原 a(boolean,boolean)：收藏结果（成功与否、当前是否已收藏）。 */
        fun onFavoriteResult(success: Boolean, exists: Boolean)
    }

    private fun isAudioCached(key: String): Boolean {
        val file = Base64.encodeToString(key.toByteArray(), Base64.NO_WRAP) + ".mp3"
        return File(AppCache.audioCacheDir + file).exists()
    }

    /** 原 a(Context,FavoriteItem)：加入收藏（登录态随后台线程上报 POST /favorites，不阻塞本地结果）。 */
    fun addFavorite(context: Context, item: FavoriteItem) {
        LoadingUtils.show(context)
        Thread {
            val result = FavoriteRepository(context).insert(item)
            post { view.onFavoriteResult(true, result) }
            if (result) Thread { FavoriteSupport.pushCloudFavorite(context, item) }.start()
        }.start()
    }

    /** 原 b(Context,FavoriteItem)：取消收藏（登录态随后台线程删云端 DELETE /favorites/{poemId}）。 */
    fun removeFavorite(context: Context, item: FavoriteItem) {
        LoadingUtils.show(context)
        Thread {
            val result = FavoriteRepository(context).deleteFavorite(item)
            post { view.onFavoriteResult(false, result) }
            if (result) Thread { FavoriteSupport.deleteCloudFavorite(context, item) }.start()
        }.start()
    }

    /** 原 a(Context,String,String)：朗读音频下载（已缓存直接成功）。 */
    fun downloadAudio(context: Context, url: String, key: String) {
        val path = AppCache.audioCacheDir + (Base64.encodeToString(key.toByteArray(), Base64.NO_WRAP) + ".mp3")
        if (isAudioCached(key)) {
            view.onAudioProgress(true, 100, path)
            return
        }
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url))
        request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE)
        request.setAllowedOverRoaming(true)
        request.setMimeType(
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(MimeTypeMap.getFileExtensionFromUrl(url))
        )
        @Suppress("DEPRECATION")
        request.setShowRunningNotification(false)
        @Suppress("DEPRECATION")
        request.setVisibleInDownloadsUi(false)
        File(AppCache.cacheDir).let { if (!it.exists()) it.mkdir() }
        File(AppCache.audioCacheDir).let { if (!it.exists()) it.mkdir() }
        request.setDestinationUri(Uri.fromFile(File(path)))
        val downloadId = downloadManager.enqueue(request)
        context.contentResolver.registerContentObserver(
            Uri.parse("content://downloads/my_downloads"), true,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    val query = DownloadManager.Query().setFilterById(downloadId)
                    val cursor = downloadManager.query(query)
                    if (cursor != null && cursor.moveToFirst()) {
                        cursor.use {
                            val status = it.getInt(it.getColumnIndex("status"))
                            val total = it.getInt(it.getColumnIndex("total_size"))
                            val progress = if (total > 0) {
                                it.getInt(it.getColumnIndex("bytes_so_far")) * 100 / total
                            } else 0
                            if (status != 4) {
                                if (status == 8) {
                                    view.onAudioProgress(true, 100, path)
                                    context.contentResolver.unregisterContentObserver(this)
                                } else if (status == 16) {
                                    view.onAudioProgress(false, progress, "下载失败")
                                    downloadManager.remove(downloadId)
                                }
                            }
                            view.onAudioProgress(false, progress, null)
                        }
                        return
                    }
                    view.onAudioProgress(false, 0, "下载失败")
                    downloadManager.remove(downloadId)
                    context.contentResolver.unregisterContentObserver(this)
                }
            })
    }

    /**
     * 原 a(String,String,a.b)：拉取诗文详情。
     * 「一首」用 pon.db 随机 shiIDnew 但详情走新站随机接口；「一文」走 cp:random:article。
     */
    fun loadPoem(context: Context, id: String, type: String, ponDb: AssetsDatabaseHelper?) {
        val app = context.applicationContext
        var key = id
        val random = Random()
        if (type == TYPE_POEM && ponDb != null) {
            key = ponDb.findShiIdNewById(random.nextInt(11400), "onePoem") ?: key
        }
        // oneArticle 表里存的是新站 hash（无法用旧详情接口按 hash 取回），
        // 新站提供等效的随机古文接口 cp:random:article（论语），语义与「一文」一致。
        val requestKey = when (type) {
            TYPE_POEM -> "cp:random:poem"
            TYPE_ARTICLE -> "cp:random:article"
            else -> key
        }
        Thread {
            try {
                var json: String? = if (type == TYPE_POEM) SplashPrefetch.take(app) else null
                if (json == null) {
                    PoetryApi.auth = TokenStore.session(app)
                    val adapter = LegacyAdapter(
                        PoetryApi(HttpTransport()),
                        SentenceFilterEntry.scope(app)
                    )
                    val fields = HashMap<String, String>()
                    fields["id"] = requestKey
                    json = adapter.handle("/api/shiwen/detail", fields).toString()
                }
                AppLog.d("result", "诗文详情 result: $json")
                val poem = PoemParser.parseDetail(JSONObject(json))
                if (poem != null) post { view.showPoem(poem) }
                else post { view.onMessage("加载失败", true, "") }
            } catch (t: Throwable) {
                AppLog.e("result", "诗文详情失败: $t")
                post { view.onMessage(t.message ?: "加载失败", true, "") }
            }
        }.start()
    }

    private fun post(block: () -> Unit) {
        Handler(Looper.getMainLooper()).post(block)
    }

    companion object {
        const val TYPE_POEM = "onePoem"
        const val TYPE_ARTICLE = "oneArticle"
    }
}
