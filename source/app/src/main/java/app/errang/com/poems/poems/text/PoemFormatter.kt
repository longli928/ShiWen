package app.errang.com.poems.poems.text

import androidx.core.text.HtmlCompat
import app.zengpu.com.utilskit.utils.StringUtils

/**
 * 诗文排版格式化（jadx 蓝本：app/errang/com/poems/a/j.java）。
 *
 * 原类为静态工具类，此处按语义拆成具名方法，逐条规则与原实现保持一致：
 *  - [stripHtml]      原 a(String)：去标签
 *  - [formatContent]  原 a(String,String)：按体裁把正文断行
 *  - [formatTitle]    原 b(String)：标题去括号/取斜杠前段/替换句号
 *  - [formatVertical] 原 b(String,String)：竖排标点转竖排字符
 *  - [splitVertical]  原 c(String)：逐字竖排断行
 *  - [colorizeDict]   原 c(String,String)：字典释义在序号前换行
 */
object PoemFormatter {

    private fun String.rx(regex: String, replacement: String): String =
        Regex(regex).replace(this, replacement)

    /** 原 a(String)：去 HTML 标签、去全角缩进与换行。 */
    @JvmStatic
    fun stripHtml(str: String): String = str
        .rx("<[^>]*>", "")
        .rx("<a>\\s*|\t|\r|\n</a>", "")
        .rx("\u3000\u3000", "")

