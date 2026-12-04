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
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast

/**
 * 文言词典增强：检索方式追加“按词句”（原按汉字/按拼音不变）。
 * 选中“按词句”后点确认按钮走 AI 问答（提示词：“「词句」出自哪里，是什么意思”），
 * 结果弹窗展示（Markdown 排版 + 缺字字体保底）。原两种模式点击行为原样转发。
 *
 * 注入点：DictionaryActivity.smali onCreate 尾（invoke-static attach）。
 */
object DictionaryEntry {

    /** 由 DictionaryActivity.onCreate 末尾注入调用。 */
    @JvmStatic
    fun attach(activity: Activity) {
        try {
            val context: Context = activity
            AiPoemStore.persistTo(java.io.File(context.filesDir, "ai_poems"))
            val groupId = context.resources
                .getIdentifier("rg_search_type_menu", "id", context.packageName)
            val group: RadioGroup? = if (groupId != 0) activity.findViewById<RadioGroup>(groupId) else null
            if (group == null || group.findViewWithTag<View>("gateway_rb_phrase") != null) return
            val font = LoginEntry.appFont(context)
            val phrase = RadioButton(context)
            phrase.text = "按词句"
            phrase.tag = "gateway_rb_phrase"
            phrase.typeface = font
            phrase.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                dim(context, "x38", dp(context, 13)).toFloat()
            )
            phrase.setTextColor(color(context, "color_poem_content", 0xff555555.toInt()))
            val phraseLayout = RadioGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            phraseLayout.leftMargin = dim(context, "x100", dp(context, 35))
            group.addView(phrase, phraseLayout)
            val input = editText(activity) ?: return
            input.typeface = font
            phrase.setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                if (checked) input.hint = "请输入词句"
            }
            wrapConfirmButton(activity, phrase, context, font)
        } catch (ignored: Throwable) {
            // 布局与预期不符时静默跳过，不影响原字典功能。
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

    /** 隐藏原对号 FAB，在“按词句”一栏下方注入居中大圆“检索”按钮：词句走 AI，其余转发原 FAB。 */
    private fun wrapConfirmButton(
        activity: Activity, phrase: RadioButton,
        context: Context, font: Typeface?
    ) {
        try {
            val fabId = context.resources.getIdentifier("fab", "id", context.packageName)
            val raw = if (fabId != 0) activity.findViewById<View>(fabId) else null
            if (raw !is View) return
            val confirm = raw
            val original = originalListener(confirm)
            confirm.visibility = View.GONE
            val radioGroup = phrase.parent as? ViewGroup
            val parent = radioGroup?.parent as? ViewGroup ?: return
            if (parent.findViewWithTag<View>("gateway_search_button") != null) return
            val search = GwUi.searchButton(context, font)
            val side = GwUi.buttonSide(context)
            val layout = LinearLayout.LayoutParams(GwUi.buttonWidth(context), side)
            layout.gravity = Gravity.CENTER_HORIZONTAL
            layout.topMargin = GwUi.buttonTopMargin(context)
            search.layoutParams = layout
            search.setOnClickListener {
                if (phrase.isChecked) {
                    askPhrase(activity, context)
                    return@setOnClickListener
                }
                original?.onClick(confirm)
            }
            parent.addView(search)
        } catch (ignored: Throwable) {
            // 布局与预期不符时静默跳过。
        }
    }

    private fun originalListener(view: View): View.OnClickListener? {
        return try {
            val info = field(View::class.java, "mListenerInfo").get(view) ?: return null
            val listener = field(info.javaClass, "mOnClickListener").get(info)
            if (listener is View.OnClickListener) listener else null
        } catch (ignored: Throwable) {
            null
        }
    }

    private fun field(type: Class<*>, name: String): java.lang.reflect.Field {
        val field = type.getDeclaredField(name)
        field.isAccessible = true
        return field
    }

    /** 词句 AI 查询：提示词「「词句」出自哪里，是什么意思」，弹窗展示结果。 */
    private fun askPhrase(activity: Activity, context: Context) {
        val input = editText(activity) ?: return
        val phraseText = input.text.toString().trim { it <= ' ' }
        if (phraseText.isEmpty()) {
            GwToast.show(context, "请输入词句")
            return
        }
        if (TokenStore.token(context).isEmpty()) {
            GwToast.show(
                context, "按词句查询需要登录。请到「系统设置 → 账户与登录」中登录后使用。",
                Toast.LENGTH_LONG
            )
            return
        }
        GwUi.hideKeyboard(activity, input)
        val intent = android.content.Intent(activity, PhraseResultActivity::class.java)
        intent.putExtra(PhraseResultActivity.EXTRA_PHRASE, phraseText)
        activity.startActivity(intent)
    }

    private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

    private fun color(context: Context, name: String, fallback: Int) = GwRes.color(context, name, fallback)

    private fun dp(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)
}
