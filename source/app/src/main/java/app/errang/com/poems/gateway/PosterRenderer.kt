package app.errang.com.poems.gateway

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import com.ShiWen.R
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.poems.text.PoemFormatter
import kotlin.math.min

/**
 * v239：本地海报渲染器（按标注阶梯走廊背景 + 横排/竖排双版式 + 仿印章落款）。
 *
 * 背景（v223 起全面改用图片，程序化背景已删除；v239 起按用户标注做阶梯走廊拉伸）：
 * 1. 主题＝`背景/` 目录里的 8 张古风纸（墨香竹韵 / 山高水长 / 星辰大海 / 春闺梦里 /
 *    月下清晖 / 盛世长安 / 红旌残旗 / 花鸟鸣转），打包进 `res/drawable-nodpi/`（`bg_*`）；
 * 2. 每张图标了三个区域（源图像素，见 [Theme]）：红框＝内容区（文字排这里）、
 *    绿色横带＝纵向拉伸区（贯通全宽）、绿色竖带＝横向拉伸区（**上下错开成阶梯**：
 *    上半幅在右、下半幅在左，避开左上花枝与右下亭台）；
 * 3. 绘制（`drawBackground`）逐行选带：一行只在自己那段绿带里拉宽，其余像素 1:1 平移，
 *    错开交界落在空白纸面，角上图案零变形；加高只拉横带；
 * 4. 画布宽 1080 起、竖排列块超宽时最多拉到 [MAX_WIDTH]（与纵向 [MAX_HEIGHT] 同为 6000）；
 *    高度下限＝图片按原比例的高度（1023×1537 ≈ 1622）；
 * 5. 正文区四边留白由红框推算，文字全部落在标注的内容区内（再加 [CONTENT_INSET] 内缩）。
 *
 * 版式（沿用 v216 起的规则）：
 * 1. **断句直接取网关 JSON 的 content**（一联一行），不再二次断句/转换标点（v230 口径）；
 * 2. **横排（`ReadSettings.isVertical=false`）**——逐行居中，行高 `lineSpacing`、
 *    字距 `charSpacing`、基准字号 `textSize`；
 * 3. **竖排（`isVertical=true`）**——竖列排版、各列顶部对齐；列序由 `isLeftToRight` 决定
 *    （默认 false＝从右往左），标题/作者各成一列；
 * 4. **落款**——仿印章（朱红方印，白文「诗文」竖排）＋ 小字「来自诗文APP」，
 *    横排放右下，竖排放标题对侧下角。
 *
 * 内容过长逐级缩字号，最小字号仍放不下则按行/列截断并补「……」。所有绘制不做 IO 以外副作用，
 * 可在后台线程调用。
 */
object PosterRenderer {

    /**
     * 海报主题：背景图 + 用户标注的区域（源图像素坐标）+ 文字配色。
     *
     * @param content 内容区 `[left, top, right, bottom]`（标注红框）：标题/作者/正文/落款都排在这里；
     * @param stretchX 横向拉伸分段（标注绿色竖带，阶梯状）：`行起-行止:左-右`，多段 `;` 分隔；
     *   画布加宽时，每行只在它自己那一段里拉伸，所以竖带上下错开也不会动到角上的图案；
     * @param stretchY 纵向拉伸带 `[top, bottom]`（标注绿色横带）：画布加高时只拉这一段（贯通全宽）。
     */
    class Theme(
        val key: String,
        val label: String,
        val resId: Int,
        val content: IntArray,
        val stretchX: String,
        val stretchY: IntArray,
        val ink: Int,
        val accent: Int
    )

    /** 8 个主题，顺序即弹窗显示顺序（两列四行）；区域参数来自用户标注图。 */
    val THEMES: List<Theme> = listOf(
        Theme("moxiang_zhuyun", "墨香竹韵", R.drawable.bg_moxiang_zhuyun,
            intArrayOf(114, 236, 942, 1391), "0-1537:490-696", intArrayOf(698, 910),
            0xFF2B3A2E.toInt(), 0xFF4A6152.toInt()),
        Theme("shangao_shuichang", "山高水长", R.drawable.bg_shangao_shuichang,
            intArrayOf(115, 298, 911, 1388), "0-692:557-782;692-1537:161-307",
            intArrayOf(692, 983), 0xFF2C3B33.toInt(), 0xFF4F6B52.toInt()),
        Theme("xingchen_dahai", "星辰大海", R.drawable.bg_xingchen_dahai,
            intArrayOf(90, 274, 922, 1316), "0-667:634-809;667-1537:114-294",
            intArrayOf(667, 951), 0xFF23394F.toInt(), 0xFF3F6480.toInt()),
        Theme("chungui_mengli", "春闺梦里", R.drawable.bg_chungui_mengli,
            intArrayOf(128, 320, 907, 1364), "0-625:609-835;625-1537:172-372",
            intArrayOf(626, 820), 0xFF3A2B44.toInt(), 0xFF6A4F78.toInt()),
        Theme("yuexia_qinghui", "月下清晖", R.drawable.bg_yuexia_qinghui,
            intArrayOf(103, 376, 909, 1237), "0-592:672-873;592-1536:131-369",
            intArrayOf(592, 891), 0xFF2F3336.toInt(), 0xFF58605F.toInt()),
        Theme("shengshi_changan", "盛世长安", R.drawable.bg_shengshi_changan,
            intArrayOf(92, 279, 914, 1343), "0-667:584-840;667-1537:175-353",
            intArrayOf(667, 891), 0xFF3E3020.toInt(), 0xFF7A5C2E.toInt()),
        Theme("hongjing_canqi", "红旌残旗", R.drawable.bg_hongjing_canqi,
            intArrayOf(86, 324, 910, 1348), "0-601:673-872;601-1537:138-395",
            intArrayOf(601, 957), 0xFF4A2B26.toInt(), 0xFF8A4A3C.toInt()),
        Theme("huaniao_mingzhuan", "花鸟鸣转", R.drawable.bg_huaniao_mingzhuan,
            intArrayOf(78, 283, 917, 1338), "0-1537:546-690", intArrayOf(620, 794),
            0xFF3F2E33.toInt(), 0xFF8A5C63.toInt())
    )

