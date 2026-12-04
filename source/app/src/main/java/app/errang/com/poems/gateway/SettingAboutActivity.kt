package app.errang.com.poems.gateway

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * v127：设置一级页「关于」二级页（仿 v65bd 开屏设置页模式，布局 activity_setting_about）。
 * 首版只做入口骨架：顶部 APP 图标（布局静态 @mipmap/ic_launcher）+ 详细版本号
 * （versionName + versionCode），下方三行入口（用户及隐私协议 / 检查更新 / 致谢）
 * 暂无点击行为，内容后续版本再接。
 *
 * 注入点/调用方：open(Context) 由厂商 smali 注入的设置页代码调用；
 * 协议行经 AgreementActivity.open 展示 assets 内置文本。
 */
@Suppress("DEPRECATION")
class SettingAboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val layout = resources.getIdentifier("activity_setting_about", "layout", packageName)
            setContentView(layout)
        } catch (ignored: Throwable) {
            finish()
            return
        }
        initToolbar()
        fillVersion()
        bindDocRow("rl_about_thanks", "thanks", "致谢")
        bindDocRow("rl_about_user", "user_agreement", "用户协议")
        bindDocRow("rl_about_privacy", "privacy_policy", "隐私协议")
        bindLinkRow("rl_about_oss", "https://github.com/longli928/ShiWen")
        bindLinkRow("rl_about_home", "https://www.shiwen.longli.space")
        bindFeedbackRow()
    }

    /** v144：问题反馈弹窗（14dip 圆角同分享/首启弹窗，GitHub+邮箱可长按复制）。 */
    private fun bindFeedbackRow() {
        try {
            val row = findViewById<View>(
                resources.getIdentifier("rl_about_feedback", "id", packageName)) ?: return
            row.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    showFeedback()
                }
            })
        } catch (ignored: Throwable) {
            // 行缺失时不影响页面其它功能。
        }
    }

    private fun showFeedback() {
        try {
            val dialog = android.app.Dialog(this)
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            val night = LoginEntry.nightBackground(this) == 0xff000000.toInt()
            val bg = if (night) 0xff111111.toInt() else 0xffFDFBF8.toInt()
            val root = android.widget.LinearLayout(this)
            root.orientation = android.widget.LinearLayout.VERTICAL
            val rounded = android.graphics.drawable.GradientDrawable()
            rounded.setColor(bg)
            rounded.cornerRadius = Math.round(14 * resources.displayMetrics.density).toFloat()
            root.setBackgroundDrawable(rounded)
            val pad = Math.round(16 * resources.displayMetrics.density)
            root.setPadding(pad, pad, pad, pad / 2)

            val title = android.widget.TextView(this)
            title.text = "问题反馈"
            title.typeface = LoginEntry.appFont(this)
            title.setTextColor(if (night) 0xffb9b9b9.toInt() else 0xff3b3a36.toInt())
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 17f)
            title.gravity = android.view.Gravity.CENTER
            root.addView(title, android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT))

            val content = android.widget.TextView(this)
            content.text = "GitHub：https://github.com/longli928/ShiWen\n\n邮箱：Longli928@outlook.com"
            content.typeface = LoginEntry.appFont(this)
            content.setTextColor(if (night) 0xffb9b9b9.toInt() else 0xff3b3a36.toInt())
            content.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 15f)
            content.setLineSpacing(Math.round(3 * resources.displayMetrics.density).toFloat(), 1f)
            content.setTextIsSelectable(true)
            val cpad = Math.round(12 * resources.displayMetrics.density)
            content.setPadding(0, cpad, 0, cpad)
            root.addView(content, android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT))

            val ok = android.widget.TextView(this)
            ok.text = "确定"
            ok.typeface = LoginEntry.appFont(this)
            ok.setTextColor(if (night) 0xff8C7A55.toInt() else 0xffA8814D.toInt())
            ok.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 15f)
            ok.gravity = android.view.Gravity.CENTER
            ok.setPadding(cpad, cpad, cpad, cpad)
            ok.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    dialog.dismiss()
                }
            })
            root.addView(ok, android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT))

            dialog.setContentView(root)
            dialog.show()
            val dm = resources.displayMetrics
            val window = dialog.window
            window?.setBackgroundDrawable(rounded)
            window?.setLayout((dm.widthPixels * 0.8f).toInt(),
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        } catch (ignored: Throwable) {
            // 弹窗失败不影响页面。
        }
    }

    /** v142：外链入口行绑定（项目开源/项目主页 → 系统浏览器打开）。 */
    private fun bindLinkRow(rowIdName: String, url: String) {
        try {
            val row = findViewById<View>(
                resources.getIdentifier(rowIdName, "id", packageName)) ?: return
            row.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    try {
                        startActivity(android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url)))
                    } catch (noBrowser: Throwable) {
                        // 无浏览器可处理时静默（极少见）。
                    }
                }
            })
        } catch (ignored: Throwable) {
            // 行缺失时不影响页面其它功能。
        }
    }

    /** v138：协议入口行绑定（用户协议/隐私协议 → AgreementActivity 展示 assets 内置文本）。 */
    private fun bindDocRow(rowIdName: String, assetFile: String, title: String) {
        try {
            val row = findViewById<View>(
                resources.getIdentifier(rowIdName, "id", packageName)) ?: return
            row.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    AgreementActivity.open(this@SettingAboutActivity, assetFile, title)
                }
            })
        } catch (ignored: Throwable) {
            // 行缺失时不影响页面其它功能。
        }
    }

    /** 同款 AppBar 头部：标题 + 返回箭头 + 状态栏占位撑高（Toolbar 为 androidx 类，反射调用）。 */
    private fun initToolbar() {
        try {
            val barId = resources.getIdentifier("toolbar", "id", packageName)
            val toolbar = findViewById<View>(barId)
            if (toolbar != null) {
                val cls = toolbar.javaClass
                cls.getMethod("setTitle", CharSequence::class.java).invoke(toolbar, "关于")
                cls.getMethod("setTitleTextColor", Integer.TYPE)
                    .invoke(toolbar, color("color_poem_title", 0xff3d3d3d.toInt()))
                try {
                    cls.getMethod("setTypeface", Typeface::class.java).invoke(toolbar, appFont())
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
            // 头部失败不影响页面功能。
        }
    }

    /** 详细版本号：versionName (versionCode)。 */
    private fun fillVersion() {
        try {
            val view = findViewById<TextView>(
                resources.getIdentifier("tv_about_version", "id", packageName)) ?: return
            view.typeface = appFont()
            var name = ""
            var code = 0
            try {
                val info = packageManager.getPackageInfo(packageName, 0)
                name = info.versionName ?: ""
                code = info.versionCode
            } catch (ignored: Throwable) {
                // 取不到版本信息时按空值展示。
            }
            view.text = "版本 " + name + " (" + code + ")"
        } catch (ignored: Throwable) {
            // 版本行失败不影响页面。
        }
    }

    /** App 统一字体：assets/fonts/LXGWNeoZhiSong.ttf（与 LoginEntry.appFont 同源逻辑，自包含避免增量编译依赖）。 */
    private fun appFont(): Typeface? {
        return try {
            Typeface.createFromAsset(assets, "fonts/LXGWNeoZhiSong.ttf")
        } catch (ignored: Throwable) {
            // 资产缺失时退回全局已替换的 SERIF（同为霞鹜新致宋）。
            Typeface.SERIF
        }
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

        @JvmStatic
        fun open(context: Context) {
            try {
                val intent = Intent()
                intent.setClassName(context, SettingAboutActivity::class.java.name)
                context.startActivity(intent)
            } catch (ignored: Throwable) {
                // 调用方已保证可打开。
            }
        }
    }
}
