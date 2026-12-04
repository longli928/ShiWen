package app.errang.com.poems.gateway

import android.util.Log
import app.zengpu.com.utilskit.utils.PinyinUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.ArrayList
import java.util.Collections
import java.util.LinkedHashSet
import java.util.Random
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/** 把旧版七类请求转换成新站请求及原界面能读取的数据。 */
class LegacyAdapter @JvmOverloads constructor(
    private val api: PoetryApi,
    private val sentenceScope: SentenceScope? = null
) {

    /** 章句的朝代/体裁过滤来源（App 侧注入本地筛选偏好；JVM 自测可假注入）。 */
    interface SentenceScope {
        fun dynasty(): String?
        fun type(): String?
    }

    @Throws(IOException::class)
    fun handle(path: String, fields: Map<String, String>?): JSONObject {
        // v65bb：旧 aspx 路径全量更名为语义路由（App 侧注解同步替换，两端同源）。
        if (path.endsWith("/shiwen/list")) return poemList(fields!!)
        if (path.endsWith("/shiwen/detail")) return detail(value(fields!!, "id"))
        if (path.endsWith("/sentence/list")) return sentences(fields!!)
        if (path.endsWith("/search")) return search(fields!!)
        if (path.endsWith("/book/list")) return books(fields!!)
        if (path.endsWith("/book/detail")) return book(integer(fields!!, "id", "intid"))
        if (path.endsWith("/book/chapter")) return chapter(integer(fields!!, "id", "intid"))
        throw error("旧接口未适配，请更新到新版客户端。")
    }

    @Throws(IOException::class)
    private fun poemList(fields: Map<String, String>): JSONObject {
        val page = page(fields, "page")
        val dynasty = normalizeDynasty(value(fields, "c"))
        var type = value(fields, "xstr")
        if (type.isNotEmpty() && !POEM_TYPES.contains(type)) type = ""
        // 题材（t）为旧版标签，新 API 无对应字段：忽略，不再抛错，避免脏偏好导致白屏。
        val total: Int
        val mapped: JSONArray
        if (dynasty.isNotEmpty() || type.isNotEmpty()) {
            val data = api.poems(page, 20, dynasty, type, "")
            total = data.optInt("total")
            mapped = spreadByAuthor(poemRows(array(data, "poems")))
        } else {
            val window = browsePage(page, 0)
            total = window.optInt("total")
            mapped = poemRows(array(window, "poems"))
        }
        return PoetryApi.json("gushiwens", mapped, "total", total, "page", page)
    }

    /** 数据集开头有一段无题格言（无诗词名），进程内探测一次并整体跳过。 */
    private fun headSkip(): Int {
        if (headSkipRows >= 0) return headSkipRows
        synchronized(LegacyAdapter::class.java) {
            if (headSkipRows >= 0) return headSkipRows
            var scanned = 0
            var found = -1
            var page = 1
            while (page <= 12 && found < 0) {
                val data = api.poems(page, 100, "", "", "")
                lastTotal = data.optInt("total")
                val poems = array(data, "poems")
                for (i in 0 until poems.length()) {
                    val poem = poems.optJSONObject(i)
                    if (poem != null && text(poem, "title").isNotEmpty()) {
                        found = scanned + i
                        break
                    }
                }
                if (poems.length() == 0) break
                scanned += poems.length()
                page++
            }
            headSkipRows = if (found >= 0) found else 0
        }
        return headSkipRows
    }

    /** “不限”浏览：每个窗口跨库抽 20 个作者页（每页 25 首）共 500 行，
     *  窗口内洗牌加作者轮转后切成 20 行一页；首页请求换一批。
     *  v64: usage 区分调用方（0=诗文列表、1=章句默认页）——缓存键与洗牌种子异构，
     *  两个 tab 冷启动后不再是同一批诗词。
     *  v208: 数据集按作者成块（每 100 行≈1~2 位作者），原“连续 100 行窗口”只有少数
     *  几位作者，轮转后每页仍反复出现同一两人；改为跨库抽样，每页作者互不相同。 */
    @Throws(IOException::class)
    private fun browsePage(page: Int, usage: Int): JSONObject {
        val skip = headSkip()
        val logical = maxOf(0, (page - 1) * 20)
        val window = logical / WINDOW_ROWS
        if (page <= 1) reshuffle(usage) // 下拉刷新或重进首页：换一批
        val rows = shuffledWindow(window, usage)
        val offset = logical % WINDOW_ROWS
        val slice = JSONArray()
        var i = offset
        while (i < rows.length() && slice.length() < 20) {
            slice.put(rows[i])
            i++
        }
        return PoetryApi.json(
            "poems", slice,
            "total", maxOf(0, lastTotal - skip),
            "page", page
        )
    }

    /** 下拉刷新/重进首页：作废该用途的首页窗口缓存，下一批换新顺序。 */
    private fun reshuffle(usage: Int) {
        synchronized(WINDOW_CACHE) {
            refreshCount++
            WINDOW_CACHE.remove(cacheKey(0, usage))
        }
    }

    @Throws(IOException::class)
    private fun shuffledWindow(window: Int, usage: Int): JSONArray {
        synchronized(WINDOW_CACHE) {
            val cached = WINDOW_CACHE[cacheKey(window, usage)]
            if (cached != null) return cached
        }
        // 跨库抽页：stride 与总页数互质，cursor 递增即得到互不重复且相距很远的作者页，
        // 相邻窗口之间也不会重叠（同一份 500 行只在一个窗口内出现）。
        val totalPages = maxOf(1, (lastTotal + WINDOW_PAGE_SIZE - 1) / WINDOW_PAGE_SIZE)
        val stride = strideFor(totalPages)
        val pages = LinkedHashSet<Int>()
        var cursor = window.toLong() * WINDOW_PAGES
        var guard = 0
        while (pages.size < WINDOW_PAGES && guard < totalPages) {
            pages.add(1 + ((cursor * stride) % totalPages).toInt())
            cursor++
            guard++
        }
        val slots = arrayOfNulls<JSONArray>(pages.size)
        val latch = CountDownLatch(pages.size)
        val pool = Executors.newFixedThreadPool(minOf(6, maxOf(1, pages.size)))
        pages.forEachIndexed { index, sourcePage ->
            pool.execute {
                try {
                    slots[index] = array(api.poems(sourcePage, WINDOW_PAGE_SIZE, "", "", ""), "poems")
                } catch (t: Throwable) {
                    Log.e("GwPage", "窗口取页失败 page=$sourcePage: $t")
                    slots[index] = null
                } finally {
                    latch.countDown()
                }
            }
        }
        pool.shutdown()
        latch.await(20, TimeUnit.SECONDS)
        val windowRows = JSONArray()
        for (i in 0 until pages.size) {
            val poems = slots[i] ?: continue
            for (j in 0 until poems.length()) {
                val row = poems.optJSONObject(j) ?: continue
                if (row.optLong("id") < 1 || text(row, "title").isEmpty()) continue
                windowRows.put(row)
            }
        }
        if (windowRows.length() == 0) throw IOException("诗文列表加载失败，请稍后重试")
        val list = ArrayList<Any?>()
        for (j in 0 until windowRows.length()) list.add(windowRows[j])
        // 确定性种子：同一次浏览会话内来回翻页顺序不变；掺进程随机盐，冷启动换批；
        // v64 用途异构盐（诗文=SESSION_SALT、章句=SESSION_SALT*7919），两 tab 不同批；
        // 首页窗口再随刷新递增换种子（两个用途用不同质数步进）。
        var seed = window * 31L + 7L + SESSION_SALT * (if (usage == 0) 1L else 7919L)
        if (window == 0) seed += refreshCount * (if (usage == 0) 1000003L else 1000033L)
        Collections.shuffle(list, Random(seed))
        val spread = spreadByAuthor(JSONArray(list))
        synchronized(WINDOW_CACHE) {
            WINDOW_CACHE[cacheKey(window, usage)] = spread
        }
        return spread
    }

    @Throws(IOException::class)
    private fun detail(id: String): JSONObject {
        val poem: JSONObject
        if (id.startsWith("ai:")) {
            // 在线搜索（AI）保存的本地诗文：不走新 API，直接读本地仓。
            val local = AiPoemStore.find(id)
                ?: throw error("该诗文为 AI 在线搜索的本地数据，已失效或被清理，无法打开。")
            if (text(local, "content").isEmpty()) {
                throw error("该诗文为 AI 在线搜索的本地数据，已失效或被清理，无法打开。")
            }
            return detailPayload(local)
        }
        if ("cp:random:poem" == id) {
            poem = api.random("", "", "", "")
        } else if ("cp:random:article" == id) {
            poem = api.random("", "论语", "", "")
        } else if (id.startsWith("cp:")) {
            poem = api.poem(positive(id.substring(3)))
        } else {
            // v69：旧站裸编号翻译（LocalLookup 标题匹配）删除——用户确认无旧站时代收藏，
            // 新链路 ID 全部为 ai:/cp: 前缀；残留旧编号直接提示重搜。
            throw error("此条目使用旧站编号，无法直接对应新站。请按标题或作者重新搜索。")
        }
        requirePoem(poem)
        // AI（译文/注解/赏析）由详情页打开后 UI 层异步请求填充，数据请求即回、秒开详情。
        reportReading(poem)
        return detailPayload(poem)
    }

    /** 已登录时把阅读记录上报云端（异步、失败静默）；未登录完全不上报，公开阅读不受影响。 */
    private fun reportReading(poem: JSONObject) {
        if (!PoetryApi.hasToken()) return
        val id = poem.optLong("id")
        if (id <= 0) return
        reportHistoryInBackground(api, id.toString(), title(poem), text(poem, "author"), text(poem, "dynasty"))
    }

    @Throws(IOException::class)
    private fun search(fields: Map<String, String>): JSONObject {
        val page = page(fields, "page")
        val query = value(fields, "value")
        var type = value(fields, "type")
        if (query.isEmpty()) {
            return PoetryApi.json(
                "gushiwens", JSONArray(), "books", JSONArray(), "bookviews", JSONArray()
            )
        }
        if ("guwen" == type) return searchBooks(query, page)
        if ("title" != type && "author" != type) type = "all"
        val data = api.search(query, type, page, 20)
        return PoetryApi.json(
            "gushiwens", poemRows(array(data, "poems")), "books", JSONArray(),
            "bookviews", JSONArray(), "total", data.optInt("total"), "page", page
        )
    }

    @Throws(IOException::class)
    private fun sentences(fields: Map<String, String>): JSONObject {
        var page = page(fields, "p")
        val keyword = if (value(fields, "c").isEmpty()) "" else value(fields, "t")
        if (page >= 200) {
            // 旧 App 随机页用尽后固定发 210；回退随机页，保证还能继续刷新换批。
            page = 1 + Random().nextInt(150)
        }
        var data: JSONObject
        val filterKeyword = keyword
        val dynasty = normalizeDynasty(sentenceDynasty())
        val type = nz(sentenceType())
        if (dynasty.isNotEmpty() || type.isNotEmpty()) {
            // 章句筛选了朝代/体裁：走诗词列表接口，再按关键词（若有）本地摘句过滤。
            data = api.poems(page, 20, dynasty, type, "")
        } else if (keyword.isEmpty()) {
            // 默认章句页复用诗词的洗牌机制但用途异构（v64）：与诗文首页不同批。
            data = browsePage(page, 1)
        } else if (page <= 1) {
            // 关键词筛选后的下拉刷新：在结果前 20 页内轮换起点，翻页跟随起点保持连续。
            synchronized(LegacyAdapter::class.java) {
                refreshCount++
                sentenceKey = keyword
                sentenceBase = 1 + (refreshCount + SESSION_PAGE_JITTER) % 20
            }
            data = api.search(keyword, "content", sentenceBase, 20)
            if (sentenceBase > 1 && array(data, "poems").length() == 0) {
                sentenceBase = 1
                data = api.search(keyword, "content", 1, 20)
            }
        } else {
            val start = if (keyword == sentenceKey && sentenceBase > 1) sentenceBase + page - 1 else page
            data = api.search(keyword, "content", start, 20)
        }
        return PoetryApi.json(
            "mingjus", sentenceRows(array(data, "poems"), filterKeyword),
            "total", data.optInt("total"), "page", page
        )
    }

    private fun sentenceDynasty(): String {
        return try {
            if (sentenceScope == null) "" else nz(sentenceScope.dynasty())
        } catch (ignored: Throwable) {
            ""
        }
    }

    private fun sentenceType(): String {
        return try {
            if (sentenceScope == null) "" else nz(sentenceScope.type())
        } catch (ignored: Throwable) {
            ""
        }
    }
    @Throws(IOException::class)
    private fun books(fields: Map<String, String>): JSONObject {
        val result = JSONArray()
        if (page(fields, "p") > 1) return PoetryApi.json("books", result)
        val selected = value(fields, "type")
        // 1.3.2 典籍部别筛选值（经部/史部/子部/集部+诗类…）新站无对应分类：
        // 保留选择态但不抛错（防白屏，v181 同理）；无映射时退回全部分类。
        val mapped = when (selected) {
            "诗类" -> "诗经"
            "楚辞类" -> "楚辞"
            "论语类" -> "论语"
            "四书五经类" -> "四书五经"
            else -> if (selected.isNotEmpty() && !BOOK_TYPES.contains(selected)) "" else selected
        }
        val effective = mapped
        val categories = categoryArray(api.categories(), "types")
        for (i in BOOK_TYPES.indices) {
            if (effective.isNotEmpty() && effective != BOOK_TYPES[i]) continue
            for (j in 0 until categories.length()) {
                val category = categories.optJSONObject(j)
                if (category != null && BOOK_TYPES[i] == text(category, "name")
                    && category.optInt("poem_count", 1) > 0
                ) {
                    result.put(bookRow(i))
                    break
                }
            }
        }
        return PoetryApi.json("books", result)
    }

    @Throws(IOException::class)
    private fun book(id: Int): JSONObject {
        val index = bookIndex(id)
        val poems = allChapters(BOOK_TYPES[index])
        val chapters = JSONArray()
        for (i in 0 until poems.length()) {
            val poem = poems.optJSONObject(i)
            if (poem != null) chapters.put(chapterRow(poem, index, i + 1, false))
        }
        return PoetryApi.json(
            "tb_book", bookRow(index), "tb_bookviews", PoetryApi.json("bookviews", chapters),
            "tb_author", PoetryApi.json("nameStr", "", "cont", "", "pic", "")
        )
    }

    @Throws(IOException::class)
    private fun chapter(id: Int): JSONObject {
        if (id <= CHAPTER_BASE || id >= BOOK_BASE) {
            throw error("旧版古籍章节编号无法对应新站，请从新目录重新打开。")
        }
        val poem = api.poem((id - CHAPTER_BASE).toLong())
        requirePoem(poem)
        val index = BOOK_TYPES.indexOf(text(poem, "type"))
        if (index < 0) throw error("此条目不属于当前 API 的古籍分类。")
        // 新站章节接口不提供译文/赏析；返回说明性条目，保证底栏「注解/译文/赏析」功能项
        // 与原版一致可见（原版对无译文典籍会隐藏这三个入口）。
        reportReading(poem)
        return PoetryApi.json(
            "tb_bookview", chapterRow(poem, index, 0, true),
            "tb_fanyis", PoetryApi.json(
                "bvfanyis",
                note("译文说明", "新站暂未收录本篇章的白话译文与注解。")
            ),
            "tb_shangxis", PoetryApi.json(
                "bvshangxis",
                note("赏析", "新站暂未收录本篇章的赏析内容。")
            )
        )
    }

    @Throws(IOException::class)
    private fun searchBooks(query: String, page: Int): JSONObject {
        val books = JSONArray()
        val chapters = JSONArray()
        if (page == 1) {
            for (i in BOOK_TYPES.indices) {
                if (BOOK_TYPES[i].contains(query)) books.put(bookRow(i))
            }
        }
        // 古文搜索只遍历已公开的四类条目，避免把普通诗词伪装成古籍。
        val skip = (page - 1) * 20
        var matched = 0
        for (i in BOOK_TYPES.indices) {
            val items = allChapters(BOOK_TYPES[i])
            for (j in 0 until items.length()) {
                val poem = items.optJSONObject(j) ?: continue
                if (!text(poem, "title").contains(query) && !text(poem, "content").contains(query)) continue
                // v65：搜索结果携带正文——从搜索打开章节时原版渲染链 j.a(cont) 对空文本
                // 会显示“好像出问题了哦”，数据源 allChapters 本就有全文，直接带上。
                val current = matched
                matched++
                if (current >= skip && chapters.length() < 20) {
                    chapters.put(chapterRow(poem, i, j + 1, true))
                }
            }
        }
        return PoetryApi.json(
            "gushiwens", JSONArray(), "books", books, "bookviews", chapters, "total", matched
        )
    }

    @Throws(IOException::class)
    private fun allChapters(type: String): JSONArray {
        val result = JSONArray()
        for (page in 1..20) {
            val data = api.poems(page, 100, "", type, "")
            val rows = array(data, "poems")
            for (i in 0 until rows.length()) result.put(rows.opt(i))
            if (rows.length() == 0 || result.length() >= data.optInt("total", result.length())) {
                return result
            }
        }
        throw error("该分类目录超过当前客户端加载上限，请使用诗词搜索。")
    }

    @Throws(IOException::class)
    private fun bookIndex(id: Int): Int {
        if (id >= BOOK_BASE && id < BOOK_BASE + BOOK_TYPES.size) return id - BOOK_BASE
        // v69：旧版古籍编号翻译（LocalLookup 查 p.db 书名）删除——目录 ID 全部由本适配器
        // 以 BOOK_BASE+序号 发放，裸旧编号仅可能来自旧站时代数据（用户确认不存在）。
        throw error("旧版古籍编号无法对应新站目录，请从典籍分类重新选择。")
    }

    companion object {
        const val CHAPTER_BASE = 100000000
        const val BOOK_BASE = 200000000
        private val BOOK_TYPES = arrayOf("诗经", "楚辞", "论语", "四书五经")
        private val POEM_TYPES = arrayOf(
            "五言绝句", "七言绝句", "五言律诗", "七言律诗",
            "乐府诗", "宋词", "五代词", "元曲", "诗经", "楚辞", "论语", "四书五经", "其他",
            "唐诗", "五言古诗", "七言古诗", "蒙学",
            // 1.3.2 形式筛选原值（诗文页组1=朝代/组2=形式），透传新站 type 参数
            "诗", "词", "曲", "文言文"
        )
        private const val LOGIN_GUIDE = "请到「系统设置 → 账户与登录」中登录后使用。"
        private const val TRANSLATION_NOTE = "登录后此处自动生成 AI 白话译文；点注解区域可打开 AI 问答。" + LOGIN_GUIDE
        private const val ANALYSIS_NOTE = "登录后可在此查看 AI 赏析与创作背景。" + LOGIN_GUIDE

        /** 洗牌窗口缓存：键=窗口序号+用途偏移 → 打散后的行，最多保留 8 个窗口（双用途）。 */
        private val WINDOW_CACHE: LinkedHashMap<Int, JSONArray> =
            object : LinkedHashMap<Int, JSONArray>() {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, JSONArray>): Boolean {
                    return size > 8
                }
            }
        private var lastTotal = 0

        /** 每次首页请求递增，仅作用于首页窗口的洗牌种子。 */
        private var refreshCount = 0

        /** v61 进程级随机盐：冷启动后首页/章句的洗牌种子与关键词起点都不同（会话内保持稳定）。 */
        private val SESSION_SALT = System.nanoTime() or 1L

        /** v61 章句关键词起点抖动：冷启动即从随机页开始，不再每次都从第 1 页。 */
        private val SESSION_PAGE_JITTER = (SESSION_SALT % 20).toInt()

        /** 关键词章句的最近起点页，用于刷新换批、翻页连续。 */
        private var sentenceKey: String? = null
        private var sentenceBase = 1

        /** 数据集开头无题格言的跳过行数（-1=未探测）。 */
        private var headSkipRows = -1

        /** v208 洗牌窗口：500 行 = 20 个跨库作者页 × 每页 25 首，保证一页 20 行作者互不相同。 */
        private const val WINDOW_ROWS = 500
        private const val WINDOW_PAGES = 20
        private const val WINDOW_PAGE_SIZE = 25

        /** 取与总页数互质的步长，保证 cursor 递增时抽到的作者页互不重复。 */
        private fun strideFor(totalPages: Int): Long {
            val candidates = longArrayOf(173, 191, 211, 223, 233, 239, 241, 251)
            for (candidate in candidates) {
                if (gcd(candidate, totalPages.toLong()) == 1L) return candidate
            }
            return 1L
        }

        private fun gcd(a: Long, b: Long): Long {
            var x = a
            var y = b
            while (y != 0L) {
                val t = x % y
                x = y
                y = t
            }
            return x
        }

        /** v64 缓存键：usage*10000 隔离两个用途的窗口空间。 */
        private fun cacheKey(window: Int, usage: Int): Int = window + usage * 10000

        /** 同作者作品轮转交错，避免一页内连续刷屏；仅一位作者时保持原序。 */
        @JvmStatic
        fun spreadByAuthor(rows: JSONArray): JSONArray {
            val groups = LinkedHashMap<String, JSONArray>()
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val author = text(row, "author")
                var group = groups[author]
                if (group == null) {
                    group = JSONArray()
                    groups[author] = group
                }
                group.put(row)
            }
            if (groups.size < 2) return rows
            val ordered = ArrayList(groups.values)
            val next = IntArray(ordered.size)
            val result = JSONArray()
            var added = true
            while (added) {
                added = false
                for (g in ordered.indices) {
                    val group = ordered[g]
                    if (next[g] < group.length()) {
                        result.put(group[next[g]])
                        next[g]++
                        added = true
                    }
                }
            }
            return result
        }

        /** 详情响应结构（tb_gushiwen/tb_fanyis/tb_shangxis/tb_author）：detail 与在线搜索直接打开共用。 */
        @JvmStatic
        fun detailPayload(poem: JSONObject): JSONObject {
            val mapped = poemRow(poem)
            return PoetryApi.json(
                "tb_gushiwen", mapped,
                "tb_fanyis", PoetryApi.json("fanyis", translationPlaceholder()),
                "tb_shangxis", PoetryApi.json("shangxis", analysisPlaceholder()),
                "tb_author", authorInfo(poem)
            )
        }

        /** 详情秒开：译文/注解先占位，AI 由页面打开后异步填充。 */
        private fun translationPlaceholder(): JSONArray {
            return note(
                "译文说明",
                if (PoetryApi.hasToken()) {
                    "AI 译文与注解正在生成，请稍候…（生成失败可在译文/注解页看到提示）"
                } else {
                    TRANSLATION_NOTE
                }
            )
        }

        private fun analysisPlaceholder(): JSONArray {
            return note(
                "赏析需登录",
                if (PoetryApi.hasToken()) "AI 赏析正在生成，请稍候…" else ANALYSIS_NOTE
            )
        }

        /** AI 长文首尾各加一行全角空白缓冲：首行不贴顶、末行不被底栏遮挡。 */
        @JvmStatic
        fun padded(text: String): String {
            return "　\n$text\n　"
        }

        /** 从 AI 回答中提取出处作品名：取《》内最长的内容（去掉书名号后缀如“诗经·秦风”前的修饰不处理）。 */
        @JvmStatic
        fun extractWorkTitle(answer: String?): String {
            if (answer == null) return ""
            var best = ""
            var start = 0
            while (true) {
                val open = answer.indexOf('《', start)
                if (open < 0) break
                val close = answer.indexOf('》', open + 1)
                if (close < 0) break
                val inner = answer.substring(open + 1, close).trim { it <= ' ' }
                if (inner.length > best.length && inner.length <= 30) best = inner
                start = close + 1
            }
            return best
        }

        /** 从 AI 回答中提取作者：主策略《作品名》前人名串（剥朝代/头衔），再“作者/出自”模式，兜底虚词切分。 */
        @JvmStatic
        fun extractWorkAuthor(answer: String?): String {
            if (answer == null) return ""
            // 主策略：“……李白的《将进酒》”——《前 2-10 字（可能混朝代/头衔，剥除后取 2-4 字人名）。
            val before = Pattern.compile("([\\u4e00-\\u9fa5]{2,10})的《").matcher(answer)
            if (before.find()) {
                val name = stripTitleWords(before.group(1))
                if (name.isNotEmpty()) return name
            }
            // 次策略：“作者/出自…”后到书名号/标点前的 2-10 字。
            val matcher = Pattern
                .compile("(?:作者|出自|诗人|词人)[为是：:\\s]*([\\u4e00-\\u9fa5]{2,10}?)(?=的?《|[，。；,;])")
                .matcher(answer)
            if (matcher.find()) {
                val name = stripTitleWords(matcher.group(1))
                if (name.isNotEmpty()) return name
            }
            val open = answer.lastIndexOf('《')
            if (open <= 0) return ""
            var head = answer.substring(0, open)
            for (sep in arrayOf("出自", "作者", "诗人", "词人", "，", "。", "、", "：", ":", "；", "自", "是", "为")) {
                val at = head.lastIndexOf(sep)
                if (at >= 0) head = head.substring(at + sep.length)
            }
            head = head.trim { it <= ' ' }
            if (head.matches("[\\u4e00-\\u9fa5]{2,4}".toRegex())) {
                val name = stripTitleWords(head)
                if (name.isNotEmpty()) return name
            }
            return ""
        }

        private val AUTHOR_TITLE_WORDS = arrayOf(
            "出自", "南北朝", "大诗人", "著名", "诗人", "词人", "作者", "大家",
            "唐代", "宋代", "元代", "明代", "清代", "汉代", "隋代", "先秦", "两汉",
            "魏晋", "五代", "盛唐", "晚唐", "初唐", "中唐", "北宋", "南宋",
            "唐", "宋", "元", "明", "清", "汉", "隋"
        )

        /** 人名串剥除开头的朝代/头衔词（每步剩余须仍 >=2 字，防误剥“唐寅”等），结果须为 2-4 字。 */
        private fun stripTitleWords(raw: String?): String {
            var name = raw ?: ""
            var changed = true
            while (changed) {
                changed = false
                for (word in AUTHOR_TITLE_WORDS) {
                    if (name.startsWith(word) && name.length - word.length >= 2) {
                        name = name.substring(word.length)
                        changed = true
                        break
                    }
                }
            }
            return if (name.matches("[\\u4e00-\\u9fa5]{2,4}".toRegex())) name else ""
        }

        /** 后台线程上报阅读历史；返回线程便于自测 join。 */
        @JvmStatic
        fun reportHistoryInBackground(
            api: PoetryApi,
            poemId: String,
            poemTitle: String,
            author: String,
            dynasty: String
        ): Thread {
            val worker = Thread(Runnable {
                try {
                    api.addHistory(poemId, poemTitle, author, dynasty)
                } catch (ignored: IOException) {
                    /* 阅读历史上报失败不影响本地阅读。 */
                }
            }, "cp-reading-history")
            worker.isDaemon = true
            worker.start()
            return worker
        }

        /** 章句行映射：正文摘句（带关键词时不含关键词的作品被过滤），无题作品跳过。 */
        private fun sentenceRows(poems: JSONArray, keyword: String): JSONArray {
            val result = JSONArray()
            for (i in 0 until poems.length()) {
                val poem = poems.optJSONObject(i) ?: continue
                if (text(poem, "title").isEmpty()) continue
                val content = text(poem, "content")
                if (keyword.isNotEmpty() && !content.contains(keyword)) continue
                val excerpt = excerpt(content, keyword)
                if (excerpt.isEmpty()) continue
                val id = poem.optLong("id")
                result.put(
                    PoetryApi.json(
                        "id", id, "idnew", "cp:quote:$id", "nameStr", excerpt,
                        "shiID", id, "shiIDnew", "cp:$id", "shiName", title(poem),
                        "author", text(poem, "author"), "type", text(poem, "type"), "classStr", "原文摘句"
                    )
                )
            }
            return result
        }

        private fun nz(value: String?): String {
            return value?.trim { it <= ' ' } ?: ""
        }

        /** 朝代规范化：去“代”后缀（五代除外）、金朝→金，与 API 命名对齐。 */
        @JvmStatic
        fun normalizeDynasty(dynasty: String?): String {
            var value = dynasty?.trim { it <= ' ' } ?: ""
            if (value.endsWith("代") && "五代" != value) {
                value = value.substring(0, value.length - 1)
            }
            if ("金朝" == value) value = "金"
            return value
        }

        private fun bookRow(index: Int): JSONObject {
            val type = BOOK_TYPES[index]
            // v65：去掉“本目录按新 API…”占位前言与“API 分类汇总”标签——界面保持原版观感，
            // cont 留空则阅读页不再生成“前言”占位章节，直接进入第一篇。
            return PoetryApi.json(
                "id", BOOK_BASE + index, "nameStr", type, "nameStrKey", type,
                "author", "", "chaodai", "", "type", type, "classStr", "",
                "fenlei", type, "pic", "", "cont", ""
            )
        }

        private fun chapterRow(poem: JSONObject, book: Int, order: Int, content: Boolean): JSONObject {
            return PoetryApi.json(
                "id", CHAPTER_BASE + poem.optInt("id"), "bookID", BOOK_BASE + book,
                "nameStr", title(poem), "bookName", BOOK_TYPES[book], "author", text(poem, "author"),
                "fenlei", BOOK_TYPES[book], "num", order,
                "cont", if (content) html(text(poem, "content")) else ""
            )
        }

        private fun authorInfo(poem: JSONObject): JSONObject {
            val author = text(poem, "author")
            return PoetryApi.json(
                "id", 0, "idnew", "", "nameStr", author, "pic", authorPic(author),
                "cont", html(
                    "作者：" + author + "；朝代：" + text(poem, "dynasty")
                        + "。新 API 诗词详情未提供作者简介，当前作者详情接口也暂未返回可用简介。"
                )
            )
        }

        /**
         * 作者头像文件名 = 姓名全拼（新 CDN oss.guwendao.net/authorImg300/{全拼}.jpg，
         * 已实测免 Referer 直连命中）。拼音表复用 App 自带 GB2312 表（重写版已去混淆为
         * [app.zengpu.com.utilskit.utils.PinyinUtils]，与列表侧 PoemsListAdapter 拼头像
         * URL 同源同行为）。
         * 无名/佚名/转换失败/结果非纯字母 → 回退空串（App 侧 pic 为空即不发请求，维持旧兜底）。
         */
        private fun authorPic(author: String): String {
            if (author.isEmpty() || "佚名" == author) return ""
            return try {
                val pinyin = PinyinUtils.convert(author).trim { it <= ' ' }
                if (pinyin.matches("[a-z]+".toRegex())) pinyin else ""
            } catch (ignored: Throwable) {
                ""
            }
        }

        private fun poemRows(poems: JSONArray): JSONArray {
            val rows = JSONArray()
            for (i in 0 until poems.length()) {
                val poem = poems.optJSONObject(i) ?: continue
                if (poem.optLong("id") < 1) continue
                // 无题条目没有诗词名，列表里不用正文首句冒充标题。
                if (text(poem, "title").isEmpty()) continue
                rows.put(poemRow(poem))
            }
            return rows
        }

        private fun poemRow(poem: JSONObject): JSONObject {
            // idKey：在线搜索保存的 AI 诗文自带 ai:xxx 编号，收藏写库（idnew→type_id_str）与再打开都靠它。
            val idKey = text(poem, "idKey")
            return PoetryApi.json(
                "id", poem.optLong("id"),
                "idnew", if (idKey.isNotEmpty()) idKey else "cp:" + poem.optLong("id"),
                "nameStr", title(poem), "author", text(poem, "author"), "chaodai", text(poem, "dynasty"),
                "type", layoutType(text(poem, "type")), "tag", text(poem, "type"),
                "cont", html(text(poem, "content")),
                "langsongAuthor", "系统朗读", "langsongAuthorPY", "tts", "header_url", "", "search_type", ""
            )
        }

        private fun layoutType(type: String): String {
            if (type.endsWith("词")) return "词"
            if (type.endsWith("曲")) return "曲"
            if (type.endsWith("诗") || type.endsWith("绝句") || "诗经" == type || "楚辞" == type) return "诗"
            return "文言文"
        }

        private fun note(title: String, content: String): JSONArray {
            return JSONArray().put(noteRow(title, content))
        }

        private fun noteRow(title: String, content: String): JSONObject {
            return PoetryApi.json(
                "id", 0, "nameStr", title, "cont", html(content),
                "author", "", "cankao", "", "loaded", true
            )
        }

        @JvmStatic
        fun categoryArray(data: JSONObject, key: String): JSONArray {
            val value = data.opt(key)
            if (value is JSONArray) return value
            if (value is JSONObject) return array(value, "data")
            return JSONArray()
        }

        private fun array(data: JSONObject, key: String): JSONArray {
            return data.optJSONArray(key) ?: JSONArray()
        }

        @Throws(IOException::class)
        private fun requirePoem(poem: JSONObject) {
            if (poem.optLong("id") < 1 || text(poem, "content").isEmpty()) {
                throw error("新 API 未返回有效作品正文。")
            }
        }

        @JvmStatic
        fun text(value: JSONObject, key: String): String {
            return if (value.isNull(key)) "" else value.optString(key, "")
        }

        private fun title(poem: JSONObject): String {
            val title = text(poem, "title")
            if (title.isNotEmpty()) return title
            val first = excerpt(text(poem, "content"), "")
            return if (first.length > 20) first.substring(0, 20) + "…" else first
        }

        @JvmStatic
        fun html(value: String): String {
            return "<p>" + value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\r\n", "\n").replace("\n", "<br>") + "</p>"
        }

        private fun excerpt(content: String, keyword: String): String {
            val lines = content.split("[\\r\\n]+|(?<=[。！？])".toRegex()).toTypedArray()
            for (line in lines) {
                if (line.trim { it <= ' ' }.isNotEmpty()
                    && (keyword.isEmpty() || line.contains(keyword))
                ) return line.trim { it <= ' ' }
            }
            return if (lines.isEmpty()) "" else lines[0].trim { it <= ' ' }
        }

        private fun value(fields: Map<String, String>, key: String): String {
            val value = fields[key]
            return if (value == null || "不限" == value) "" else value.trim { it <= ' ' }
        }

        private fun page(fields: Map<String, String>, key: String): Int {
            return try {
                maxOf(1, value(fields, key).toInt())
            } catch (invalid: NumberFormatException) {
                1
            }
        }

        @Throws(IOException::class)
        private fun integer(fields: Map<String, String>, first: String, second: String): Int {
            var value = value(fields, first)
            if (value.isEmpty()) value = value(fields, second)
            return try {
                value.toInt()
            } catch (invalid: NumberFormatException) {
                throw error("无效的条目编号。")
            }
        }

        @Throws(IOException::class)
        private fun positive(value: String): Long {
            try {
                val id = value.toLong()
                if (id > 0) return id
            } catch (invalid: NumberFormatException) {
                /* 交由统一错误提示处理。 */
            }
            throw error("无效的作品编号。")
        }

        private fun error(message: String): IOException {
            return PoetryApi.ApiException(0, "LEGACY_UNSUPPORTED", message)
        }
    }
}
