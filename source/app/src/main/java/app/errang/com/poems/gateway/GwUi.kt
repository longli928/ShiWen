package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import com.ShiWen.R

/**
 * gateway 统一控件工厂。搜索页与文言词典页共用的「检索」确认按钮：
 * 56dp 高、96dp 宽的淡青液态玻璃胶囊，底图与筛选页确认钮、FAB 展开项同源，
 * 按压水纹取列表条目的 home_glass_feedback。两页外观/大小/动效必须完全一致 —— 样式只允许改本类。
 *
 * 调用方：SearchEntry / DictionaryEntry（gateway 内静态调用）。
 */
object GwUi {
    private const val HEIGHT_DP = 56
    private const val WIDTH_DP = 96
    private const val EXTRA_TOP_DP = 16

    /** 「检索」胶囊按钮：字体/字号/玻璃底统一在此配置。 */
    @JvmStatic
    fun searchButton(context: Context, font: Typeface?): TextView {
        val button = TextView(context)
        button.text = "检索"
        button.tag = "gateway_search_button"
        button.typeface = font
        button.gravity = Gravity.CENTER
        button.setTextColor(context.resources.getColor(R.color.ui_cyan_on_surface))
        button.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim(context, "x44", dp(context, 15)).toFloat())
        button.setBackgroundResource(R.drawable.home_pill_glass_pressable)
        return button
    }

    /** 按钮高度 px（两页共用）。 */
    @JvmStatic
    fun buttonSide(context: Context): Int = dp(context, HEIGHT_DP)

    /** 按钮宽度 px：横向胶囊，两页共用。 */
    @JvmStatic
    fun buttonWidth(context: Context): Int = dp(context, WIDTH_DP)

    /** 按钮与上方检索方式栏的间距 px：原间距再下移 16dp（两页共用）。 */
    @JvmStatic
    fun buttonTopMargin(context: Context): Int =
        dim(context, "x150", dp(context, 52)) + dp(context, EXTRA_TOP_DP)

    /** 收起软键盘；两个检索页共用，失败不影响查询流程。 */
    @JvmStatic
    fun hideKeyboard(activity: Activity, input: EditText) {
        try {
            val service = activity.getSystemService(Context.INPUT_METHOD_SERVICE)
            if (service is InputMethodManager) {
                service.hideSoftInputFromWindow(input.windowToken, 0)
            }
        } catch (ignored: Throwable) {
            // 收起失败不影响查询。
        }
    }

    private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

    private fun dp(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)
}
