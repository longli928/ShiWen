package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Html
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.ArrayList
import java.util.HashMap
import java.util.Locale

/**
 * 详情页主线程使用；停止后再次朗读从全文开头开始，不模拟 MP3 暂停或进度。
 *
 * 注入点：三个诗词详情页 smali new-instance + <init>(Activity,String,String)（toggle/
 * stop/shutdown 由页面按钮与生命周期调用）；showText/showBookArea/forBook 供 gateway
 * 其它页面（PhraseResult/PosterDialogs/BookAiEntry）静态调用。
 */
@Suppress("DEPRECATION")
class SystemSpeech private constructor(
    activity: Activity,
    title: String?,
    content: String?,
    audioChrome: Boolean
) {
    private val main = Handler(Looper.getMainLooper())
    private val chunks = ArrayList<String>()
    private var activity: Activity? = activity
    private var button: Button? = null
    private var engine: TextToSpeech? = null
    private var iconIdle = 0
    private var iconBusy = 0
    private var lastTitle: String? = title
    private var lastContent: String? = content
    private var initializing = false
    private var ready = false
    private var requested = false
    private var destroyed = false
    private var engineGeneration = 0
    private var nextChunk = 0
    private var utteranceSequence = 0L
    private var currentUtterance: String? = null

    /** 典籍页模式（true 时 AI 填充前恢复被原版折叠的译文/赏析底栏按钮）。 */
    private var bookMode = false

    private var translationBusy = false
    private var analysisBusy = false
    private var zhujieBusy = false

    /** 按需加载标记：每个栏目在单个页面生命周期内只请求一次（v322 / D-177）。 */
    private var zhujieStarted = false
    private var translationStarted = false
    private var analysisStarted = false

    private val initTimeout = Runnable {
        if (initializing) fail("系统语音初始化超时，请检查文字转语音设置后重试。")
    }
    private val utteranceTimeout = Runnable {
        if (requested && currentUtterance != null) {
            fail("系统语音未完成朗读，请检查语音引擎后重试。")
        }
    }

    init {
        this.bookMode = !audioChrome
        if (audioChrome) {
            button = activity.findViewById<Button>(0x7f09002d)
            activity.findViewById<View>(0x7f0900f5).visibility = View.VISIBLE
            val obsolete = intArrayOf(0x7f090033, 0x7f090034, 0x7f09011f, 0x7f09016c)
            for (id in obsolete) activity.findViewById<View>(id).visibility = View.GONE
            // 朗读按钮恢复原 App 自带图标（btn_audio 本来的 @mipmap/audio，播放中切 @mipmap/ic_pause）。
            iconIdle = mipmap(activity, "audio")
            iconBusy = mipmap(activity, "ic_pause")
            button!!.text = null
        }
        lastTitle = title
        lastContent = content
        lastTitleStatic = title
        lastContentStatic = content
        // v322（D-177）：AI 内容改为「点哪个页签才生成哪个」，页面打开不再并发三路请求；
        // 这里只把典籍页被空数组契约折叠的底栏入口恢复出来，不触发网络。
        // 页签点击由各详情页 selectTab 调 loadZhujie/loadTranslation/loadAnalysis。
        if (bookMode) {
            showBookArea(activity, "fanyi")
            showBookArea(activity, "shangxi")
        }
        // 底栏“赏析”后追加“问AI”标签：跳转 AI 问答页（自由提问，附本诗原文）。
        attachAskTab(activity)
        // v65：阅读区排版放宽（字号/行距/字距），典籍与诗文页共用。
        relaxTypography(activity)
        val body = plainText(content)
        if (body.isNotEmpty() && audioChrome) {
            val heading = plainText(title)
            split(if (heading.isEmpty()) body else "$heading。\n$body")
        }
        if (audioChrome) updateButton()
    }

    constructor(activity: Activity, title: String?, content: String?) :
            this(activity, title, content, true)

    /** 用户点「注解」页签时调用；单页只请求一次。 */
    fun loadZhujie() {
        if (zhujieStarted) return
        zhujieStarted = true
        val target = firstTextView("tv_poem_zhujie", "tv_book_zhujie") ?: return
        requestZhujie(target)
    }

    /** 用户点「译文」页签时调用；单页只请求一次。 */
    fun loadTranslation() {
        if (translationStarted) return
        translationStarted = true
        fillTranslation(firstTextView("tv_poem_fanyi", "tv_book_fanyi"))
    }

    /** 用户点「赏析」页签时调用；单页只请求一次。 */
    fun loadAnalysis() {
        if (analysisStarted) return
        analysisStarted = true
        fillAnalysis(firstTextView("tv_poem_shangxi", "tv_book_shangxi"))
    }

    /** 依序探测多个候选 id 的 TextView（诗词页/典籍页布局差异）。 */
    private fun firstTextView(vararg names: String): TextView? {
        for (name in names) {
            val view = textView(name)
            if (view != null) return view
        }
        return null
    }

    private fun textView(name: String): TextView? {
        return try {
            val act = activity ?: return null
            val id = act.resources.getIdentifier(name, "id", act.packageName)
            val view = if (id != 0) act.findViewById<TextView>(id) else null
            view
        } catch (ignored: Throwable) {
            null
        }
    }

    /** 页面打开后异步生成 AI 译文并填充到译文区。 */
    private fun fillTranslation(target: TextView?) {
        if (target == null || translationBusy) return
        val act = activity ?: return
        // 未登录也先恢复底栏按钮（v65 空数组契约下 z() 会折叠注解/译文/赏析按钮）。
        if (bookMode) showBookArea(act, "fanyi")
        if (!requireLogin(target)) return
        translationBusy = true
        applyWithFontFallback(target, "AI 译文正在生成，请稍候…")
        Thread(Runnable {
            try {
                val answer = PoetryApi(HttpTransport())
                    .askComplete(aiQuestion("翻译文"), plainText(lastContent))
                postAi(
                    target,
                    if (answer.isEmpty()) "本次未返回译文，请稍后重试。"
                    else LegacyAdapter.padded(MarkdownLite.format(answer))
                )
            } catch (failure: IOException) {
                postAi(target, PoetryApi.userMessage(failure))
            }
        }, "cp-ai-translation").start()
    }

    /** 页面打开后异步生成 AI 赏析并填充到赏析区（赏析/背景/关键词/情感多段）。 */
    private fun fillAnalysis(target: TextView?) {
        if (target == null || analysisBusy) return
        val act = activity ?: return
        if (bookMode) showBookArea(act, "shangxi")
        if (!requireLogin(target)) return
        analysisBusy = true
        applyWithFontFallback(target, "AI 赏析正在生成，请稍候…")
        Thread(Runnable {
            try {
                val ai: JSONObject = PoetryApi(HttpTransport())
                    .analyseComplete(plainText(lastTitle), plainText(lastContent), authorText(), "")
                val out = StringBuilder()
                appendSection(out, "【AI 赏析】", MarkdownLite.format(LegacyAdapter.text(ai, "appreciation")))
                appendSection(out, "【创作背景】", MarkdownLite.format(LegacyAdapter.text(ai, "background")))
                appendSection(out, "【关键词】", joinArray(ai.optJSONArray("keywords")))
                appendSection(out, "【情感】", joinArray(ai.optJSONArray("emotions")))
                postAi(
                    target,
                    if (out.isEmpty()) "本次未返回赏析内容，请稍后重试。"
                    else LegacyAdapter.padded(out.toString())
                )
            } catch (failure: IOException) {
                postAi(target, PoetryApi.userMessage(failure))
            }
        }, "cp-ai-analysis").start()
    }

    /** AI 提问模板：作者《题》+后缀。 */
    private fun aiQuestion(suffix: String): String {
        val author = authorText()
        val name = plainText(lastTitle)
        return author + "《" + (if (name.isNotEmpty()) name else "本诗") + "》" + suffix
    }

    private fun authorText(): String {
        return try {
            val view = textView("tv_author_v")
            view?.text?.toString()?.trim { it <= ' ' } ?: ""
        } catch (ignored: Throwable) {
            ""
        }
    }

    private fun requireLogin(target: TextView): Boolean {
        val act = activity ?: return false
        if (TokenStore.token(act).isNotEmpty()) return true
        applyWithFontFallback(target, "此功能需要登录。请到「系统设置 → 账户与登录」中登录后使用。")
        return false
    }

    private fun postAi(target: TextView?, message: String) {
        main.post {
            if (destroyed || activity == null || activity!!.isFinishing) return@post
            translationBusy = false
            analysisBusy = false
            applyWithFontFallback(target!!, message)
        }
    }

    /** 点注解区：就地请求 AI 注解（问题=作者《题》注解，附正文），显示回原位置。 */
    private fun requestZhujie(target: TextView) {
        if (zhujieBusy || activity == null || activity!!.isFinishing) return
        val act = activity!!
        if (TokenStore.token(act).isEmpty()) {
            applyWithFontFallback(target, "登录后点此处生成 AI 注解。请到「系统设置 → 账户与登录」中登录后使用。")
            return
        }
        zhujieBusy = true
        applyWithFontFallback(target, "正在生成 AI 注解…")
        val question = zhujieQuestion()
        val context = plainText(lastContent)
        Thread(Runnable {
            try {
                val answer = PoetryApi(HttpTransport())
                    .askComplete(question, if (context.isEmpty()) null else context)
                main.post {
                    if (destroyed || activity == null || activity!!.isFinishing) return@post
                    zhujieBusy = false
                    applyWithFontFallback(
                        target,
                        if (answer.isEmpty()) "本次未返回注解，请稍后再点重试。"
                        else LegacyAdapter.padded(MarkdownLite.format(answer))
                    )
                }
            } catch (failure: IOException) {
                main.post {
                    if (destroyed || activity == null || activity!!.isFinishing) return@post
                    zhujieBusy = false
                    applyWithFontFallback(target, PoetryApi.userMessage(failure))
                }
            }
        }, "cp-zhujie").start()
    }

    /** 注解提问：优先带作者（tv_author_v 文本），如 “李白《静夜思》注解”。 */
    private fun zhujieQuestion(): String {
        var author = ""
        try {
            val act = activity ?: return ""
            val id = act.resources.getIdentifier("tv_author_v", "id", act.packageName)
            val view = if (id != 0) act.findViewById<TextView>(id) else null
            if (view != null) author = view.text.toString().trim { it <= ' ' }
        } catch (ignored: Throwable) {
            // 无作者视图则省略作者。
        }
        val title = plainText(lastTitle)
        return author + "《" + (if (title.isNotEmpty()) title else "本诗") + "》注解"
    }

    fun toggle() {
        if (destroyed || activity == null || activity!!.isFinishing) return
        if (requested) {
            stop()
            return
        }
        if (chunks.isEmpty()) {
            GwToast.show(activity!!, "暂无可朗读的正文。")
            return
        }
        requested = true
        nextChunk = 0
        updateButton()
        if (ready) speakNext() else if (!initializing) initialize()
    }

    fun stop() {
        if (destroyed) return
        requested = false
        currentUtterance = null
        nextChunk = 0
        main.removeCallbacks(utteranceTimeout)
        if (initializing) {
            releaseEngine()
        } else if (engine != null) {
            try {
                if (engine!!.stop() == TextToSpeech.ERROR) releaseEngine()
            } catch (unavailable: RuntimeException) {
                releaseEngine()
            }
        }
        updateButton()
    }

    fun shutdown() {
        if (destroyed) return
        destroyed = true
        requested = false
        currentUtterance = null
        releaseEngine()
        main.removeCallbacksAndMessages(null)
        chunks.clear()
        button = null
        activity = null
    }

    private fun initialize() {
        initializing = true
        val generation = ++engineGeneration
        try {
            engine = TextToSpeech(activity!!.applicationContext, TextToSpeech.OnInitListener { status ->
                // 即使构造期间同步回调，也等 engine 赋值完成后再处理。
                main.post { initialized(generation, status) }
            })
            main.postDelayed(initTimeout, 15000L)
        } catch (unavailable: RuntimeException) {
            fail("系统语音不可用，请安装或启用中文文字转语音引擎后重试。")
        }
    }

    private fun initialized(generation: Int, status: Int) {
        if (destroyed || generation != engineGeneration || !initializing) return
        main.removeCallbacks(initTimeout)
        initializing = false
        if (status != TextToSpeech.SUCCESS || engine == null) {
            fail("系统语音不可用，请安装或启用中文文字转语音引擎后重试。")
            return
        }
        try {
            val language = engine!!.isLanguageAvailable(Locale.CHINA)
            if (!checkLanguage(language)) return
            if (!checkLanguage(engine!!.setLanguage(Locale.CHINA))) return
            val listenerStatus: Int = if (Build.VERSION.SDK_INT >= 15) {
                ProgressApi15.listen(engine!!, this, generation)
            } else {
                engine!!.setOnUtteranceCompletedListener {
                    utteranceFinished(generation, it, false)
                }
            }
            if (listenerStatus == TextToSpeech.ERROR) {
                fail("系统语音回调不可用，请切换语音引擎后重试。")
                return
            }
            ready = true
            if (requested) speakNext()
        } catch (unavailable: RuntimeException) {
            fail("无法准备中文朗读，请检查系统文字转语音设置后重试。")
        }
    }

    private fun checkLanguage(language: Int): Boolean {
        if (language == TextToSpeech.LANG_MISSING_DATA) {
            fail("当前语音引擎缺少中文数据，请在系统文字转语音设置中安装中文后重试。")
            return false
        }
        if (language < TextToSpeech.LANG_AVAILABLE) {
            fail("当前语音引擎不支持中文，请切换支持中文的系统语音引擎后重试。")
            return false
        }
        return true
    }

    private fun speakNext() {
        if (destroyed || !requested || !ready) return
        if (activity == null || activity!!.isFinishing) {
            stop()
            return
        }
        if (nextChunk == chunks.size) {
            requested = false
            currentUtterance = null
            updateButton()
            return
        }
        val text = chunks[nextChunk]
        val utterance = "poem-" + ++utteranceSequence
        currentUtterance = utterance
        val params = HashMap<String, String>()
        params[TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID] = utterance
        try {
            if (engine!!.speak(text, TextToSpeech.QUEUE_FLUSH, params) == TextToSpeech.ERROR) {
                fail("中文朗读失败，请检查语音数据或切换系统语音引擎后重试。")
                return
            }
            // API 14 没有单独的错误回调，也为引擎失联、漏回调保留恢复出口。
            main.postDelayed(utteranceTimeout, maxOf(30000L, text.length * 600L))
        } catch (unavailable: RuntimeException) {
            fail("中文朗读失败，请检查系统语音引擎后重试。")
        }
    }

    private fun utteranceFinished(generation: Int, id: String?, failed: Boolean) {
        main.post {
            if (destroyed || generation != engineGeneration || !requested
                || id == null || id != currentUtterance
            ) return@post
            main.removeCallbacks(utteranceTimeout)
            currentUtterance = null
            if (failed) {
                fail("中文朗读失败，请检查语音数据或切换系统语音引擎后重试。")
            } else {
                nextChunk++
                speakNext()
            }
        }
    }

    private fun fail(message: String) {
        val notify = requested && !destroyed && activity != null && !activity!!.isFinishing
        requested = false
        currentUtterance = null
        nextChunk = 0
        releaseEngine()
        updateButton()
        if (notify) GwToast.show(activity!!, message, Toast.LENGTH_LONG)
    }

    private fun releaseEngine() {
        engineGeneration++
        ready = false
        initializing = false
        main.removeCallbacks(initTimeout)
        main.removeCallbacks(utteranceTimeout)
        val previous = engine
        engine = null
        if (previous != null) {
            try {
                previous.stop()
            } catch (unavailable: RuntimeException) {
                // 引擎可能已退出，仍继续释放绑定。
            }
            try {
                previous.shutdown()
            } catch (unavailable: RuntimeException) {
                // 生命周期清理不能依赖第三方语音服务仍在线。
            }
        }
    }

    private fun updateButton() {
        val btn = button ?: return
        btn.visibility = View.VISIBLE
        btn.isEnabled = true
        val icon = if (requested) iconBusy else iconIdle
        if (icon != 0) btn.setBackgroundResource(icon)
        btn.contentDescription = if (requested) "停止朗读" else "使用系统中文语音朗读全文"
    }

    private fun split(text: String) {
        var start = 0
        while (start < text.length) {
            var end = minOf(start + MAX_CHUNK_LENGTH, text.length)
            if (end < text.length) {
                if (Character.isHighSurrogate(text[end - 1])) end--
                var i = end - 1
                while (i > start) {
                    if ("。！？；，、.!?;,:：\n \t".indexOf(text[i]) >= 0) {
                        end = i + 1
                        break
                    }
                    i--
                }
            }
            val part = text.substring(start, end).trim { it <= ' ' }
            if (part.isNotEmpty()) chunks.add(part)
            start = end
        }
    }

    companion object {
        private const val MAX_CHUNK_LENGTH = 500

        /** 问AI 跳转用的静态标题/正文（构造时尚未保存到实例前的点击也可用）。 */
        private var lastTitleStatic: String? = null
        private var lastContentStatic: String? = null

        /** v65：典籍阅读页入口——无音频控件（典籍布局没有 btn_audio），只做 AI 填充与问AI 标签。 */
        @JvmStatic
        fun forBook(activity: Activity, title: String?, content: String?): SystemSpeech {
            return SystemSpeech(activity, title, content, false)
        }

        /**
         * v65 阅读区排版放宽：字号 ×1.18、行距加成 + 倍率 1.6、字距 0.05em（API21+，反射调用
         * 兼容老编译桩）。tag 防重复进入叠乘。
         */
        @JvmStatic
        internal fun relaxTypography(activity: Activity) {
            try {
                val names = arrayOf(
                    "tv_book_content", "tv_book_zhujie", "tv_book_fanyi", "tv_book_shangxi",
                    "tv_poem_content", "tv_poem_zhujie", "tv_poem_fanyi", "tv_poem_shangxi"
                )
                for (name in names) {
                    val id = activity.resources.getIdentifier(name, "id", activity.packageName)
                    val raw: TextView? = if (id != 0) activity.findViewById<TextView>(id) else null
                    val view = raw ?: continue
                    if ("gw_relaxed" == view.tag) continue
                    view.tag = "gw_relaxed"
                    view.setTextSize(TypedValue.COMPLEX_UNIT_PX, view.textSize * 1.18f)
                    view.setLineSpacing(
                        Math.round(4 * activity.resources.displayMetrics.density).toFloat(), 1.6f
                    )
                    if (Build.VERSION.SDK_INT >= 21) {
                        try {
                            TextView::class.java.getMethod(
                                "setLetterSpacing", Float::class.javaPrimitiveType
                            ).invoke(view, 0.05f)
                        } catch (ignored: Throwable) {
                            // 个别 ROM 缺方法时跳过字距。
                        }
                    }
                }
            } catch (ignored: Throwable) {
                // 布局差异时静默跳过。
            }
        }

        /** 每次章节渲染都恢复底栏入口，不依赖 AI 文本、请求状态或登录状态。 */
        @JvmStatic
        fun showBookArea(activity: Activity, area: String) {
            try {
                val names = if (area == "fanyi") {
                    arrayOf("rl_zhujie", "tv_zhujie", "rl_fanyi", "tv_fanyi")
                } else {
                    arrayOf("rl_shangxi", "tv_shangxi")
                }
                for (name in names) {
                    val id = activity.resources.getIdentifier(name, "id", activity.packageName)
                    val view = if (id != 0) activity.findViewById<View>(id) else null
                    if (view != null && view.visibility != View.VISIBLE) view.visibility = View.VISIBLE
                }
            } catch (ignored: Throwable) {
                // 布局差异时静默跳过（内容仍会填充）。
            }
        }

        /** 底栏注入“问AI”标签（等权一格，样式对齐原四个标签），点击打开问答页。 */
        private fun attachAskTab(activity: Activity) {
            try {
                val barId = activity.resources
                    .getIdentifier("ll_bottom_bar", "id", activity.packageName)
                val bar = if (barId != 0) activity.findViewById<ViewGroup>(barId) else null
                if (bar == null || bar.findViewWithTag<View>("gateway_ask_tab") != null) return
                // 布局原生已有 tv_ask 问AI 项（Kotlin 重写版）时不再追加，避免重复。
                val nativeAskId = activity.resources
                    .getIdentifier("tv_ask", "id", activity.packageName)
                if (nativeAskId != 0 && bar.findViewById<View>(nativeAskId) != null) return
                val cell = RelativeLayout(activity)
                cell.tag = "gateway_ask_tab"
                cell.gravity = Gravity.CENTER
                val label = TextView(activity)
                label.text = "问AI"
                label.typeface = LoginEntry.appFont(activity)
                label.tag = "gateway_ask_tab"
                label.setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    dim(activity, "x36", dp(activity, 13)).toFloat()
                )
                label.gravity = Gravity.CENTER
                val colorId = activity.resources.getIdentifier("color_poem_content", "color", activity.packageName)
                label.setTextColor(if (colorId != 0) activity.resources.getColor(colorId) else 0xff555555.toInt())
                val selector = activity.resources.getIdentifier(
                    "selector_poemdetail_item_bg", "drawable", activity.packageName
                )
                if (selector != 0) label.setBackgroundResource(selector)
                val side = dim(activity, "x120", dp(activity, 44))
                val labelLayout = RelativeLayout.LayoutParams(side, side)
                labelLayout.addRule(RelativeLayout.CENTER_IN_PARENT)
                label.layoutParams = labelLayout
                label.setOnClickListener {
                    AskEntry.open(activity, plainText(lastTitleStatic), plainText(lastContentStatic))
                }
                cell.addView(label)
                val layout = android.widget.LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f
                )
                bar.addView(cell, layout)
            } catch (ignored: Throwable) {
                // 底栏结构与预期不符时静默跳过。
            }
        }

        private fun appendSection(out: StringBuilder, heading: String, body: String?) {
            if (body == null || body.isEmpty()) return
            if (out.isNotEmpty()) out.append('\n')
            out.append(heading).append('\n').append(body)
        }

        private fun joinArray(items: JSONArray?): String {
            if (items == null) return ""
            val joined = StringBuilder()
            for (i in 0 until items.length()) {
                val item = items.optString(i, "")
                if (item.isEmpty()) continue
                if (joined.isNotEmpty()) joined.append('、')
                joined.append(item)
            }
            return joined.toString()
        }

        private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

        private fun dp(context: Context, value: Int): Int =
            Math.round(value * context.resources.displayMetrics.density)

        private fun mipmap(activity: Activity, name: String): Int {
            return try {
                activity.resources.getIdentifier(name, "mipmap", activity.packageName)
            } catch (ignored: Throwable) {
                0
            }
        }

        /**
         * 文本写入 TextView，带缺字字体保底（供详情页与词典弹窗共用）：
         * 当前字体（霞鹜新致宋）缺字形时整段回退系统默认字体，避免生僻字显示成方块
         * （API≥23 用 Paint.hasGlyph 精确检测；低版本对 BMP 外字符直接回退）。
         */
        @JvmStatic
        fun showText(view: TextView, text: String?) {
            applyWithFontFallback(view, text)
        }

        private fun applyWithFontFallback(view: TextView, text: String?) {
            view.text = text
            if (view.typeface == null || Typeface.DEFAULT == view.typeface) return
            if (!fontCovers(view, text)) view.typeface = Typeface.DEFAULT
        }

        private fun fontCovers(view: TextView, text: String?): Boolean {
            if (Build.VERSION.SDK_INT >= 23) {
                try {
                    val probe = Paint()
                    probe.typeface = view.typeface
                    var i = 0
                    while (i < text!!.length) {
                        val codePoint = text.codePointAt(i)
                        if (codePoint >= 0x2E80 && !hasGlyph(probe, String(Character.toChars(codePoint)))) {
                            return false
                        }
                        i += Character.charCount(codePoint)
                    }
                    return true
                } catch (ignored: Throwable) {
                    // 检测失败按含生僻字处理，保底回退。
                    return !hasRare(text)
                }
            }
            return !hasRare(text)
        }

        /** Paint.hasGlyph 为 API 23+，旧编译 jar 无此符号，用反射调用。 */
        @Throws(Exception::class)
        private fun hasGlyph(probe: Paint, value: String): Boolean {
            val result = probe.javaClass.getMethod("hasGlyph", String::class.java).invoke(probe, value)
            return result !is Boolean || result
        }

        /** 低版本兜底：文本含 BMP 之外字符（CJK 扩展 B 起）即认为可能缺字。 */
        private fun hasRare(text: String?): Boolean {
            if (text == null) return false
            var i = 0
            while (i < text.length) {
                val codePoint = text.codePointAt(i)
                if (codePoint > 0xFFFF) return true
                i += Character.charCount(codePoint)
            }
            return false
        }

        private fun plainText(value: String?): String {
            if (value == null) return ""
            return Html.fromHtml(
                value.replace("\r\n", "\n").replace('\r', '\n').replace("\n", "<br>")
            ).toString().replace('\u00A0', ' ').replace('　', ' ')
                .trim { it <= ' ' }
        }
    }

    // 隔离 API 15 类型，Android 4.0 / API 14 只加载旧版完成监听器。
    private object ProgressApi15 {
        fun listen(engine: TextToSpeech, owner: SystemSpeech, generation: Int): Int {
            return engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) {}
                override fun onDone(utteranceId: String) {
                    owner.utteranceFinished(generation, utteranceId, false)
                }

                @Suppress("OVERRIDE_DEPRECATION")
                override fun onError(utteranceId: String) {
                    owner.utteranceFinished(generation, utteranceId, true)
                }
            })
        }
    }
}
