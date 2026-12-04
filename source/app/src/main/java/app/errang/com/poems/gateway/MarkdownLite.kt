package app.errang.com.poems.gateway

import java.util.regex.Pattern

/**
 * AI 返回 Markdown 的智能排版：解析标题/粗斜体/列表/引用/代码/分隔线，
 * 输出规整纯文本（不依赖 HTML 标签，任何渲染管线安全；换行交给 html()/TextView）。
 * 连续空行合并为单个空行；行内标记（**、`、~~、__）去掉但保留内容。
 *
 * 注意：split 一律用 toRegex() —— Kotlin 原生 split 不裁尾部空串，与 Java 语义不同。
 *
 * 调用方：SystemSpeech / AskActivity / PhraseResultActivity 等 AI 展示入口（gateway 内）。
 */
object MarkdownLite {
    private val ORDERED = Pattern.compile("^(\\d{1,3})[.、)]\\s*(.+)$")
    private val HEADING = Pattern.compile("^#{1,6}\\s*(.+?)\\s*#*$")
    private val BULLET = Pattern.compile("^[-*+]\\s+(.+)$")
    private val RULE = Pattern.compile("^([-*_])\\1{2,}$")

    @JvmStatic
    fun format(markdown: String?): String {
        if (markdown == null) return ""
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split("\n".toRegex())
        val out = StringBuilder()
        var inCode = false
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("```")) {
                inCode = !inCode
                out.append(if (inCode) "【原文】\n" else "\n")
                continue
            }
            if (inCode) {
                out.append("　").append(line).append('\n')
                continue
            }
            if (line.isEmpty()) {
                out.append('\n')
                continue
            }
            if (RULE.matcher(line).matches()) {
                out.append("————————\n")
                continue
            }
            val heading = HEADING.matcher(line)
            if (heading.matches()) {
                out.append('【').append(strip(heading.group(1))).append("】\n")
                continue
            }
            val bullet = BULLET.matcher(line)
            if (bullet.matches()) {
                out.append("• ").append(strip(bullet.group(1))).append('\n')
                continue
            }
            if (line.startsWith(">")) {
                val quote = strip(line.replaceFirst("^>+\\s*".toRegex(), ""))
                out.append("—— ").append(quote).append('\n')
                continue
            }
            val ordered = ORDERED.matcher(line)
            if (ordered.matches()) {
                out.append(ordered.group(1)).append(". ").append(strip(ordered.group(2))).append('\n')
                continue
            }
            out.append(strip(line)).append('\n')
        }
        return collapse(out.toString())
    }

    /** 去行内标记：**粗体**、*斜体*、__粗__、_斜_、~~删除~~、`代码`，内容保留。 */
    @JvmStatic
    fun strip(line: String?): String {
        var text = line!!
        for (pattern in STRIP_PATTERNS) {
            text = pattern.matcher(text).replaceAll("$1")
        }
        return text.trim()
    }

    /** 依次应用的行内标记（捕获组 1 = 保留的内容），等价 Java 版 replaceAll 链。 */
    private val STRIP_PATTERNS = listOf(
        Pattern.compile("\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*"),
        Pattern.compile("__(?=\\S)(.+?)(?<=\\S)__"),
        Pattern.compile("~~(?=\\S)(.+?)(?<=\\S)~~"),
        Pattern.compile("`([^`]+)`"),
        Pattern.compile("\\*(?=\\S)([^*]*\\S)\\*")
    )

    /** 连续空行合并为一行；去掉首尾空行。 */
    private fun collapse(text: String): String {
        val lines = text.split("\n".toRegex())
        val out = StringBuilder()
        var previousBlank = true
        for (line in lines) {
            val blank = line.trim().isEmpty()
            if (blank) {
                if (previousBlank) continue
                out.append('\n')
                previousBlank = true
            } else {
                out.append(line).append('\n')
                previousBlank = false
            }
        }
        var result = out.toString()
        while (result.endsWith("\n")) result = result.substring(0, result.length - 1)
        return result
    }
}