    /** 原 a(String,String)：正文按体裁断行。 */
    @JvmStatic
    fun formatContent(str: String?, type: String?): String {
        if (StringUtils.isEmpty(str)) return "好像出问题了哦"
        var string = HtmlCompat.fromHtml(str!!, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

        if (type == "诗") {
            if (string.contains("\n")) string = string.replace("\n", "")
            if (string.contains("。")) string = string.rx("。", "。\n")
            if (string.contains(",")) string = string.rx(",", "，\n")
            if (string.contains(".")) string = string.rx("\\.", "。\n")
            if (string.contains("，")) string = string.rx("，", "，\n")
            if (string.contains("？")) string = string.rx("？", "？\n")
            if (string.contains("！")) string = string.rx("！", "！\n")
            if (string.contains("?")) string = string.rx("\\?", "？\n")
            if (string.contains("!")) string = string.rx("!", "！\n")
            if (string.contains(";")) string = string.rx(";", "；\n")
            if (string.contains("；")) string = string.rx("；", "；\n")
            if (string.contains("：")) string = string.rx("：", "：\n")
            if (string.contains(":")) string = string.rx(":", "：\n")
            if (string.contains("（")) string = string.rx("（", "(")
            if (string.contains("）")) string = string.rx("）", ")")
            if (string.contains(")")) string = string.rx("\\)", ")")
            if (string.contains("(")) string = string.rx("\\(", "(")
            if (string.contains(")。")) string = string.rx("\\)。", ")")
            var result = string.rx("\\([^)]+\\)", " ")
            if (result.contains(" ")) result = result.rx(" ", "")
            if (!result.contains("\u3000\u3000")) return result
            return result.rx("\u3000\u3000", "")
        }

        if (type == "文言文") return string

        if (string.contains("\n")) string = string.replace("\n", "")
        if (string.contains("。")) string = string.rx("。", "。\n")
        if (string.contains("（")) string = string.rx("（", "(")
        if (string.contains("）")) string = string.rx("）", ")")
        if (string.contains(")")) string = string.rx("\\)", ")")
        if (string.contains("(")) string = string.rx("\\(", "(")
        if (string.contains("？")) string = string.rx("？", "？\n")
        if (string.contains("！")) string = string.rx("！", "！\n")
        if (string.contains("?")) string = string.rx("\\?", "？\n")
        if (string.contains("!")) string = string.rx("!", "！\n")
        if (string.contains(";")) string = string.rx(";", "；\n")
        if (string.contains("；")) string = string.rx("；", "；\n")
        if (string.contains("：")) string = string.rx("：", "：\n")
        if (string.contains(":")) string = string.rx(":", "：\n")
        if (string.contains(")。")) string = string.rx("\\)。", ")")
        var result = string.rx("\\([^)]+\\)", " ")
        if (result.contains(" ")) result = result.rx(" ", "")
        if (!result.contains("\u3000\u3000")) return result
        return result.rx("\u3000\u3000", "")
    }

    /** 原 b(String)：标题清洗。 */
    @JvmStatic
    fun formatTitle(str: String?): String {
        if (StringUtils.isEmpty(str)) return ""
        var s = str!!
        if (s.contains("\n")) s = s.replace("\n", "")
        if (s.contains("（")) s = s.rx("（", "(")
        if (s.contains("）")) s = s.rx("）", ")")
        if (s.contains(")")) s = s.rx("\\)", ")")
        if (s.contains("(")) s = s.rx("\\(", "(")
        if (s.contains("/")) s = s.split("/")[0]
        var result = s.rx("\\([^)]+\\)", "")
        val idx = result.indexOf('。')
        if (idx >= 0 && idx < result.length - 2) {
            result = result.replace("。", "·")
        }
        return result.trim()
    }

    /** 原 b(String,String)：竖排正文，标点转竖排形态并按句断行。 */
    @JvmStatic
    fun formatVertical(str: String?, type: String?): String {
        if (StringUtils.isEmpty(str)) return "好像出问题了哦"
        var string = HtmlCompat.fromHtml(str!!, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

        if (string.contains("（")) string = string.rx("（", "︵")
        if (string.contains("）")) string = string.rx("）", "︶")
        if (string.contains(")")) string = string.rx("\\)", "︶")
        if (string.contains("(")) string = string.rx("\\(", "︵")
        if (string.contains(")。")) string = string.rx("\\)。", "︶")
        if (string.contains("“")) string = string.rx("“", "﹃")
        if (string.contains("”")) string = string.rx("”", "﹄")
        if (string.contains("‘")) string = string.rx("‘", "﹁")
        if (string.contains("’")) string = string.rx("’", "﹂")
        if (string.contains("【")) string = string.rx("【", "︻")
        if (string.contains("】")) string = string.rx("】", "︼")
        if (string.contains("[")) string = string.rx("\\[", "︹")
        if (string.contains("]")) string = string.rx("]", "︺")
        if (string.contains("［")) string = string.rx("［", "︹")
        if (string.contains("］")) string = string.rx("］", "︺")
        if (string.contains("〔")) string = string.rx("〔", "︹")
        if (string.contains("〕")) string = string.rx("〕", "︺")
        if (string.contains("{")) string = string.rx("\\{", "︷")
        if (string.contains("}")) string = string.rx("\\}", "︸")
        if (string.contains("<")) string = string.rx("<", "︿")
        if (string.contains(">")) string = string.rx(">", "﹀")
        if (string.contains("《")) string = string.rx("《", "︽")
        if (string.contains("》")) string = string.rx("》", "︾")
        if (string.contains("…")) string = string.rx("…", "...")
        if (string.contains("······")) string = string.rx("······", "......")
        if (string.contains("—")) string = string.rx("—", "|")

        if (type != "诗" && type != "词" && type != "曲") return string

        if (string.contains("\n")) string = string.replace("\n", "")
        if (string.contains("。")) string = string.rx("。", "\n")
        if (string.contains(",")) string = string.rx(",", "\n")
        if (string.contains(".")) string = string.rx("\\.", "\n")
        if (string.contains("，")) string = string.rx("，", "\n")
        if (string.contains("？")) string = string.rx("？", "\n")
        if (string.contains("！")) string = string.rx("！", "\n")
        if (string.contains("?")) string = string.rx("\\?", "\n")
        if (string.contains("!")) string = string.rx("!", "\n")
        if (string.contains(";")) string = string.rx(";", "\n")
        if (string.contains("；")) string = string.rx("；", "\n")
        if (string.contains("：")) string = string.rx("：", "\n")
        if (string.contains(":")) string = string.rx(":", "\n")
        var result = string.rx("︵[^︶]+︶", " ")
        if (result.contains(" ")) result = result.rx(" ", "")
        return if (result.contains("\u3000\u3000")) result.rx("\u3000\u3000", "") else result
    }

    /** 原 c(String)：逐字竖排断行（每字一行，末字不带换行）。 */
    @JvmStatic
    fun splitVertical(str: String): String {
        var s = str
        if (s.contains("（")) s = s.rx("（", "︵")
        if (s.contains("）")) s = s.rx("）", "︶")
        if (s.contains(")")) s = s.rx("\\)", "︶")
        if (s.contains("(")) s = s.rx("\\(", "︵")
        if (s.contains("/")) s = s.rx("/", " ")
        if (s.contains("、")) s = s.rx("、", " ")
        if (StringUtils.isEmpty(s)) return ""
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i == s.length - 1) sb.append(s[i]) else sb.append(s[i]).append("\n")
        }
        return sb.toString()
    }

    /** 原 c(String,String)：字典条目（词条 + 释义），序号前补换行。 */
    @JvmStatic
    fun colorizeDict(word: String, explain: String): String {
        var text = explain
        for (i in text.indices) {
            val ch = text[i].toString()
            if (isCircledNumber(ch)) {
                if (!text.contains("\n$ch")) text = text.rx(ch, "\n$ch")
            }
        }
        return "$word\n$text"
    }

    /** 原 d(String)：纯释义的序号换行（供字典弹窗等使用）。 */
    @JvmStatic
    fun splitByCircled(str: String): String {
        var s = str
        for (i in s.indices) {
            val ch = s[i].toString()
            if (isCircledNumber(ch)) {
                if (!s.contains("\n$ch")) s = s.rx(ch, "\n$ch")
            }
        }
        return s
    }

    /** 原 d(String) 的收藏文字页入口：释义圈码序号前补换行。 */
    @JvmStatic
    fun hanziExplain(str: String?): String = splitByCircled(str ?: "")

    /** 原 e(String)：是否为圈码序号。 */
    private fun isCircledNumber(str: String): Boolean =
        Regex(".*[①②③④⑤⑥⑦⑧⑨⑩⑾⑿⒀⒁⒂⒃⒄⒅]+.*").matches(str)
}