    /** 默认主题（弹窗首项）。 */
    val DEFAULT_THEME: String = THEMES[0].key
    val THEME_KEYS: Array<String> = THEMES.map { it.key }.toTypedArray()
    val THEME_LABELS: Array<String> = THEMES.map { it.label }.toTypedArray()

    fun themeOf(key: String?): Theme = THEMES.firstOrNull { it.key == key } ?: THEMES[0]

    /** 海报输入。type 为诗文体裁（诗/词/曲/文言文），空串时按行结构自动判定。 */
    data class Spec(
        val title: String,
        val author: String = "",
        val dynasty: String = "",
        val content: String,
        val type: String = "",
        val theme: String = "moxiang_zhuyun",
        /** v242：是否加落款（仿印章「诗文」＋「来自诗文APP」）。 */
        val withSeal: Boolean = true
    )

    private const val WIDTH = 1080
    /** 竖排超宽时画布可横向拉伸的上限：与纵向 [MAX_HEIGHT] 保持一致，纸面中段可一直加宽。 */
    private const val MAX_WIDTH = 6000
    /** 省略号用 ASCII 点，避免自绘字体缺 `…` 字形被画成方框。 */
    private const val ELLIPSIS = "..."
    /** 正文在标注红框内再收一点，避免文字压到红框边线（红框本身允许少量偏差）。 */
    private const val CONTENT_INSET = 10f

    /** 画布高度硬上限（背景中部可一直拉伸，超过此高度才缩字号/截断）。 */
    private const val MAX_HEIGHT = 6000

    private const val TITLE_SIZE = 78f
    private const val MIN_TITLE_SIZE = 44f
    private const val TITLE_AUTHOR_GAP = 44f
    private const val AUTHOR_DIVIDER_GAP = 30f
    private const val DIVIDER_HEIGHT = 2f
    private const val DIVIDER_BODY_GAP = 62f
    private const val FOOTER_GAP = 60f
    private const val FOOTER_SIZE = 30f
    private const val MIN_BODY_SIZE = 30f

    /** 空行占半行高（分段用）。 */
    private const val BLANK_LINE_RATIO = 0.55f

    /** 仿印章边长（横排/竖排共用）。 */
    private const val SEAL_SIZE = 92f
    /** 印章整体不透明度（v241：80%）。 */
    private const val SEAL_ALPHA = 0.8f
    private const val SEAL_TEXT = "诗文"
    private const val FOOTER_TEXT = "来自诗文APP"

    /** 背景位图缓存（按主题 key，进程内只解码一次）。 */
    private val backgroundCache = HashMap<String, Bitmap>()
    /** 横向拉伸分段缓存（按主题 key，DSL 只解析一次）。 */
    private val xSegmentCache = HashMap<String, List<IntArray>>()

    /** 主题文字配色：标题、正文、强调（作者/分隔线）、页脚、印章底色、印文色。 */
    private class Palette(
        val title: Int,
        val body: Int,
        val accent: Int,
        val footer: Int,
        val seal: Int,
        val sealInk: Int
    )

    /** 横排的一行。 */
    private class LayoutLine(val text: String)

    /** 竖排求解结果。 */
    private class VerticalLayout(
        val bodySize: Float,
        val charStep: Float,
        val colStep: Float,
        val titleSize: Float,
        val titleStep: Float,
        val titleColumns: List<String>,
        val authorText: String,
        val authorSize: Float,
        val columns: List<String>,
        val extent: Float,
        /** 列块实际占用宽度（不含左右留白），用于决定画布是否需要横向拉伸。 */
        val usedWidth: Float
    )

    /**
     * 生成海报位图。内容为空或渲染异常时返回 null（调用方提示后退出）。
     * 会读 SharedPreferences 与 assets 字体，请勿在主线程调用。
     */
    fun render(context: Context, spec: Spec): Bitmap? {
        val title = titleOf(spec)
        val authorLine = authorOf(spec)
        // 断句直接取网关 JSON 的 content（一联一行），不再二次断句
        val lines = bodyLinesOf(spec)
        if (lines.isEmpty()) return null

        val theme = themeOf(spec.theme)
        val background = backgroundBitmap(context, theme)
        val srcWidth = background?.width ?: 1023
        val srcHeight = background?.height ?: 1537
        val scale = WIDTH / srcWidth.toFloat()
        // 标注红框（源图像素）换成画布四边留白：左/上按比例落位，右/下量到源图右/下边缘
        val marginLeft = theme.content[0] * scale + CONTENT_INSET
        val marginTop = theme.content[1] * scale + CONTENT_INSET
        val marginRight = (srcWidth - theme.content[2]) * scale + CONTENT_INSET
        val marginBottom = (srcHeight - theme.content[3]) * scale + CONTENT_INSET
        val minHeight = (srcHeight * scale).toInt()
        val palette = paletteOf(theme)
        val font = LoginEntry.appFont(context) ?: Typeface.SERIF
        val vertical = ReadSettings.isVertical
        return if (vertical) {
            renderVertical(
                title, authorLine, lines, palette, font,
                theme, marginLeft, marginTop, marginRight, marginBottom, minHeight, spec.withSeal
            )
        } else {
            renderHorizontal(
                title, authorLine, lines, palette, font,
                theme, marginLeft, marginTop, marginRight, marginBottom, minHeight, spec.withSeal
            )
        }
    }

