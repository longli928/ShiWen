package app.errang.com.poems.gateway

import android.app.Activity
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import app.errang.com.poems.core.setting.AppSettings
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R
import java.io.IOException

/**
 * AI 诗词问答（ai/ask）：简易单轮问答，不保留历史，只提交文字。
 * 界面复用登录页风格（代码构建、App 统一字体，零新增资源）；
 * 上下文自动附当前诗词正文。401 时如实提示登录。
 *
 * 调用方：AskEntry.open（诗文/典籍阅读页底栏「问AI」，extra：EXTRA_TITLE/EXTRA_CONTENT）。
 */
@Suppress("DEPRECATION")
class AskActivity : Activity(), View.OnClickListener {

    private var questionView: EditText? = null
    private var waiting: LinearLayout? = null
    private var answerView: TextView? = null
    private var font: Typeface? = null
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PoetryApi.auth = TokenStore.session(this)
        font = appFont()
        setContentView(buildUi())
        // v212：进入问 AI 页即聚焦输入框并拉起输入法，夜间下也一眼可见输入位置。
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        questionView?.requestFocus()
    }

    private fun buildUi(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(nightBackground())

        val statusBar = View(this)
        statusBar.setBackgroundColor(nightBackground())
        statusBar.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, statusBarHeight()
        )
        root.addView(statusBar)

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setBackgroundColor(nightBackground())
        header.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dim("x130", dp(52))
        )
        header.addView(
            backIcon(),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val title = TextView(this)
        title.text = "AI 问答"
        title.typeface = font
        title.setTextColor(nightTitle())
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(17)).toFloat())
        header.addView(
            title,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(header)

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        val pad = dim("x50", dp(18))
        body.setPadding(pad, pad, pad, pad)
        scroll.addView(
            body,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val poemTitle = intent?.getStringExtra(EXTRA_TITLE)
        if (!poemTitle.isNullOrEmpty()) {
            body.addView(
                text("当前作品：" + poemTitle + "（提问将附上原文）", 0xff8a8a8a.toInt(), dim("x38", dp(13)))
            )
        }

        val question = EditText(this)
        question.hint = "请输入你的问题，如：这首诗用了什么修辞？"
        question.typeface = font
        question.setTextColor(nightTitle())
        question.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        question.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        question.minLines = 2
        question.gravity = Gravity.TOP
        question.isSingleLine = false
        body.addView(
            question,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        questionView = question

        val ask = Button(this)
        ask.text = "提 问"
        ask.tag = "ask"
        ask.setOnClickListener(this)
        ask.typeface = font
        // v316：复用 FAB 展开项同款淡青液态玻璃胶囊（底图与「检索」「筛选」同源）。
        ask.setTextColor(resources.getColor(R.color.ui_cyan_on_surface))
        ask.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        ask.setBackgroundResource(R.drawable.home_pill_glass_pressable)
        ask.backgroundTintList = null
        ask.stateListAnimator = null
        ask.minHeight = 0
        ask.minWidth = 0
        // v314：与检索页「检索」胶囊同宽同高（96×56dp），水平居中。
        val askLayout = LinearLayout.LayoutParams(GwUi.buttonWidth(this), GwUi.buttonSide(this))
        askLayout.gravity = Gravity.CENTER_HORIZONTAL
        askLayout.topMargin = dim("x30", dp(10))
        body.addView(ask, askLayout)

        val waitingRow = LinearLayout(this)
        waitingRow.orientation = LinearLayout.HORIZONTAL
        waitingRow.gravity = Gravity.CENTER_VERTICAL
        waitingRow.visibility = View.GONE
        waitingRow.setPadding(0, dim("x30", dp(10)), 0, 0)
        val spinner = ProgressBar(this)
        spinner.isIndeterminate = true
        waitingRow.addView(
            spinner,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val waitingLabel = text("正在思考…", 0xff8a8a8a.toInt(), dim("x38", dp(13)))
        waitingLabel.setPadding(dim("x24", dp(8)), 0, 0, 0)
        waitingRow.addView(
            waitingLabel,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        body.addView(waitingRow)
        waiting = waitingRow

        val answer = TextView(this)
        answer.typeface = font
        answer.setTextColor(nightTitle())
        answer.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        answer.setLineSpacing(dp(4).toFloat(), 1f)
        answer.setPadding(0, dim("x40", dp(14)), 0, dim("x40", dp(14)))
        body.addView(
            answer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        answerView = answer
        return root
    }

    private fun text(value: String, textColor: Int, sizePx: Int): TextView {
        val view = TextView(this)
        view.text = value
        view.typeface = font
        view.setTextColor(textColor)
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx.toFloat())
        view.setPadding(0, 0, 0, dim("x24", dp(8)))
        return view
    }

    /** 返回图标：与登录页一致（API≥21 设置页同款 vector，低版本 PNG 回退）。 */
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
        fallback.setTextColor(nightTitle())
        fallback.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(20)).toFloat())
        fallback.setPadding(dim("x40", dp(14)), 0, dim("x40", dp(14)), 0)
        return fallback
    }

    override fun onClick(view: View) {
        when (view.tag?.toString()) {
            "back" -> {
                finish()
                return
            }
            "ask" -> submit()
        }
    }

    private fun submit() {
        if (busy) return
        val question = questionView!!.text.toString().trim { it <= ' ' }
        if (question.isEmpty()) {
            ToastUtils.show(this, "请输入问题。")
            return
        }
        val content = intent?.getStringExtra(EXTRA_CONTENT)
        busy = true
        waiting!!.visibility = View.VISIBLE
        answerView!!.text = ""
        Thread(Runnable {
            try {
                val answer = PoetryApi(HttpTransport())
                    .askComplete(question, if (content.isNullOrEmpty()) null else content)
                showAnswer(if (answer.isNotEmpty()) answer else "本次未返回回答，请稍后再试。")
            } catch (failure: IOException) {
                showAnswer(PoetryApi.userMessage(failure))
            }
        }, "cp-ask").start()
    }

    private fun showAnswer(message: String) {
        runOnUiThread(Runnable {
            busy = false
            waiting!!.visibility = View.GONE
            answerView!!.text = message
        })
    }

    private fun appFont(): Typeface {
        return try {
            Typeface.createFromAsset(assets, "fonts/LXGWNeoZhiSong.ttf")
        } catch (ignored: Throwable) {
            Typeface.SERIF
        }
    }

    private fun nightBackground(): Int {
        return if (AppSettings.isNightMode) 0xff000000.toInt()
        else color("colorPrimary", 0xfffdfbf8.toInt())
    }

    private fun nightTitle(): Int {
        return if (AppSettings.isNightMode) 0xffb9b9b9.toInt()
        else color("color_poem_title", 0xff3d3d3d.toInt())
    }

    private fun color(name: String, fallback: Int) = GwRes.color(this, name, fallback)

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
        const val EXTRA_TITLE = "ask_title"
        const val EXTRA_CONTENT = "ask_content"
    }
}
