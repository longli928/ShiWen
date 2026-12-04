package app.errang.com.poems.gateway

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import app.errang.com.poems.core.setting.AppSettings
import com.ShiWen.R
import java.io.ByteArrayOutputStream

/**
 * 协议文档展示页（关于页「用户协议/隐私协议」点击进入）。
 * 内容为 assets/gw_docs/{user_agreement,privacy_policy}.html（App 风格 CSS、内置霞鹜新致宋字体、
 * 表格/标题/列表排版）。昼夜主题：读 HTML 后把 $THEME$ 占位替换为 day/night
 * （夜间判定 = App 内开关 || 系统夜间），loadDataWithBaseURL 以 assets 为基址（@font-face 生效）。
 *
 * 调用方：LoginActivity（协议/隐私链接）、关于页（M6），经 companion 的
 * open(context, assetFile, title) 显式启动（AndroidManifest 已注册）。
 */
@Suppress("DEPRECATION")
class AgreementActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launched = intent
        val title: String? = if (launched == null) "" else launched.getStringExtra(EXTRA_TITLE)
        val file: String? = if (launched == null) "" else launched.getStringExtra(EXTRA_FILE)
        setContentView(R.layout.activity_doc_view)
        initToolbar(title)
        loadDoc(file)
    }

    /** 同款 AppBar 头部：标题 + 返回箭头 + 状态栏占位撑高。 */
    private fun initToolbar(title: String?) {
        try {
            val toolbar = findViewById<Toolbar>(R.id.toolbar)
            if (toolbar != null) {
                toolbar.title = title
                toolbar.setTitleTextColor(color("color_poem_title", 0xff3d3d3d.toInt()))
                val icon = if (Build.VERSION.SDK_INT >= 21) {
                    R.drawable.ic_arrow_back_black_24dp
                } else {
                    R.drawable.ic_back_black_24dp
                }
                toolbar.setNavigationIcon(
                    ContextCompat.getDrawable(this@AgreementActivity, icon)
                )
                toolbar.setNavigationOnClickListener { finish() }
            }
            val status = findViewById<View>(R.id.iv_status_bar)
            if (status != null) {
                status.layoutParams.height = statusBarHeight()
            }
        } catch (ignored: Throwable) {
            // 头部失败不影响内容展示。
        }
    }

    /** 读 HTML、替换主题占位并载入 WebView。 */
    private fun loadDoc(file: String?) {
        try {
            val view = findViewById<WebView>(R.id.wv_doc_content)
            if (view == null) return
            val settings = view.settings
            settings.defaultTextEncodingName = "utf-8"
            // 夜间由页内 .night 主题自绘；targetSdk=28 不触发系统 Force Dark，无需额外关闭。
            var html = readAsset("gw_docs/$file.html")
            if (html.length == 0) {
                html = "<html><body><p>内容加载失败</p></body></html>"
            }
            html = html.replace("\$THEME\$", if (night()) "night" else "day")
            view.loadDataWithBaseURL(
                "file:///android_asset/gw_docs/", html, "text/html", "utf-8", null
            )
        } catch (ignored: Throwable) {
            // 加载失败不影响页面结构。
        }
    }

    /** 夜间判定：App 内开关 || 系统夜间。 */
    private fun night(): Boolean {
        try {
            if (AppSettings.isNightMode) return true
        } catch (ignored: Throwable) {
            // 设置读取失败按系统夜间判定。
        }
        return try {
            val mask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            mask == Configuration.UI_MODE_NIGHT_YES
        } catch (ignored: Throwable) {
            false
        }
    }

    private fun readAsset(path: String): String {
        try {
            val input = assets.open(path)
            try {
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                }
                return String(out.toByteArray(), Charsets.UTF_8)
            } finally {
                input.close()
            }
        } catch (ignored: Throwable) {
            return ""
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
        private const val EXTRA_FILE = "gw.doc.file"
        private const val EXTRA_TITLE = "gw.doc.title"

        @JvmStatic
        fun open(context: Context, assetFile: String, title: String) {
            try {
                val intent = Intent()
                intent.setClassName(context, AgreementActivity::class.java.name)
                intent.putExtra(EXTRA_FILE, assetFile)
                intent.putExtra(EXTRA_TITLE, title)
                context.startActivity(intent)
            } catch (ignored: Throwable) {
                // 调用方已保证可打开。
            }
        }
    }
}
