package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import app.errang.com.poems.main.favorite.FavoriteSupport
import org.json.JSONObject
import java.io.IOException
import java.lang.reflect.Field

/**
 * 搜索页（诗文界面 FAB 菜单进入）增强（按古诗文_API适配源码/SearchEntry.kt 原稿重写，
 * 不用自设的 SearchAiActivity 过渡页）：
 * - 隐藏原右下角对号 FAB，改为词典同款圆形“检索”大按钮（选项栏下方居中，随内容流）；
 * - 检索方式追加“在线搜索”（在“按典籍”后）：输入作者与诗文名 → AI 问答（限定只返回
 *   名称/作者/原文）→ 提取后存本地仓（ai:xxx）→ 与收藏列表一致打开诗文详情页，
 *   注解/译文/赏析走既有 AI 异步填充；详情页右上角收藏即写本地库（type_id_str=ai:xxx）。
 * - 其余检索方式点击行为原样转发原 FAB。
 *
 * 注入点：SearchActivity（原搜索页 Activity）onCreate（invoke-static attach）。
 */
object SearchEntry {
    private const val TAG_RB = "gateway_rb_ai"
    private const val TAG_BUTTON = "gateway_search_button"
    private const val DEFAULT_HINT = "请输入关键词"

    @JvmStatic
    fun attach(activity: Activity) {
        try {
            val context: Context = activity
            AiPoemStore.persistTo(java.io.File(context.filesDir, "ai_poems"))
            val groupId = context.resources
                .getIdentifier("rg_search_type_menu", "id", context.packageName)
            val group: RadioGroup? = if (groupId != 0) activity.findViewById<RadioGroup>(groupId) else null
            if (group == null || group.findViewWithTag<View>(TAG_RB) != null) return
            val font = LoginEntry.appFont(context)
            val aiSearch = RadioButton(context)
            aiSearch.text = "在线搜索"
            aiSearch.tag = TAG_RB
            aiSearch.typeface = font
            aiSearch.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                dim(context, "x38", dp(context, 13)).toFloat()
            )
            aiSearch.setTextColor(color(context, "color_poem_content", 0xff555555.toInt()))
            val aiLayout = RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            aiLayout.leftMargin = dim(context, "x50", dp(context, 18))
            group.addView(aiSearch, aiLayout)
            val input = editText(activity) ?: return
            input.typeface = font
            aiSearch.setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                input.hint = if (checked) "请输入作者与诗文名" else DEFAULT_HINT
            }
            wrapConfirmButton(activity, aiSearch, group, context, font)
        } catch (ignored: Throwable) {
            // 布局与预期不符时静默，不影响原搜索功能。
        }
    }

    private fun editText(activity: Activity): EditText? {
        return try {
            val id = activity.resources
                .getIdentifier("et_search_content", "id", activity.packageName)
            val view = if (id != 0) activity.findViewById<View>(id) else null
            if (view is EditText) view else null
        } catch (ignored: Throwable) {
            null
        }
    }

    /** 隐藏原对号 FAB，在检索方式栏正下方注入词典同款居中大圆“检索”按钮。 */
    private fun wrapConfirmButton(
        activity: Activity, aiSearch: RadioButton,
        group: RadioGroup, context: Context, font: Typeface?
    ) {
        try {
            val fabId = context.resources.getIdentifier("fab", "id", context.packageName)
            val raw = if (fabId != 0) activity.findViewById<View>(fabId) else null
            if (raw !is View) return
            val fab = raw
            val original = originalListener(fab)
            fab.visibility = View.GONE
            val parent = group.parent as? ViewGroup ?: return
            if (parent.findViewWithTag<View>(TAG_BUTTON) != null) return
            val search = GwUi.searchButton(context, font)
            val side = GwUi.buttonSide(context)
            val layout = LinearLayout.LayoutParams(GwUi.buttonWidth(context), side)
            layout.gravity = Gravity.CENTER_HORIZONTAL
            layout.topMargin = GwUi.buttonTopMargin(context)
            search.layoutParams = layout
            val spinner = ProgressBar(context)
            spinner.isIndeterminate = true
            spinner.tag = "gateway_search_spinner"
            val spinnerLayout = LinearLayout.LayoutParams(side, side)
            spinnerLayout.gravity = Gravity.CENTER_HORIZONTAL
            spinnerLayout.topMargin = layout.topMargin
            spinner.layoutParams = spinnerLayout
            spinner.visibility = View.GONE
            search.setOnClickListener {
                if (aiSearch.isChecked) {
                    askAiPoem(activity, context, search, spinner)
                    return@setOnClickListener
                }
                original?.onClick(fab)
            }
            parent.addView(search)
            parent.addView(spinner)
        } catch (ignored: Throwable) {
            // 布局与预期不符时静默。
        }
    }

    private fun originalListener(view: View): View.OnClickListener? {
        return try {
            val infoField: Field = View::class.java.getDeclaredField("mListenerInfo")
            infoField.isAccessible = true
            val info = infoField.get(view) ?: return null
            val clickField = info.javaClass.getDeclaredField("mOnClickListener")
            clickField.isAccessible = true
            val listener = clickField.get(info)
            if (listener is View.OnClickListener) listener else null
        } catch (ignored: Throwable) {
            null
        }
    }

    /** 在线搜索：AI 问答（限定返回 名称/作者/原文）→ 本地仓 → 打开诗文详情。检索期间转圈。 */
    private fun askAiPoem(
        activity: Activity, context: Context,
        button: TextView, spinner: ProgressBar
    ) {
        val input = editText(activity) ?: return
        val query = input.text.toString().trim { it <= ' ' }
        if (query.isEmpty()) {
            GwToast.show(context, "请输入作者与诗文名")
            return
        }
        if (TokenStore.token(context).isEmpty()) {
            GwToast.show(
                context, "在线搜索需要登录。请到「系统设置 → 账户与登录」中登录后使用。",
                Toast.LENGTH_LONG
            )
            return
        }
        GwUi.hideKeyboard(activity, input)
        val titlePart = query.replaceFirst("^[\\u4e00-\\u9fa5a-zA-Z0-9]{1,12}[\\s,，、]+".toRegex(), "")
        button.isEnabled = false
        button.visibility = View.GONE
        spinner.visibility = View.VISIBLE
        Thread(Runnable {
            var failure: String? = null
            var saved: JSONObject? = null
            try {
                PoetryApi.auth = TokenStore.session(context.applicationContext)
                val answer = PoetryApi(HttpTransport())
                    .askComplete(prompt(query), null)
                val parsed = AiPoemStore.parseAiPoem(answer, titlePart)
                if (parsed == null) {
                    failure = "AI 未返回可识别的诗文名称与原文，请换个写法再试。"
                } else {
                    saved = AiPoemStore.save(
                        parsed.optString("title"),
                        parsed.optString("author"), parsed.optString("content")
                    )
                }
            } catch (problem: IOException) {
                failure = PoetryApi.userMessage(problem)
            }
            val poemSaved = saved
            val error = failure
            activity.runOnUiThread {
                button.isEnabled = true
                button.visibility = View.VISIBLE
                spinner.visibility = View.GONE
                if (error != null) {
                    GwToast.show(context, error, Toast.LENGTH_LONG)
                    return@runOnUiThread
                }
                if (poemSaved != null) {
                    val appCompat = activity as? androidx.appcompat.app.AppCompatActivity
                    if (appCompat != null) FavoriteSupport.openPoemDetail(appCompat, poemSaved)
                }
            }
        }, "cp-ai-search").start()
    }

    /** 限定 AI 只返回 名称/作者/原文。 */
    private fun prompt(query: String): String {
        return ("请查找古诗词：" + query + "。"
            + "只返回三部分，不要返回任何多余字符、解释或说明：\n"
            + "名称：完整诗文名称\n作者：作者名\n原文：诗词全文")
    }

    private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

    private fun color(context: Context, name: String, fallback: Int) = GwRes.color(context, name, fallback)

    private fun dp(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)
}
