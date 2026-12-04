package app.errang.com.poems.core.app

import android.os.Environment

/**
 * 应用缓存路径（jadx 蓝本：app/errang/com/poems/app/a.java）。
 *
 * 路径常量与原实现完全一致，原位覆盖升级时旧缓存仍可命中。
 * 缓存统计与清理由 [app.errang.com.poems.gateway.CacheCleaner] 负责（v129 起），
 * 旧 a.java 里的 formatSize/copy/delete/writeString/锁屏壁纸缓存等方法已随之退役。
 */
object AppCache {

    private val rootDir: String = Environment.getExternalStorageDirectory().toString() + "/Poems/"
    val cacheDir: String = rootDir + "cache/"
    val audioCacheDir: String = cacheDir + "audioCache/"
}
