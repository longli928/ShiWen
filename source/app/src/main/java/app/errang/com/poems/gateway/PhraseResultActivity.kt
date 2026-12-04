package app.errang.com.poems.gateway

import android.app.Activity
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.IOException

/**
 * 词句 AI 查询结果页：打开即请求并转圈，回答 MD 排版+字体保底展示。
 * 右上角收藏按钮复用 App 收藏图标（selector_favorite_poem）：
 * 从回答提取《作品名》+作者 → 按作者+诗名双重匹配新站条目（防重名错收）
 * → 写本地收藏 p.db（已登录同时云端）。
 *
 * 注入点/调用方：DictionaryEntry（Intent EXTRA_PHRASE 启动）等词句查询入口。
 */
@Suppress("DEPRECATION")
class PhraseResultActivity : Activity(), View.OnClickListener {

    private var favoriteButton: ImageView? = null
    private var answerView: TextView? = null
    private var waiting: LinearLayout? = null
    private var font: Typeface? = null
    private var busy = false
    private var answer: String = ""
    private var favorited = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        font = LoginEntry.appFont(this)
        val phrase = if (intent == null) "" else (intent.getStringExtra(EXTRA_PHRASE) ?: "")
        answer = if (intent == null) "" else safe(intent.getStringExtra(EXTRA_ANSWER))
        setContentView(buildUi(phrase))
        if (answer.length == 0) requestAnswer(phrase)
    }

    private fun buildUi(phrase: String): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        // v90：夜间适配——页面底色复用 colorPrimary（values-night 自动深色），不再硬编码白。
        root.setBackgroundColor(LoginEntry.nightBackground(this))

        val statusBar = View(this)
        statusBar.setBackgroundColor(LoginEntry.nightBackground(this))
        statusBar.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, statusBarHeight())
        root.addView(statusBar)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setBackgroundColor(LoginEntry.nightBackground(this))
        header.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dim("x130", dp(52)))
        header.addView(backIcon(), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val title = TextView(this)
        title.text = if (phrase.length > 0) "「" + phrase + "」" else "词句查询"
        title.typeface = font
        title.setSingleLine(true)
        title.setTextColor(LoginEntry.nightTitle(this))
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(17)).toFloat())
        header.addView(title, LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val button = ImageView(this)
        button.tag = "favorite"
        button.setOnClickListener(this)
        val favoriteIcon = resources.getIdentifier(
            "selector_favorite_poem", "drawable", packageName)
        if (favoriteIcon != 0) button.setBackgroundResource(favoriteIcon)
        val iconSide = dim("x72", dp(26))
        val favoriteLayout = LinearLayout.LayoutParams(iconSide, iconSide)
        val iconPad = dim("x30", dp(10))
        favoriteLayout.setMargins(iconPad, 0, iconPad, 0)
        button.layoutParams = favoriteLayout
        header.addView(button)
        favoriteButton = button
        root.addView(header)

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        val bodyPad = dim("x50", dp(18))
        body.setPadding(bodyPad, bodyPad, bodyPad, bodyPad)
        scroll.addView(body, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val waitingView = LinearLayout(this)
        waitingView.orientation = LinearLayout.HORIZONTAL
        waitingView.gravity = Gravity.CENTER
        val spinner = ProgressBar(this)
        spinner.isIndeterminate = true
        waitingView.addView(spinner, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val waitingLabel = TextView(this)
        waitingLabel.text = "AI 正在检索出处与释义…"
        waitingLabel.typeface = font
        waitingLabel.setTextColor(0xff8a8a8a.toInt())
        waitingLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dim("x38", dp(13)).toFloat())
        waitingLabel.setPadding(dp(8), 0, 0, 0)
        waitingView.addView(waitingLabel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        body.addView(waitingView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        waiting = waitingView

        val answerTextView = TextView(this)
        answerTextView.typeface = font
        answerTextView.setTextColor(LoginEntry.nightTitle(this))
        answerTextView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        answerTextView.setLineSpacing(dp(4).toFloat(), 1f)
        body.addView(answerTextView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        answerView = answerTextView
        if (answer.length > 0) showAnswer(answer)
        return root
    }

    /** 页面打开后请求 AI 回答（带转圈），完成后填充。 */
    private fun requestAnswer(phrase: String) {
        waiting?.visibility = View.VISIBLE
        Thread(object : Runnable {
            override fun run() {
                var result: String
                try {
                    val text = PoetryApi(HttpTransport())
                        .askComplete("「" + phrase + "」出自哪里，是什么意思", null)
                    result = if (text.length == 0) "本次未返回结果，请稍后重试。" else text
                } catch (failure: IOException) {
                    result = PoetryApi.userMessage(failure)
                }
                val message = result
                runOnUiThread(object : Runnable {
                    override fun run() {
                        answer = message
                        showAnswer(message)
                    }
                })
            }
        }, "cp-phrase-answer").start()
    }

    private fun showAnswer(text: String) {
        waiting?.visibility = View.GONE
        answerView?.let { view ->
            SystemSpeech.showText(view, LegacyAdapter.padded(MarkdownLite.format(text)))
        }
    }

    override fun onClick(view: View) {
        val tag = view.tag.toString()
        if ("back" == tag) {
            finish()
            return
        }
        if ("favorite" == tag) favoriteSource()
    }

    /**
     * 收藏出处作品：调用诗文「在线搜索」AI 接口（与 SearchEntry 同一套 askComplete
     * 名称/作者/原文三段返回），把返回的诗文加入收藏（本地仓 ai:xxx + p.db 本地收藏 type=3）。
     */
    private fun favoriteSource() {
        if (busy || favorited) return
        val title = LegacyAdapter.extractWorkTitle(answer)
        if (title.length == 0) {
            GwToast.show(this, "回答中未识别到《出处作品名》，无法收藏。")
            return
        }
        val author = LegacyAdapter.extractWorkAuthor(answer)
        busy = true
        GwToast.show(this, "正在收藏《" + title + "》…")
        Thread(object : Runnable {
            override fun run() {
                try {
                    PoetryApi.auth = TokenStore.session(this@PhraseResultActivity.applicationContext)
                    val query = (if (author.length > 0) author + " " else "") + title
                    val aiAnswer = PoetryApi(HttpTransport())
                        .askComplete(prompt(query), null)
                    val parsed = AiPoemStore.parseAiPoem(aiAnswer, title)
                    if (parsed == null) {
                        postFavorite(false, "AI 未返回可识别的诗文，无法收藏。")
                        return
                    }
                    val saved = AiPoemStore.save(
                        parsed.optString("title"),
                        parsed.optString("author"),
                        parsed.optString("content")
                    )
                    AiPoemStore.persistTo(File(filesDir, "ai_poems"))
                    val poemTitle = saved.optString("title")
                    val poemAuthor = saved.optString("author")
                    val content = saved.optString("content")
                    val idKey = saved.optString("idKey")
                    val ok = saveLocal(poemTitle, poemAuthor, content, idKey)
                    postFavorite(ok, if (ok)
                        "已收藏" + (if (poemAuthor.length > 0) poemAuthor else "") + "《" + poemTitle + "》"
                    else
                        "本地收藏写入失败。")
                } catch (failure: IOException) {
                    postFavorite(false, PoetryApi.userMessage(failure))
                }
            }
        }, "cp-phrase-favorite").start()
    }

    /** 与 SearchEntry 一致的在线搜索提示词：只返回名称/作者/原文三部分。 */
    private fun prompt(query: String): String {
        return ("请查找古诗词：" + query + "。"
            + "只返回三部分，不要返回任何多余字符、解释或说明：\n"
            + "名称：完整诗文名称\n作者：作者名\n原文：诗词全文")
    }

    private fun postFavorite(ok: Boolean, message: String) {
        runOnUiThread(object : Runnable {
            override fun run() {
                busy = false
                if (ok) {
                    favorited = true
                    favoriteButton?.isActivated = true
                }
                GwToast.show(this@PhraseResultActivity, message, Toast.LENGTH_LONG)
            }
        })
    }

    /** 写本地收藏库 p.db 的 Favorite 表（列名与 App 原写入一致）。 */
    private fun saveLocal(title: String, author: String, content: String, idKey: String): Boolean {
        var database: SQLiteDatabase? = null
        return try {
            val file: File = getDatabasePath("p.db")
            if (!file.isFile) return false
            database = SQLiteDatabase.openDatabase(file.absolutePath,
                null, SQLiteDatabase.OPEN_READWRITE)
            val values = ContentValues()
            values.put("name", title)
            values.put("author", author)
            values.put("cont", content)
            values.put("type", 3)
            values.put("type_id", 0)
            values.put("type_id_str", idKey)
            database.insert("Favorite", null, values) != -1L
        } catch (unavailable: Throwable) {
            false
        } finally {
            if (database != null) database.close()
        }
    }

    private fun backIcon(): View {
        val name = if (Build.VERSION.SDK_INT >= 21)
            "ic_arrow_back_black_24dp" else "ic_back_black_24dp"
        val icon = resources.getIdentifier(name, "drawable", packageName)
        if (icon != 0) {
            val view = ImageView(this)
            view.tag = "back"
            view.setOnClickListener(this)
            view.setImageResource(icon)
            view.setPadding(dim("x40", dp(14)), 0, dim("x40", dp(14)), 0)
            view.scaleType = ImageView.ScaleType.CENTER
            return view
        }
        val fallback = TextView(this)
        fallback.text = "←"
        fallback.tag = "back"
        fallback.setOnClickListener(this)
        fallback.typeface = font
        fallback.setTextColor(LoginEntry.nightTitle(this))
        fallback.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(20)).toFloat())
        fallback.setPadding(dim("x40", dp(14)), 0, dim("x40", dp(14)), 0)
        return fallback
    }

    private fun dim(name: String, fallback: Int) = GwRes.dim(this, name, fallback)

    private fun statusBarHeight(): Int {
        try {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id != 0) return resources.getDimensionPixelSize(id)
        } catch (ignored: Throwable) {
            // 退回默认估值。
        }
        return dp(24)
    }

    private fun dp(value: Int): Int {
        return Math.round(value * resources.displayMetrics.density)
    }

    companion object {
        const val EXTRA_PHRASE = "phrase"
        const val EXTRA_ANSWER = "answer"

        private fun safe(value: String?): String {
            return value ?: ""
        }
    }
}
