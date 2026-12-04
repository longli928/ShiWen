package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Intent
import android.util.Log
import android.view.View
import java.util.regex.Pattern

/**
 * v71：详情页「分享」tab 重定向——诗词海报生成入口（PoemDetailActivity 分享分支注入调用）。
 * 反射读 Poem 模型（getNameStr/getCont/getAuthor/getChaodai/getType/getId/getIdnew，均未混淆），
 * 按来源分流：
 * - idnew 以 ai: 开头（AI 在线搜索保存）或数字 id 无效 → 自定内容 title+content；
 * - 其余（新 API 来的 cp:/数字 id）→ 携带 title+content+type。
 * v215 起海报改为本地绘制（不再 POST /api/v1/poster），故两种来源都只送文本 + 体裁；
 * 体裁决定海报正文排版（诗/词/曲逐句居中、文言文两端对齐）。
 *
 * 注入点：PoemDetailActivity/PoemdetailHorienActivity/poems/b/a.smali 分享分支
 * （invoke-static open / openCustom）。
 */
object PosterEntry {

    @JvmStatic
    fun open(activity: Activity, poem: Any?) {
        if (poem == null) {
            GwToast.show(activity, "当前内容尚未加载完成，无法生成海报")
            return
        }
        try {
            var idnew = text(call(poem, "getIdnew"))
            var id = 0L
            try {
                id = (call(poem, "getId") as Number).toLong()
            } catch (ignored: Throwable) {
            }
            var title = text(call(poem, "getNameStr"))
            var content = stripHtml(text(call(poem, "getCont")))
            var author = text(call(poem, "getAuthor"))
            var dynasty = text(call(poem, "getChaodai"))
            var type = text(call(poem, "getType"))
            // v75：收藏/搜索直开流程（FavoriteEntry.openPoemDetail 组装形态）数据全在
            // PoemDetails 子对象（含 id/idnew），顶层字段为空——逐字段回退读取。
            if (idnew.isEmpty() && title.isEmpty() && content.isEmpty()) {
                val details = call(poem, "getPoemDetails")
                if (details != null) {
                    if (idnew.isEmpty()) idnew = text(call(details, "getIdnew"))
                    if (id <= 0) {
                        try {
                            id = (call(details, "getId") as Number).toLong()
                        } catch (ignored: Throwable) {
                        }
                    }
                    if (title.isEmpty()) title = text(call(details, "getNameStr"))
                    if (content.isEmpty()) content = stripHtml(text(call(details, "getCont")))
                    if (author.isEmpty()) author = text(call(details, "getAuthor"))
                    if (dynasty.isEmpty()) dynasty = text(call(details, "getChaodai"))
                    if (type.isEmpty()) type = text(call(details, "getType"))
                }
            }
            val aiSaved = idnew.startsWith("ai:")
            Log.e(
                "GwPage", "poster open: idnew=$idnew id=$id aiSaved=$aiSaved type=$type" +
                    " title.len=" + title.length + " content.len=" + content.length +
                    " author.len=" + author.length + " dynasty=$dynasty"
            )
            if (title.isEmpty() || content.isEmpty()) {
                GwToast.show(activity, "当前内容缺少标题或正文，无法生成海报")
                return
            }
            val intent = Intent(activity, PosterActivity::class.java)
            intent.putExtra("title", title)
            intent.putExtra("content", content)
            intent.putExtra("author", author)
            intent.putExtra("dynasty", dynasty)
            intent.putExtra("type", type)
            activity.startActivity(intent)
        } catch (t: Throwable) {
            try {
                GwToast.show(activity, "打开海报分享失败")
            } catch (ignored: Throwable) {
            }
        }
    }

    /**
     * v72：非 Poem 模型页（典籍详情/目录、诗文 Fragment）的分享入口——
     * 从页面 TextView 反射取标题/作者行/正文，走 title+content 自定内容模式。
     * 作者行为「[朝代] 作者」样式时自动拆分；标题/作者按海报版式上限截断（title 64 / author 32）。
     * 典籍正文一律按「文言文」送（海报两端对齐排版），与阅读页正文口径一致。
     */
    @JvmStatic
    fun openCustom(activity: Activity, titleView: View?, authorView: View?, contentView: View?) {
        try {
            val title = clip(viewText(titleView), 64)
            val authorLine = viewText(authorView)
            var author = authorLine
            var dynasty = ""
            if (authorLine.startsWith("[")) {
                val end = authorLine.indexOf(']')
                if (end > 1 && end < authorLine.length - 1) {
                    dynasty = clip(authorLine.substring(1, end), 16)
                    author = authorLine.substring(end + 1).trim { it <= ' ' }
                }
            }
            author = clip(author, 32)
            val content = stripHtml(viewText(contentView))
            Log.e(
                "GwPage", "poster openCustom: title.len=" + title.length +
                    " author=" + authorLine + " content.len=" + content.length
            )
            if (title.isEmpty() || content.isEmpty()) {
                GwToast.show(activity, "当前内容缺少标题或正文，无法生成海报")
                return
            }
            val intent = Intent(activity, PosterActivity::class.java)
            intent.putExtra("title", title)
            intent.putExtra("content", content)
            intent.putExtra("author", author)
            intent.putExtra("dynasty", dynasty)
            intent.putExtra("type", "文言文")
            activity.startActivity(intent)
        } catch (t: Throwable) {
            try {
                GwToast.show(activity, "打开海报分享失败")
            } catch (ignored: Throwable) {
            }
        }
    }

    private fun viewText(view: View?): String {
        if (view == null) return ""
        return try {
            val text = view.javaClass.getMethod("getText").invoke(view)
            text?.toString()?.trim { it <= ' ' } ?: ""
        } catch (t: Throwable) {
            ""
        }
    }

    private fun clip(s: String?, max: Int): String {
        if (s == null) return ""
        return if (s.length > max) s.substring(0, max) else s
    }

    private fun call(target: Any, getter: String): Any? {
        return target.javaClass.getMethod(getter).invoke(target)
    }

    private fun text(value: Any?): String {
        return value?.toString()?.trim { it <= ' ' } ?: ""
    }

    /** 详情数据 cont 为 HTML 包裹（LegacyAdapter.poemRow 的 html()），发海报前清洗为纯文本。 */
    private fun stripHtml(s: String): String {
        if (s.isEmpty()) return s
        var plain = s
        for (pattern in STRIP_HTML_PATTERNS) {
            plain = pattern.matcher(plain).replaceAll("\n")
        }
        plain = plain.replace("&nbsp;", " ").replace("&amp;", "&")
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'")
        // 折叠 3+ 连续换行，正文两端去空白。
        plain = FOLD_NEWLINES.matcher(plain).replaceAll("\n\n").trim { it <= ' ' }
        return if (plain.length > 5000) plain.substring(0, 5000) else plain
    }

    /** HTML 清洗（等价 Java 版 replaceAll 链）：<br>→换行、块级闭合→换行、剩余标签剔除。 */
    private val STRIP_HTML_PATTERNS = listOf(
        Pattern.compile("<br\\s*/?>"),
        Pattern.compile("</p>|</div>"),
        Pattern.compile("<[^>]+>")
    )

    /** 3+ 连续换行折叠为两行。 */
    private val FOLD_NEWLINES = Pattern.compile("\n{3,}")
}
