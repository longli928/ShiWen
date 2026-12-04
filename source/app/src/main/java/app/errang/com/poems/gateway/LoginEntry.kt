package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import app.errang.com.poems.core.setting.AppSettings

/**
 * 在「系统设置」列表顶部插入“账户与登录”一行，点击进入登录页。
 * 行样式按 activity_settings 原有行的尺寸（x50/x130 等）动态取自原资源，取不到时退回 dp 估值。
 * 全程不新增资源；任何异常都静默跳过，不影响原设置页。
 *
 * 调用方：设置页（M6/M9）onCreate 尾 attach；MainActivity 抽屉头像点击 open。
 */
object LoginEntry {
    private const val TAG = "gateway_login_row"

    /** 由设置页 onCreate 末尾调用（本阶段暂未接入）。 */
    @JvmStatic
    fun attach(activity: Activity) {
        try {
            val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
            if (content.childCount == 0) return
            val root = content.getChildAt(0)
            if (root !is LinearLayout) return
            val column = root
            if (column.findViewWithTag<View>(TAG) != null) return
            column.addView(row(activity), 1)
            column.addView(divider(activity), 2)
        } catch (ignored: Throwable) {
            // 布局与预期不符时静默跳过。
        }
    }

    @JvmStatic
    fun open(context: Context) {
        try {
            context.startActivity(Intent(context, LoginActivity::class.java))
        } catch (ignored: Throwable) {
            // 无法启动时静默。
        }
    }

    /** 登录状态摘要：昵称 → 邮箱 → “已登录”。 */
    @JvmStatic
    fun status(context: Context): String {
        val name = TokenStore.name(context)
        if (name.isNotEmpty()) return name
        val email = TokenStore.email(context)
        if (email.isNotEmpty()) return email
        return if (TokenStore.token(context).isNotEmpty()) "已登录" else "未登录"
    }

    /** App 统一字体：assets/fonts/LXGWNeoZhiSong.ttf（MyApplication 已全局替换 SERIF，这里显式取资产）。 */
    @JvmStatic
    fun appFont(context: Context): Typeface? {
        // v243：createFromAsset 每次都要解析整个 ttf，弹窗/轮盘十几处调用会很卡 → 进程内缓存一份
        cachedFont?.let { return it }
        val loaded: Typeface = try {
            Typeface.createFromAsset(context.assets, "fonts/LXGWNeoZhiSong.ttf")
        } catch (ignored: Throwable) {
            // 资产缺失时退回全局已替换的 SERIF（同为霞鹜新致宋）。
            Typeface.SERIF
        }
        cachedFont = loaded
        return loaded
    }

    @Volatile
    private var cachedFont: Typeface? = null

    /** 运行时新增条目的右箭头着色：夜间 #BBBBBB / 日间 #444444（SRC_ATOP）。 */
    fun tintArrow(arrow: View) {
        try {
            val drawable = arrow.background ?: return
            val tint = if (nightOn()) 0xFFBBBBBB.toInt() else 0xFF444444.toInt()
            drawable.mutate().setColorFilter(tint, PorterDuff.Mode.SRC_ATOP)
        } catch (ignored: Throwable) {
        }
    }

    private fun row(activity: Activity): View {
        val context: Context = activity
        val row = RelativeLayout(activity)
        row.tag = TAG
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dim(context, "x130", dp(context, 52))
        )
        val pad = dim(context, "x50", dp(context, 18))
        row.setPadding(pad, 0, pad, 0)
        row.setOnClickListener { open(activity) }
        val label = TextView(activity)
        label.text = "账户与登录"
        label.typeface = appFont(activity)
        label.setTextColor(color(context, "color_poem_title", 0xff3d3d3d.toInt()))
        label.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            dim(context, "x50", dp(context, 17)).toFloat()
        )
        val labelLayout = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        labelLayout.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
        labelLayout.addRule(RelativeLayout.CENTER_VERTICAL)
        row.addView(label, labelLayout)
        val value = TextView(activity)
        value.text = status(context)
        value.typeface = appFont(activity)
        value.setTextColor(color(context, "color_poem_title", 0xff3d3d3d.toInt()))
        value.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            dim(context, "x38", dp(context, 13)).toFloat()
        )
        val statusLayout = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        statusLayout.addRule(RelativeLayout.ALIGN_PARENT_RIGHT)
        statusLayout.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        statusLayout.rightMargin = dim(context, "x60", dp(context, 20)) +
            dim(context, "x23", dp(context, 8)) + dim(context, "x24", dp(context, 8))
        statusLayout.bottomMargin = dim(context, "x50", dp(context, 18))
        row.addView(value, statusLayout)
        val arrow = TextView(activity)
        var arrowIcon = activity.resources
            .getIdentifier("ic_jiantou_you", "mipmap", activity.packageName)
        if (arrowIcon == 0) arrowIcon = activity.resources
            .getIdentifier("ic_jiantou_you", "drawable", activity.packageName)
        if (arrowIcon != 0) {
            arrow.setBackgroundResource(arrowIcon)
            // 与原生条目箭头颜色一致（运行时 setBackgroundResource 的视图不吃系统着色）。
            tintArrow(arrow)
        }
        val arrowLayout = RelativeLayout.LayoutParams(
            dim(context, "x23", dp(context, 8)), dim(context, "x38", dp(context, 13))
        )
        arrowLayout.addRule(RelativeLayout.ALIGN_PARENT_RIGHT)
        arrowLayout.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        arrowLayout.rightMargin = dim(context, "x60", dp(context, 20))
        arrowLayout.bottomMargin = dim(context, "x50", dp(context, 18))
        row.addView(arrow, arrowLayout)
        return row
    }

    private fun divider(activity: Activity): View {
        val line = View(activity)
        val layout = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, maxOf(1, dim(activity, "x1", 1))
        )
        layout.leftMargin = dim(activity, "x40", dp(activity, 14))
        line.layoutParams = layout
        line.setBackgroundColor(color(activity, "color_tablayout_divide", 0xffaaaaaa.toInt()))
        return line
    }

    private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

    private fun color(context: Context, name: String, fallback: Int) = GwRes.color(context, name, fallback)

    // ---- App 内夜间模式（设置页开关 key_night_mode，直调 AppSettings）----
    // AppCompatDelegate 的资源 night 切换对部分场景不生效，后加页面一律读开关显式配色；
    // 色值复用 values-night 方案（v94 起 colorPrimary=#ff000000 / color_poem_title=#ffb9b9b9）。

    /** App 内夜间模式是否开启（与设置页「夜间模式」开关联动）。 */
    @JvmStatic
    fun nightOn(): Boolean {
        return try {
            AppSettings.isNightMode
        } catch (t: Throwable) {
            false
        }
    }

    /** 页面底色：夜间 #ff000000（v94 A屏纯黑），日间 colorPrimary。 */
    @JvmStatic
    fun nightBackground(context: Context): Int {
        return if (nightOn()) 0xff000000.toInt() else color(context, "colorPrimary", 0xfffdfbf8.toInt())
    }

    /** 标题/正文文字色：夜间 #ffb9b9b9，日间 color_poem_title。 */
    @JvmStatic
    fun nightTitle(context: Context): Int {
        return if (nightOn()) 0xffb9b9b9.toInt() else color(context, "color_poem_title", 0xff3d3d3d.toInt())
    }

    private fun dp(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)
}
