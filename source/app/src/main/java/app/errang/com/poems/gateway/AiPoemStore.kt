package app.errang.com.poems.gateway

import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 「在线搜索」AI 诗文本地仓：
 * - save：AI 返回的诗文生成 ai:{key} 编号并持久化（内存 + filesDir/ai_poems/{key}.json）；
 * - find：详情路由（LegacyAdapter.detail 的 ai: 前缀）与收藏列表点开时读取；
 * - parseAiPoem：从 AI 回答提取 名称/作者/原文 三段（提示词已限定格式，这里做容错）。
 *
 * 无 Android 依赖（目录由 UI 侧注入），JVM 自测可全覆盖。
 */
object AiPoemStore {
    private val CACHE = ConcurrentHashMap<String, JSONObject>()
    private val SEQ = AtomicLong(System.currentTimeMillis())

    @Volatile
    private var dir: File? = null

    /** 由 UI 侧（SearchEntry/FavoriteEntry/DictionaryEntry）注入持久化目录。 */
    @JvmStatic
    fun persistTo(folder: File?) {
        if (folder == null) return
        try {
            folder.mkdirs()
            dir = folder
        } catch (ignored: Throwable) {
            // 目录不可用时仅内存可用。
        }
    }

    /** 保存一首 AI 诗文，返回带 idKey（ai:xxx）的 poem JSON（含 title/author/content）。 */
    @JvmStatic
    fun save(title: String?, author: String?, content: String?): JSONObject {
        val key = "ai:" + SEQ.incrementAndGet().toString(36)
        val poem = JSONObject()
        try {
            poem.put("id", 0L)
            poem.put("idKey", key)
            poem.put("title", title ?: "")
            poem.put("author", author ?: "")
            poem.put("content", content ?: "")
            poem.put("dynasty", "")
            poem.put("type", "诗")
        } catch (ignored: Throwable) {
            // org.json 不抛出实际异常。
        }
        CACHE.put(key, poem)
        val folder = dir
        if (folder != null) {
            try {
                val out = FileOutputStream(File(folder, key.substring(3) + ".json"))
                try {
                    out.write(poem.toString().toByteArray(Charset.forName("UTF-8")))
                } finally {
                    out.close()
                }
            } catch (ignored: IOException) {
                // 写盘失败时内存仍可用，本进程内不失效。
            }
        }
        return poem
    }

    /** 读回 ai:{key} 的诗文；本地缓存与磁盘都没有时返回 null。 */
    @JvmStatic
    fun find(idKey: String?): JSONObject? {
        if (idKey == null || !idKey.startsWith("ai:")) return null
        val cached = CACHE[idKey]
        if (cached != null) return cached
        val folder = dir ?: return null
        val file = File(folder, idKey.substring(3) + ".json")
        if (!file.isFile) return null
        return try {
            val input = FileInputStream(file)
            try {
                val buffer = ByteArray(file.length().toInt())
                var read = 0
                while (read < buffer.size) {
                    val n = input.read(buffer, read, buffer.size - read)
                    if (n < 0) break
                    read += n
                }
                val poem = JSONObject(String(buffer, 0, read, Charset.forName("UTF-8")))
                CACHE.put(idKey, poem)
                poem
            } finally {
                input.close()
            }
        } catch (unavailable: Throwable) {
            null
        }
    }

    /**
     * 解析 AI 回答（提示词要求“名称：/作者：/原文：”三段）。
     * 容错：Markdown 标记、书名号、括号朝代、中英冒号；名称缺失用 fallbackTitle。
     */
    @JvmStatic
    fun parseAiPoem(answer: String?, fallbackTitle: String?): JSONObject? {
        if (answer == null) return null
        val text = clean(answer)
        var name = ""
        var author = ""
        var content: String

        val contentAt = indexOfLabel(text, "原文")
        if (contentAt >= 0) {
            content = text.substring(contentAt).trim()
            val head = text.substring(0, contentAt)
            name = afterLabel(head, "名称", "诗名", "诗题", "题目")
            author = afterLabel(head, "作者")
        } else {
            // 无“原文”标签：先排除拒答话术，再整段当原文，头几行找名称/作者。
            if (text.contains("无法") || text.contains("抱歉") || text.contains("未找到")
                || text.contains("没有找到") || text.contains("不能")
            ) return null
            val lines = text.split("\n".toRegex())
            for (line in lines) {
                if (name.isEmpty()) name = afterLabel(line, "名称", "诗名", "诗题", "题目")
                if (author.isEmpty()) author = afterLabel(line, "作者")
            }
            content = text.trim()
            if (content.length < 10) return null
        }
        name = stripBook(name)
        author = stripParen(author)
        content = stripMd(content.replaceFirst("^[:：\\s]*".toRegex(), ""))
        if (name.isEmpty()) name = stripBook(clean(fallbackTitle ?: ""))
        if (content.isEmpty() || name.isEmpty()) return null
        val poem = JSONObject()
        return try {
            poem.put("title", name)
            poem.put("author", author)
            poem.put("content", content)
            poem
        } catch (ignored: Throwable) {
            null
        }
    }

    /** “原文”标签位置（含其后冒号）。 */
    private fun indexOfLabel(text: String, label: String): Int {
        val at = text.indexOf(label)
        if (at < 0) return -1
        var after = at + label.length
        while (after < text.length
            && (text[after] == '：' || text[after] == ':' || text[after] == ' ')
        ) after++
        return after
    }

    /** head 中“标签：值”取值（任一别名命中）；值截至行尾/下一个标签。 */
    private fun afterLabel(head: String, vararg labels: String): String {
        for (label in labels) {
            val at = head.indexOf(label)
            if (at < 0) continue
            var value = at + label.length
            while (value < head.length
                && (head[value] == '：' || head[value] == ':' || head[value] == ' ')
            ) value++
            var end = head.length
            for (stop in arrayOf("\n作者", "\n名称", "\n诗名", "\n诗题", "\n题目", "\n原文")) {
                val stopAt = head.indexOf(stop, value)
                if (stopAt >= 0 && stopAt < end) end = stopAt
            }
            val value0 = head.substring(value, end).trim()
            if (value0.isNotEmpty()) return value0
        }
        return ""
    }

    /** 去书名号《》。 */
    private fun stripBook(value: String): String {
        var out = value.trim()
        if (out.startsWith("《") && out.endsWith("》") && out.length > 2) {
            out = out.substring(1, out.length - 1)
        }
        return out.trim()
    }

    /** 去“（唐）”式括号朝代。 */
    private fun stripParen(value: String): String {
        var out = value.trim()
        val open = out.indexOf('（')
        if (open > 0 && out.endsWith("）")) out = out.substring(0, open).trim()
        return out
    }

    /** 去 Markdown 残留标记（** # > 等）。 */
    private fun stripMd(value: String): String {
        return value.replace("**", "").replace("##", "").replace("#", "")
            .replace("> ", "").trim()
    }

    private fun clean(value: String): String {
        return value.replace("\r\n", "\n").replace("\r", "\n").trim()
    }
}
