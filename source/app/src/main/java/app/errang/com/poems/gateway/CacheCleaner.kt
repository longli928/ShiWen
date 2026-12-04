package app.errang.com.poems.gateway

import android.content.Context
import android.os.Environment
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * v129：真实缓存统计与清理（替换原 app/a 的 d()/e()——原实现只扫 /sdcard/Poems/cache，
 * 新网关时代该目录不再写入，设置页恒显示「很干净」）。
 *
 * 范围（用户确认三项全部）：
 *  1. 内部 cache：context.getCacheDir()（含 Glide 图片缓存 image_manager_disk_cache，上限 250MB，大头）；
 *  2. 外部 cache：context.getExternalCacheDir()（Android/data/.../cache，可能为 null）；
 *  3. 旧缓存根：/sdcard/Poems/cache/（shareCache/audioCache/tempCache/ginbyadot 锁屏壁纸缓存，均可再生）。
 * 不动：filesDir（AI 诗文库存 ai_poems）、收藏库 p.db、锁屏壁纸 files 目录、海报输出 Pictures/shiwen。
 *
 * 约定：size 为 0 时返回 "0"（设置页 x() 按此显示「很干净」），非零返回与原 a(D) 同款格式。
 *
 * 注入点：app/errang/com/poems/app/a.smali（invoke-static size / clear）。
 */
object CacheCleaner {

    /** 缓存大小文本；0 返回 "0"。在主线程调用（设置页 onCreate），仅做文件树求和。 */
    @JvmStatic
    fun size(context: Context): String {
        var total = 0L
        for (dir in dirs(context)) {
            total += dirSize(dir)
        }
        if (total <= 0L) return "0"
        return format(total.toDouble())
    }

    /** 清空三个缓存目录的内容（目录本身保留）；返回是否全部成功。后台线程调用（e$2 的 IO 调度器）。 */
    @JvmStatic
    fun clear(context: Context): Boolean {
        var ok = true
        for (dir in dirs(context)) {
            if (!deleteContents(dir)) ok = false
        }
        return ok
    }

    private fun dirs(context: Context): List<File> {
        val list = ArrayList<File>()
        try {
            val internal = context.cacheDir
            if (internal != null) list.add(internal)
        } catch (ignored: Throwable) {
            // 取不到时跳过该目录。
        }
        try {
            val external = context.getExternalCacheDir()
            if (external != null) list.add(external)
        } catch (ignored: Throwable) {
            // 无外部存储时为 null。
        }
        try {
            val legacy = File(Environment.getExternalStorageDirectory(), "Poems/cache")
            if (legacy.exists()) list.add(legacy)
        } catch (ignored: Throwable) {
            // 旧目录不可达时跳过（targetSdk 28 走 legacy 存储，正常可达）。
        }
        return list
    }

    private fun dirSize(dir: File): Long {
        var total = 0L
        try {
            val children = dir.listFiles() ?: return 0L
            for (child in children) {
                total += if (child.isDirectory) dirSize(child) else child.length()
            }
        } catch (ignored: Throwable) {
            // 单目录统计失败按 0 计。
        }
        return total
    }

    /** 删除目录内容（不动目录本身）。Glide 的 DiskLruCache 目录被清后按缺失重建，为 clearDiskCache 同款效果。 */
    private fun deleteContents(dir: File): Boolean {
        var ok = true
        try {
            val children = dir.listFiles() ?: return true
            for (child in children) {
                if (!deleteTree(child)) ok = false
            }
        } catch (ignored: Throwable) {
            return false
        }
        return ok
    }

    private fun deleteTree(file: File): Boolean {
        return try {
            if (file.isDirectory) {
                val children = file.listFiles()
                if (children != null) {
                    for (child in children) {
                        deleteTree(child)
                    }
                }
            }
            file.delete()
        } catch (ignored: Throwable) {
            false
        }
    }

    /** 与原 app/a.a(D) 同款格式化：Byte(s)/KB/MB/GB，两位小数。 */
    private fun format(value: Double): String {
        val kb = value / 1024.0
        if (kb < 1.0) return trim(value) + "Byte(s)"
        val mb = kb / 1024.0
        if (mb < 1.0) return trim(kb) + "KB"
        val gb = mb / 1024.0
        if (gb < 1.0) return trim(mb) + "MB"
        return trim(gb) + "GB"
    }

    private fun trim(value: Double): String {
        return BigDecimal(value.toString())
            .setScale(2, RoundingMode.HALF_UP).toPlainString()
    }
}