    // ==================== 横排：横向排版、逐行居中 ====================

    private fun renderHorizontal(
        title: String,
        authorLine: String,
        sourceLines: List<String>,
        palette: Palette,
        font: Typeface,
        theme: Theme,
        marginLeft: Float,
        marginTop: Float,
        marginRight: Float,
        marginBottom: Float,
        minHeight: Int,
        withSeal: Boolean
    ): Bitmap {
        val contentWidth = WIDTH - marginLeft - marginRight
        val centerX = marginLeft + contentWidth / 2f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.title
            textAlign = Paint.Align.CENTER
        }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.accent
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.body
            textAlign = Paint.Align.CENTER
        }
        val footerPaint = footerPaint(palette, font)

        bodyPaint.letterSpacing = ((ReadSettings.charSpacing - 2) * 0.01f).coerceIn(-0.02f, 0.10f)
        val baseBody = (48f + (ReadSettings.textSize - 18) * 1.5f).coerceIn(38f, 68f)
        val lineMultiplier = (1.25f + ReadSettings.lineSpacing * 0.02f).coerceIn(1.25f, 2.0f)

        // 标题：长题自动降档，最多 3 行，超宽再逐级缩字号
        var titleSize = titleSizeFor(title)
        var titleLines: List<String>
        while (true) {
            titlePaint.textSize = titleSize
            titleLines = wrapLines(title, titlePaint, contentWidth)
            if (titleLines.size <= 3 || titleSize <= MIN_TITLE_SIZE) break
            titleSize -= 4f
        }
        if (titleLines.size > 3) {
            titlePaint.textSize = titleSize
            val kept = titleLines.take(3).toMutableList()
            kept[2] = ellipsize(kept[2], titlePaint, contentWidth)
            titleLines = kept
        }
        val titleLineHeight = titleSize * 1.24f
        val titleBlock = titleLines.size * titleLineHeight

        val authorSize = (baseBody * 0.74f).coerceIn(28f, 44f)
        authorPaint.textSize = authorSize
        val authorBlock = if (authorLine.isEmpty()) 0f else authorSize * 1.5f

        footerPaint.textSize = FOOTER_SIZE
        val fixedHeight = marginTop + titleBlock +
            (if (authorLine.isEmpty()) 0f else TITLE_AUTHOR_GAP) + authorBlock +
            AUTHOR_DIVIDER_GAP + DIVIDER_HEIGHT + DIVIDER_BODY_GAP +
            FOOTER_GAP + SEAL_SIZE + marginBottom

        // 正文：逐级缩字号直到放得下（横排全部逐行居中；文言文左对齐并首行缩进）
        var bodySize = baseBody
        var bodyLines: List<LayoutLine> = emptyList()
        var bodyLineHeight = bodySize * lineMultiplier
        var bodyHeight: Float
        var total = fixedHeight
        var step = 0
        while (true) {
            val size = baseBody - step
            if (size < MIN_BODY_SIZE) break
            bodyPaint.textSize = size
            val lines = wrapSourceLines(sourceLines, bodyPaint, contentWidth)
            val lineHeight = size * lineMultiplier
            bodySize = size
            bodyLines = lines
            bodyLineHeight = lineHeight
            bodyHeight = bodyHeightOf(lines, lineHeight)
            total = fixedHeight + bodyHeight
            if (total <= MAX_HEIGHT) break
            step += 4
        }
        if (total > MAX_HEIGHT && bodyLines.isNotEmpty()) {
            // 按整行累加到放得下，末行补「……」，不再把一行劈成两半
            bodyPaint.textSize = bodySize
            val room = MAX_HEIGHT - fixedHeight
            val kept = ArrayList<LayoutLine>()
            var used = 0f
            for (line in bodyLines) {
                val h = if (line.text.isBlank()) bodyLineHeight * BLANK_LINE_RATIO else bodyLineHeight
                if (used + h > room) break
                kept.add(line)
                used += h
            }
            if (kept.size < bodyLines.size) {
                while (kept.isNotEmpty() && kept.last().text.isBlank()) kept.removeAt(kept.size - 1)
                if (kept.isNotEmpty()) {
                    val last = kept.last()
                    kept[kept.size - 1] =
                        LayoutLine(ellipsize(last.text, bodyPaint, contentWidth))
                }
                bodyLines = kept
                bodyHeight = used
                total = fixedHeight + bodyHeight
            }
        }

        // v241：印章固定在正文末行下方「两行远」处，随正文一起参与整块居中；v242 可整块关掉落款
        val sealGap = if (withSeal) bodyLineHeight * 2f else 0f
        val sealBlock = if (withSeal) SEAL_SIZE else 0f
        total = total - FOOTER_GAP - SEAL_SIZE + sealGap + sealBlock

        val height = total.toInt().coerceIn(minHeight, MAX_HEIGHT)
        // v240：整块内容（标题→正文→落款印章）在红框内上下居中
        val spare = (height - total).coerceAtLeast(0f)
        var top = marginTop + spare / 2f

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, WIDTH, height, theme)

        // 标题
        val titleFirst = baselineOf(top, titleLineHeight, titlePaint)
        for (index in titleLines.indices) {
            canvas.drawText(titleLines[index], centerX, titleFirst + index * titleLineHeight, titlePaint)
        }
        top += titleBlock

        // 作者行
        if (authorLine.isNotEmpty()) {
            top += TITLE_AUTHOR_GAP
            canvas.drawText(authorLine, centerX, baselineOf(top, authorBlock, authorPaint), authorPaint)
            top += authorBlock
        }

        // 金色分隔线
        top += AUTHOR_DIVIDER_GAP
        val dividerY = top + DIVIDER_HEIGHT / 2f
        drawDivider(canvas, centerX - 48f, dividerY, centerX + 48f, dividerY, palette)
        top += DIVIDER_HEIGHT + DIVIDER_BODY_GAP

        // 正文：诗/词/曲逐行居中；文言文按阅读页口径左对齐，段首行缩进两字（用像素偏移，不用空格字符）
        // 横排与阅读页一致：正文逐行居中（v231 起不再按体裁区分左对齐）
        var bodyTop = top
        for (line in bodyLines) {
            if (line.text.isBlank()) {
                bodyTop += bodyLineHeight * BLANK_LINE_RATIO
                continue
            }
            val x = centerX
            canvas.drawText(line.text, x, baselineOf(bodyTop, bodyLineHeight, bodyPaint), bodyPaint)
            bodyTop += bodyLineHeight
        }

        // 落款：正文末行下方两行处，印章 + 「来自诗文APP」整组在红框内水平居中
        if (withSeal) {
            val footerWidth = footerPaint.measureText(FOOTER_TEXT)
            val groupWidth = SEAL_SIZE + 24f + footerWidth
            val groupLeft = centerX - groupWidth / 2f
            val sealLeft = groupLeft + footerWidth + 24f
            val sealTop = (bodyTop + sealGap)
                .coerceAtMost(height - marginBottom - SEAL_SIZE)
            drawSeal(canvas, sealLeft, sealTop, palette, font)
            footerPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                FOOTER_TEXT, sealLeft - 24f,
                sealTop + SEAL_SIZE / 2f + FOOTER_SIZE * 0.36f, footerPaint
            )
        }
        return bitmap
    }

    // ==================== 竖排：竖向排版、各列顶部对齐 ====================

    private fun renderVertical(
        title: String,
        authorLine: String,
        bodyLines: List<String>,
        palette: Palette,
        font: Typeface,
        theme: Theme,
        marginLeft: Float,
        marginTop: Float,
        marginRight: Float,
        marginBottom: Float,
        minHeight: Int,
        withSeal: Boolean
    ): Bitmap {
        val leftToRight = ReadSettings.isLeftToRight
        // 竖排逐字下落，作者行里的半角空格会变成一段空档，这里去掉
        val author = authorLine.replace(" ", "")
        val baseBody = (48f + (ReadSettings.textSize - 18) * 1.5f).coerceIn(38f, 68f)
        val sealSpan = if (withSeal) FOOTER_GAP + SEAL_SIZE else 0f
        // v234：竖排也允许纵向加高——单行太长时纸面向下延伸（背景只拉中间窄缝），
        // 不再硬把长句拆成多列或压小字号（月下清晖/山高水长 原来的「上下空间不足」即此）
        val maxContentHeight =
            (MAX_HEIGHT - marginTop - sealSpan - marginBottom).coerceAtLeast(420f)
        val maxContentWidth = MAX_WIDTH - marginLeft - marginRight
        val layout = solveVertical(
            title, author, bodyLines, baseBody, maxContentWidth, maxContentHeight
        )

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.body
            textAlign = Paint.Align.CENTER
            textSize = layout.bodySize
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.title
            textAlign = Paint.Align.CENTER
            textSize = layout.titleSize
        }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.accent
            textAlign = Paint.Align.CENTER
            textSize = layout.authorSize
        }
        val footerPaint = footerPaint(palette, font)

        val extent = layout.extent
        val width = (layout.usedWidth + marginLeft + marginRight).toInt().coerceIn(WIDTH, MAX_WIDTH)
        val height = (marginTop + extent + sealSpan + marginBottom)
            .toInt().coerceIn(minHeight, MAX_HEIGHT)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, width, height, theme)

        val sign = if (leftToRight) 1f else -1f
        val titleWidth = layout.titleSize * 1.35f
        val authorWidth = layout.authorSize * 1.35f
        val sectionGap = layout.bodySize * 0.9f
        // 整个列块在纸面内水平居中：先算总宽，再定起笔侧
        val titleBlockWidth = layout.titleColumns.size * (titleWidth + sectionGap * 0.5f)
        val authorBlockWidth =
            if (layout.authorText.isEmpty()) 0f else authorWidth + sectionGap * 0.5f
        val bodyBlockWidth = layout.columns.size * layout.colStep
        val totalWidth = titleBlockWidth + authorBlockWidth + sectionGap + bodyBlockWidth
        // 列块在标注红框内水平居中；列块比红框还宽时从左留白起排
        val contentWidth = width - marginLeft - marginRight
        val blockLeft = (marginLeft + (contentWidth - totalWidth) / 2f)
            .coerceAtLeast(marginLeft * 0.35f)
        var cursor = if (leftToRight) blockLeft else blockLeft + totalWidth
        // v240：列块 + 落款整块在红框内上下居中（画布被拉到纸面原高时会多出空白）
        val blockSpan = extent + sealSpan
        val spareTop = ((height - marginTop - marginBottom - blockSpan) / 2f).coerceAtLeast(0f)
        val blockTop = marginTop + spareTop

        // 标题列（可为多列，全部顶部对齐）
        for (column in layout.titleColumns) {
            val centerX = cursor + sign * titleWidth / 2f
            drawVerticalColumn(canvas, column, centerX, blockTop, layout.titleStep, titlePaint)
            cursor += sign * (titleWidth + sectionGap * 0.5f)
        }

        // 作者列（从标题首字下方起，保持顶部对齐的观感）
        if (layout.authorText.isNotEmpty()) {
            val centerX = cursor + sign * authorWidth / 2f
            val authorStep = layout.authorSize * 1.5f
            drawVerticalColumn(
                canvas, layout.authorText, centerX,
                blockTop + layout.titleSize * 0.9f, authorStep, authorPaint
            )
            cursor += sign * (authorWidth + sectionGap * 0.5f)
        }

        // 竖分隔线
        val dividerX = cursor
        val dividerTop = blockTop
        val dividerBottom = blockTop + extent * 0.92f
        drawDivider(canvas, dividerX, dividerTop, dividerX, dividerBottom, palette)
        cursor += sign * sectionGap

        // 正文列（顶部对齐，列序按方向推进）
        for (column in layout.columns) {
            val centerX = cursor + sign * layout.colStep / 2f
            drawVerticalColumn(canvas, column, centerX, blockTop, layout.charStep, bodyPaint)
            cursor += sign * layout.colStep
        }

        if (withSeal) {
            // 落款：右起竖排放左下（标题对侧），左起竖排放右下
            val sealLeft = if (leftToRight) {
                width - marginRight - SEAL_SIZE
            } else {
                marginLeft
            }
            // 落款跟在列块之后，随整块一起上下居中
            val sealTop = blockTop + extent + FOOTER_GAP
            drawSeal(canvas, sealLeft, sealTop, palette, font)
            footerPaint.textAlign = if (leftToRight) Paint.Align.RIGHT else Paint.Align.LEFT
            val footerX = if (leftToRight) sealLeft - 24f else sealLeft + SEAL_SIZE + 24f
            canvas.drawText(
                FOOTER_TEXT, footerX,
                sealTop + SEAL_SIZE / 2f + FOOTER_SIZE * 0.36f, footerPaint
            )
        }
        return bitmap
    }

    /** 竖排求解：列内容、字号、列距、总高度；超宽先缩字号，最小字号仍超宽则截列补「……」。 */
    private fun solveVertical(
        title: String,
        authorLine: String,
        bodyLines: List<String>,
        baseBody: Float,
        contentWidth: Float,
        availableHeight: Float
    ): VerticalLayout {
        val extraChar = (ReadSettings.charSpacing - 2) * 1.4f
        var size = baseBody
        var best: VerticalLayout?
        while (true) {
            val charStep = size * 1.12f + extraChar.coerceAtLeast(-size * 0.04f)
            val maxChars = (availableHeight / charStep).toInt().coerceAtLeast(1)
            val columns = chunkColumns(bodyLines, maxChars)
            val titleCap = titleSizeCap(title)
            val titleSize = (size * 1.55f).coerceIn(48f, titleCap)
            val titleStep = titleSize * 1.16f
            val titleMaxChars = (availableHeight / titleStep).toInt().coerceAtLeast(1)
            val titleColumns = splitTitleColumns(title, titleMaxChars)
            val authorSize = (size * 0.68f).coerceIn(24f, 42f)
            val colStep = size * 1.9f
            val titleWidth = titleSize * 1.35f
            val authorWidth = if (authorLine.isEmpty()) 0f else authorSize * 1.35f
            val sections = (titleColumns.size * (titleWidth + size * 0.45f)) +
                (if (authorLine.isEmpty()) 0f else authorWidth + size * 0.45f) +
                size * 0.9f
            val used = sections + columns.size * colStep
            val extent = maxOf(
                (titleColumns.maxOfOrNull { it.length } ?: 0) * titleStep,
                if (authorLine.isEmpty()) 0f
                else titleSize * 0.9f + authorLine.length * authorSize * 1.5f,
                (columns.maxOfOrNull { it.length } ?: 0) * charStep
            )
            best = VerticalLayout(
                bodySize = size,
                charStep = charStep,
                colStep = colStep,
                titleSize = titleSize,
                titleStep = titleStep,
                titleColumns = titleColumns,
                authorText = authorLine,
                authorSize = authorSize,
                columns = columns,
                extent = extent,
                usedWidth = used
            )
            if (used <= contentWidth || size <= MIN_BODY_SIZE) break
            size -= 4f
        }
        val base = best ?: return VerticalLayout(
            baseBody, baseBody * 1.12f, baseBody * 1.9f, baseBody * 1.55f, baseBody * 1.8f,
            listOf(title), authorLine, baseBody * 0.68f, bodyLines.ifEmpty { listOf("") }, baseBody * 1.12f,
            contentWidth
        )
        // 最小字号仍超宽：按可容纳列数截断
        val sections = (base.titleColumns.size * (base.titleSize * 1.35f + base.bodySize * 0.45f)) +
            (if (base.authorText.isEmpty()) 0f else base.authorSize * 1.35f + base.bodySize * 0.45f) +
            base.bodySize * 0.9f
        val room = contentWidth - sections
        val maxColumns = (room / base.colStep).toInt()
        if (maxColumns >= 1 && base.columns.size > maxColumns) {
            val kept = base.columns.take(maxColumns).toMutableList()
            kept[kept.size - 1] = ellipsizeVertical(kept.last())
            return VerticalLayout(
                base.bodySize, base.charStep, base.colStep, base.titleSize, base.titleStep,
                base.titleColumns, base.authorText, base.authorSize, kept,
                maxOf(
                    (base.titleColumns.maxOfOrNull { it.length } ?: 0) * base.titleStep,
                    if (base.authorText.isEmpty()) 0f
                    else base.titleSize * 0.9f + base.authorText.length * base.authorSize * 1.5f,
                    kept.maxOfOrNull { it.length }?.times(base.charStep) ?: 0f
                ),
                sections + kept.size * base.colStep
            )
        }
        return base
    }

    /**
     * 按阅读页口径切列：`formatVertical` 已按句读断好行，**一行一列**；
     * 只有某句长过纸面（[maxChars]）才在该句内部折成多列（阅读页会让它超出屏幕，海报只能折）。
     */
    private fun chunkColumns(lines: List<String>, maxChars: Int): List<String> {
        val out = ArrayList<String>()
        for (line in lines) {
            val text = line.trim()
            if (text.isEmpty()) continue
            var rest = text
            while (rest.isNotEmpty()) {
                val take = min(maxChars, rest.length).coerceAtLeast(1)
                out.add(rest.substring(0, take))
                rest = rest.substring(take)
            }
        }
        return if (out.isEmpty()) listOf("") else out
    }

    /**
     * 标题切列：优先在「，、；：」等句读处断开（与阅读页排版一致），单段仍超长才按字数折。
     */
    private fun splitTitleColumns(title: String, maxChars: Int): List<String> {
        if (title.isEmpty()) return emptyList()
        val parts = ArrayList<String>()
        val sb = StringBuilder()
        for (ch in title) {
            sb.append(ch)
            if (ch == '，' || ch == '、' || ch == '；' || ch == '：' || ch == '。' || ch == '？' || ch == '！') {
                parts.add(sb.toString())
                sb.clear()
            }
        }
        if (sb.isNotEmpty()) parts.add(sb.toString())
        val out = ArrayList<String>()
        for (part in parts) {
            var rest = part
            while (rest.isNotEmpty()) {
                val take = min(maxChars, rest.length).coerceAtLeast(1)
                out.add(rest.substring(0, take))
                rest = rest.substring(take)
            }
        }
        return if (out.isEmpty()) listOf(title) else out
    }

    private fun ellipsizeVertical(text: String): String =
        if (text.length <= 1) ELLIPSIS else text.substring(0, text.length - 1) + ELLIPSIS

    /** 单列竖排：字符等距下落，列顶对齐。 */
    private fun drawVerticalColumn(
        canvas: Canvas,
        text: String,
        centerX: Float,
        top: Float,
        step: Float,
        paint: TextPaint
    ) {
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        var baseline = top + (step - textHeight) / 2f - metrics.ascent
        for (ch in text) {
            if (ch == '\n') continue
            canvas.drawText(ch.toString(), centerX, baseline, paint)
            baseline += step
        }
    }

    // ==================== 背景：图片三段式伸缩（顶/底固定，中部纵向拉伸） ====================

    /** 取主题背景图（进程内缓存；解码失败返回 null，调用方仍会照常排版）。 */
    private fun backgroundBitmap(context: Context, theme: Theme): Bitmap? {
        backgroundCache[theme.key]?.let { return it }
        return try {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeResource(context.resources, theme.resId, options)
            if (bitmap != null) backgroundCache[theme.key] = bitmap
            bitmap
        } catch (t: Throwable) {
            null
        }
    }

    /**
     * 按用户标注做「阶梯走廊」拉伸（v239）：
     * 1. 横向：标注的绿色竖带是**上下错开**的——上半幅在右、下半幅在左（避开左上花枝与右下亭台）。
     *    所以逐行选带：某一行只在自己所在的绿带区间里拉宽，其余像素 1:1 平移，
     *    错开的交界落在纸面空白处，角上的图案一根线都不会被拉伸；
     * 2. 纵向：绿色横带贯通全宽，画布加高只拉这一段，上下装饰原样；
     * 3. 画布恰为 1080×纸面原高时，格子与原图完全重合（等于原样拼回）。
     */
    private fun drawBackground(canvas: Canvas, width: Int, height: Int, theme: Theme) {
        val bitmap = backgroundCache[theme.key] ?: return
        val srcWidth = bitmap.width
        val srcHeight = bitmap.height
        val scale = WIDTH / srcWidth.toFloat()
        // 画布比「基准尺寸」宽/高出来的源图当量（≥0）
        val extraW = width / scale - srcWidth
        val extraH = height / scale - srcHeight
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        // v251：垫一层「整图铺满」的不透明底。拼块用整数像素边缘（见下），理论上无缝；
        // 万一取整/滤波留下 1px 缝，透出的是同色纸面而不是透明（透明在黑卡片上就是一道黑缝）。
        canvas.drawBitmap(bitmap, null, Rect(0, 0, width, height), paint)
        val segments = xSegmentsOf(theme)
        val hy0 = theme.stretchY[0].coerceIn(1, srcHeight - 2)
        val hy1 = theme.stretchY[1].coerceIn(hy0 + 1, srcHeight - 1)

        // 网格边界：横向要切在每段绿带的左右沿，纵向切在绿带上下沿与分段行
        val xs = sortedSetOf(0, srcWidth)
        val ys = sortedSetOf(0, srcHeight, hy0, hy1)
        for (seg in segments) {
            xs.add(seg[2].coerceIn(0, srcWidth))
            xs.add(seg[3].coerceIn(0, srcWidth))
            ys.add(seg[0].coerceIn(0, srcHeight))
            ys.add(seg[1].coerceIn(0, srcHeight))
        }
        val xList = xs.toIntArray()
        val yList = ys.toIntArray()

        val src = Rect()
        val dst = Rect()
        for (yi in 0 until yList.size - 1) {
            val y0 = yList[yi]
            val y1 = yList[yi + 1]
            if (y1 <= y0) continue
            val dy0 = yMap(y0, scale, hy0, hy1, extraH)
            val dy1 = yMap(y1, scale, hy0, hy1, extraH)
            if (dy1 - dy0 < 0.01f) continue
            // 纵向边界取整一次，同一条带内所有拼块共用，保证上下边严丝合缝
            val top = Math.round(dy0)
            val bottom = Math.round(dy1)
            if (bottom <= top) continue
            val seg = segOf(segments, (y0 + y1) / 2)
            val ax = seg[2].coerceIn(1, srcWidth - 2)
            val bx = seg[3].coerceIn(ax + 1, srcWidth - 1)
            // 横向边界同样先取整成数组，相邻拼块共用同一个 x
            val lefts = IntArray(xList.size)
            for (xi in xList.indices) {
                lefts[xi] = Math.round(xMap(xList[xi], scale, ax, bx, extraW))
            }
            for (xi in 0 until xList.size - 1) {
                val x0 = xList[xi]
                val x1 = xList[xi + 1]
                if (x1 <= x0) continue
                val left = lefts[xi]
                val right = lefts[xi + 1]
                if (right <= left) continue
                src.set(x0, y0, x1, y1)
                dst.set(left, top, right, bottom)
                canvas.drawBitmap(bitmap, src, dst, paint)
            }
        }
    }

    /** 横向坐标映射：绿带左侧 1:1、带内按比例拉宽、带右侧整体右移。 */
    private fun xMap(x: Int, scale: Float, a: Int, b: Int, extra: Float): Float = when {
        x <= a -> scale * x
        x < b -> scale * (a + (x - a) * ((b - a) + extra) / (b - a))
        else -> scale * (x + extra)
    }

    /** 纵向坐标映射：横带上方 1:1、带内按比例拉高、带下方整体下移。 */
    private fun yMap(y: Int, scale: Float, a: Int, b: Int, extra: Float): Float = when {
        y <= a -> scale * y
        y < b -> scale * (a + (y - a) * ((b - a) + extra) / (b - a))
        else -> scale * (y + extra)
    }

    /** 取某一行所属的横向拉伸分段（超出范围时贴到最近一段）。 */
    private fun segOf(segments: List<IntArray>, y: Int): IntArray {
        for (seg in segments) {
            if (y >= seg[0] && y < seg[1]) return seg
        }
        return if (y < segments[0][0]) segments[0] else segments[segments.size - 1]
    }

    /** 解析 `行起-行止:左-右;...` 形式的横向拉伸分段。 */
    private fun parseX(dsl: String): List<IntArray> = dsl.split(";").map { part ->
        val range = part.substringBefore(":").split("-")
        val band = part.substringAfter(":").split("-")
        intArrayOf(
            range[0].toInt(), range[1].toInt(),
            band[0].toInt(), band[1].toInt()
        )
    }.sortedBy { it[0] }

    private fun xSegmentsOf(theme: Theme): List<IntArray> =
        xSegmentCache.getOrPut(theme.key) { parseX(theme.stretchX) }

    /** 分隔线（横排横线 / 竖排竖线）。 */
    private fun drawDivider(
        canvas: Canvas,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        palette: Palette
    ) {
        canvas.drawLine(
            x1, y1, x2, y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accent
                strokeWidth = DIVIDER_HEIGHT
                alpha = 150
            }
        )
    }

    /**
     * 仿印章落款：朱红方印 + 白文两字竖排居中 + 内框，整枚 80% 不透明（v242 印面改回竖排居中）。
     */
    private fun drawSeal(canvas: Canvas, left: Float, top: Float, palette: Palette, font: Typeface) {
        val size = SEAL_SIZE
        canvas.drawRoundRect(
            RectF(left, top, left + size, top + size),
            size * 0.08f, size * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.seal
                alpha = (255 * SEAL_ALPHA).toInt()
            }
        )
        canvas.drawRoundRect(
            RectF(left + size * 0.10f, top + size * 0.10f, left + size * 0.90f, top + size * 0.90f),
            size * 0.05f, size * 0.05f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = palette.sealInk
                alpha = (120 * SEAL_ALPHA).toInt()
                strokeWidth = size * 0.028f
            }
        )
        val charPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(font, Typeface.BOLD)
            color = palette.sealInk
            alpha = (255 * SEAL_ALPHA).toInt()
            textAlign = Paint.Align.CENTER
            textSize = size * 0.34f
        }
        val metrics = charPaint.fontMetrics
        val cx = left + size / 2f
        val firstBaseline = (top + size * 0.30f) - (metrics.ascent + metrics.descent) / 2f
        val secondBaseline = (top + size * 0.70f) - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(SEAL_TEXT.substring(0, 1), cx, firstBaseline, charPaint)
        canvas.drawText(SEAL_TEXT.substring(1, 2), cx, secondBaseline, charPaint)
    }

    private fun footerPaint(palette: Palette, font: Typeface): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = font
            color = palette.footer
            textSize = FOOTER_SIZE
            letterSpacing = 0.02f
        }

    // ==================== 文本取值与排版工具 ====================

    /** 横排标题基准字号：长诗词名按字数降档（≤8 字 78、≤12 字 68、≤18 字 58、更长 50）。 */
    private fun titleSizeFor(title: String): Float {
        val chars = title.count { !it.isWhitespace() }
        return when {
            chars <= 8 -> TITLE_SIZE
            chars <= 12 -> 68f
            chars <= 18 -> 58f
            else -> 50f
        }
    }

    /** 竖排标题字号上限：同上口径（≤8 字 96、≤12 字 84、≤18 字 72、更长 60）。 */
    private fun titleSizeCap(title: String): Float {
        val chars = title.count { !it.isWhitespace() }
        return when {
            chars <= 8 -> 96f
            chars <= 12 -> 84f
            chars <= 18 -> 72f
            else -> 60f
        }
    }

    /** 原 PoemFormatter.formatTitle 清洗；清洗后为空则退回原文。 */
    private fun titleOf(spec: Spec): String {
        val formatted = PoemFormatter.formatTitle(spec.title)
        return if (formatted.isNotEmpty()) formatted else spec.title.trim()
    }

    /** 作者行：「[朝代] 作者」，与详情页 tv_author_v 文案一致。 */
    private fun authorOf(spec: Spec): String {
        val dynasty = spec.dynasty.trim()
        val author = spec.author.trim()
        return when {
            dynasty.isEmpty() -> author
            author.isEmpty() -> "[$dynasty]"
            else -> "[$dynasty] $author"
        }
    }

    /**
     * 取正文排版文本与「是否逐句成行」。
     * 有体裁时走阅读页同款 PoemFormatter.formatContent；无体裁时清掉残留 HTML 后按行结构判定。
     */
    /**
     * 正文行：**直接取网关 JSON 的 content 自带的换行**（一联/一句一行），
     * 不再经过 `formatContent` / `formatVertical` 二次断句（v230 用户口径：「断句从 json 直接取，不要乱改」）。
     */
    private fun bodyLinesOf(spec: Spec): List<String> {
        val raw = spec.content
        if (raw.isBlank()) return emptyList()
        val text = raw
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
        val lines = sanitize(text).split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        return if (lines.isEmpty()) listOf(sanitize(raw)) else lines
    }

    /**
     * 清掉正文里的空白与隐形字符（v227）。
     *
     * 在线诗文常夹全角空格 `U+3000`、不换行空格 `U+00A0`、零宽字符等，自绘字体没有这些字形，
     * 会画成方框或留一段莫名其妙空档（v226 只把它们换成半角空格，缝隙仍在）。阅读页
     * `formatContent` 本来就把空格全部删掉，这里保持一致：除换行外的空白一律丢弃。
     */
    private fun sanitize(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch == '\n') {
                sb.append(ch)
            } else if (!isBlankChar(ch)) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** 空白或不可见、但会占位的字符。 */
    private fun isBlankChar(ch: Char): Boolean {
        if (ch.isWhitespace()) return true
        return when (ch) {
            '\u00A0', '\u00AD', '\u115F', '\u1160', '\u180E', '\u2007', '\u202F',
            '\u200B', '\u200C', '\u200D', '\u200E', '\u200F',
            '\u2060', '\u2061', '\u2062', '\u2063', '\u2064',
            '\u2800', '\u3164', '\uFEFF', '\uFFA0' -> true
            // v232：U+25A1「□」是原文缺字标记，必须保留（用户要求）
            '\uFFFD', '\uFFFC' -> true
            else -> ch.code < 0x20 || ch.code == 0x7F
        }
    }

    /** 主题文字配色：正文/标题用主题墨色，作者行与页脚用主题强调色，印章统一朱红。 */
    private fun paletteOf(theme: Theme): Palette = Palette(
        title = theme.ink,
        body = theme.ink,
        accent = theme.accent,
        footer = theme.accent,
        seal = 0xFFA83A2C.toInt(),
        sealInk = 0xFFFBF6EC.toInt()
    )

    /**
     * 横排「排版行」：**保留 JSON 自带的断句**，一行原样一行；
     * 只有整行宽度超过纸面时才按宽度硬折（不再按标点二次断句，避免改动原断句）。
     */
    private fun wrapSourceLines(
        sourceLines: List<String>,
        paint: TextPaint,
        maxWidth: Float
    ): List<LayoutLine> {
        val out = ArrayList<LayoutLine>()
        for (raw in sourceLines) {
            val line = raw.trim()
            if (line.isEmpty()) {
                if (out.isNotEmpty() && out.last().text.isNotEmpty()) out.add(LayoutLine(""))
                continue
            }
            var rest = line
            while (rest.isNotEmpty()) {
                if (paint.measureText(rest) <= maxWidth) {
                    out.add(LayoutLine(rest))
                    break
                }
                var count = paint.breakText(rest, true, maxWidth, null)
                if (count <= 0) count = 1
                out.add(LayoutLine(rest.substring(0, count)))
                rest = rest.substring(count)
            }
        }
        return if (out.isEmpty()) listOf(LayoutLine("")) else out
    }

    /** 正文块总高（空行按 [BLANK_LINE_RATIO] 行算）。 */
    private fun bodyHeightOf(lines: List<LayoutLine>, lineHeight: Float): Float {
        var height = 0f
        for (line in lines) {
            height += if (line.text.isBlank()) lineHeight * BLANK_LINE_RATIO else lineHeight
        }
        return height
    }

    /** 按宽度换行（保留空行）。 */
    private fun wrapLines(text: String, paint: TextPaint, maxWidth: Float): List<String> {
        val out = ArrayList<String>()
        for (raw in text.split("\n")) {
            val line = raw.trim()
            if (line.isEmpty()) {
                out.add("")
                continue
            }
            var rest = line
            while (rest.isNotEmpty()) {
                var count = paint.breakText(rest, true, maxWidth, null)
                if (count <= 0) count = 1
                out.add(rest.substring(0, count))
                rest = rest.substring(count)
            }
        }
        return if (out.isEmpty()) listOf("") else out
    }

    /** 截断到指定宽度并补省略号。 */
    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        var body = text
        while (body.isNotEmpty() && paint.measureText(body + ELLIPSIS) > maxWidth) {
            body = body.substring(0, body.length - 1)
        }
        return body + ELLIPSIS
    }

    /** 单行基线：行内垂直居中（ascent 为负，减去后得到基线）。 */
    private fun baselineOf(top: Float, lineHeight: Float, paint: TextPaint): Float {
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        return top + (lineHeight - textHeight) / 2f - metrics.ascent
    }
}
