package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView

/**
 * v65ba：设置一级页「开屏设置」二级页；v65bd 改用布局 activity_setting_splash
 * （结构照抄阅读设置「切换章节」行，样式与其余选择器完全一致）。
 * 两条设置（SP gw_splash）：poem = "1"/"0"（默认开）、date = "solar"/"lunar"（默认农历）。
 *
 * 注入点/调用方：open(Context) 由厂商 smali 注入的设置页代码调用（smali 契约，须保持静态）。
 */
@Suppress("DEPRECATION")
class SettingSplashActivity : Activity(), View.OnClickListener {

    private var font: Typeface? = null
    private var poemOn: TextView? = null
    private var poemOff: TextView? = null
    private var dateSolar: TextView? = null
    private var dateLunar: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        font = LoginEntry.appFont(this)
        val layout = resources.getIdentifier("activity_setting_splash", "layout", packageName)
        setContentView(layout)
        initToolbar()
        poemOn = bind("tv_splash_poem_on", "poem_on")
        poemOff = bind("tv_splash_poem_off", "poem_off")
        dateSolar = bind("tv_splash_date_solar", "date_solar")
        dateLunar = bind("tv_splash_date_lunar", "date_lunar")
        refreshStates()
    }

    /** 同款 AppBar 头部：标题 + 返回箭头 + 状态栏占位撑高（Toolbar 为 androidx 类，反射调用）。 */
    private fun initToolbar() {
        try {
            val barId = resources.getIdentifier("toolbar", "id", packageName)
            val toolbar = findViewById<View>(barId)
            if (toolbar != null) {
                val cls = toolbar.javaClass
                cls.getMethod("setTitle", CharSequence::class.java).invoke(toolbar, "开屏设置")
                cls.getMethod("setTitleTextColor", Integer.TYPE)
                    .invoke(toolbar, color("color_poem_title", 0xff3d3d3d.toInt()))
                try {
                    cls.getMethod("setTypeface", Typeface::class.java).invoke(toolbar, font)
                } catch (ignored: Throwable) {
                    // 个别版本无此方法时用默认字体。
                }
                val icon = resources.getIdentifier(
                    if (Build.VERSION.SDK_INT >= 21) "ic_arrow_back_black_24dp" else "ic_back_black_24dp",
                    "drawable", packageName)
                if (icon != 0) {
                    cls.getMethod("setNavigationIcon", Integer.TYPE).invoke(toolbar, icon)
                }
                cls.getMethod("setNavigationOnClickListener", View.OnClickListener::class.java)
                    .invoke(toolbar, object : View.OnClickListener {
                        override fun onClick(view: View) {
                            finish()
                        }
                    })
            }
            val statusId = resources.getIdentifier("iv_status_bar", "id", packageName)
            val status = findViewById<View>(statusId)
            if (status != null) {
                status.layoutParams.height = statusBarHeight()
            }
        } catch (ignored: Throwable) {
            // 头部失败不影响设置功能。
        }
    }

    private fun bind(name: String, tag: String): TextView? {
        val view = findViewById<TextView>(
            resources.getIdentifier(name, "id", packageName)) ?: return null
        view.tag = tag
        view.typeface = font
        view.setOnClickListener(this)
        return view
    }

    private fun sp(): SharedPreferences {
        return getSharedPreferences(SP_NAME, 0)
    }

    private fun refreshStates() {
        val poem = "0" != sp().getString("poem", "1")
        val lunar = "solar" != sp().getString("date", "lunar")
        if (poemOn != null) poemOn!!.isActivated = poem
        if (poemOff != null) poemOff!!.isActivated = !poem
        if (dateLunar != null) dateLunar!!.isActivated = lunar
        if (dateSolar != null) dateSolar!!.isActivated = !lunar
    }

    override fun onClick(view: View) {
        val tag = view.tag.toString()
        if ("poem_on" == tag) sp().edit().putString("poem", "1").commit()
        else if ("poem_off" == tag) sp().edit().putString("poem", "0").commit()
        else if ("date_solar" == tag) sp().edit().putString("date", "solar").commit()
        else if ("date_lunar" == tag) sp().edit().putString("date", "lunar").commit()
        refreshStates()
    }

    private fun color(name: String, fallback: Int) = GwRes.color(this, name, fallback)

    private fun statusBarHeight(): Int {
        try {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id != 0) return resources.getDimensionPixelSize(id)
        } catch (ignored: Throwable) {
            // 退回默认估值。
        }
        return Math.round(24 * resources.displayMetrics.density)
    }

    companion object {
        private const val SP_NAME = "gw_splash"

        @JvmStatic
        fun open(context: Context) {
            try {
                val intent = android.content.Intent()
                intent.setClassName(context, SettingSplashActivity::class.java.name)
                context.startActivity(intent)
            } catch (ignored: Throwable) {
                // 调用方已保证可打开。
            }
        }
    }
}
