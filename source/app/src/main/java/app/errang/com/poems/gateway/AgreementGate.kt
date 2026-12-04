package app.errang.com.poems.gateway

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.WebView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.ByteArrayOutputStream

/**
 * v140：首次打开 App 的协议确认闸门（MainActivity.onCreate 尾注入 check）。
 * 两步弹窗：①用户协议（取消/下一步）→ ②隐私协议（取消/确认）；确认后
 * SP(gw_agreement).agreed=true 永不再弹；取消=关闭应用（finishAffinity）。
 * 弹窗内容与 AgreementActivity 同源（assets/gw_docs 下的两份 html，占位符昼夜替换）。
 *
 * v323（D-179）：确认时同时记录两份协议正文的 SHA-256；启动时指纹不一致（任一协议被修改）
 * 则重新弹窗要求再次同意，用户点「我同意」后写入新指纹。
 *
 * 注入点：MainActivity.smali onCreate 尾（invoke-static check）。
 */
object AgreementGate {
    private const val SP_NAME = "gw_agreement"
    private const val KEY_AGREED = "agreed"
    /** 已同意时的协议内容指纹（两份 html 的 SHA-256）。 */
    private const val KEY_AGREED_SIGNATURE = "agreed_signature"

    /** 已确认且协议内容未变化则放行（静默）；协议更新后需要重新同意。 */
    @JvmStatic
    fun agreed(context: Context): Boolean {
        return try {
            val prefs = context.getSharedPreferences(SP_NAME, 0)
            if (!prefs.getBoolean(KEY_AGREED, false)) return false
            // 旧版本只存布尔值，没有指纹：视为协议已更新，重新确认一次。
            val stored = prefs.getString(KEY_AGREED_SIGNATURE, null) ?: return false
            val current = signatureOf(context)
            // 资源读取失败时不阻断使用，按已同意处理。
            if (current.isEmpty()) return true
            stored == current
        } catch (ignored: Throwable) {
            false
        }
    }

    /** 两份协议正文的 SHA-256；读取失败返回空串。 */
    private fun signatureOf(context: Context): String {
        val user = readAsset(context, "gw_docs/user_agreement.html")
        val privacy = readAsset(context, "gw_docs/privacy_policy.html")
        if (user.isEmpty() || privacy.isEmpty()) return ""
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest((user + "\n" + privacy).toByteArray(charset("UTF-8")))
            val hex = StringBuilder(bytes.size * 2)
            for (b in bytes) hex.append(HEX[(b.toInt() shr 4) and 0x0f]).append(HEX[b.toInt() and 0x0f])
            hex.toString()
        } catch (ignored: Throwable) {
            ""
        }
    }

    private val HEX = "0123456789abcdef".toCharArray()

    /** MainActivity.onCreate 尾调用；未确认则弹两步协议。 */
    @JvmStatic
    fun check(activity: Activity) {
        try {
            if (agreed(activity)) return
            if ("app.errang.com.poems.main.activity.MainActivity" != activity.javaClass.name) return
            showStep(activity, 0)
        } catch (ignored: Throwable) {
            // 闸门异常不阻断 App 使用。
        }
    }

    /** step 0=用户协议（取消/下一步），1=隐私协议（取消/确认）。 */
    private fun showStep(activity: Activity, step: Int) {
        val night = night(activity)
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL
        val bg = if (night) 0xff111111.toInt() else 0xffFDFBF8.toInt()
        // v141：圆角与分享（海报）弹窗同款 14dip（v86 dialog_tip_0 cardCornerRadius）。
        val rounded = GradientDrawable()
        rounded.setColor(bg)
        rounded.cornerRadius = dip(activity, 14).toFloat()
        try {
            root.setBackgroundDrawable(rounded)
            if (Build.VERSION.SDK_INT >= 21) {
                root.clipToOutline = true
            }
        } catch (ignored: Throwable) {
            // 极旧版本回退方角。
            root.setBackgroundColor(bg)
        }
        val font = appFont(activity)
        val titleColor = if (night) 0xffb9b9b9.toInt() else 0xff3b3a36.toInt()
        val accent = if (night) 0xff8C7A55.toInt() else 0xffA8814D.toInt()
        val gray = if (night) 0xff8a8a8a.toInt() else 0xff9a948a.toInt()
        val title = TextView(activity)
        title.text = if (step == 0) "用户协议" else "隐私协议"
        title.typeface = font
        title.setTextColor(titleColor)
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f)
        title.gravity = Gravity.CENTER
        val pad = dip(activity, 14)
        title.setPadding(pad, pad, pad, dip(activity, 6))
        root.addView(
            title, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val web = WebView(activity)
        web.settings.defaultTextEncodingName = "utf-8"
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                WebView::class.java.getMethod(
                    "setForceDark", Int::class.javaPrimitiveType
                ).invoke(web, 0)
            } catch (ignored: Throwable) {
                // 个别 ROM 无此方法时忽略。
            }
        }
        var html = readAsset(
            activity, "gw_docs/" + (if (step == 0) "user_agreement" else "privacy_policy") + ".html"
        )
        if (html.isEmpty()) html = "<html><body><p>内容加载失败</p></body></html>"
        html = html.replace("\$THEME\$", if (night) "night" else "day")
        web.loadDataWithBaseURL("file:///android_asset/gw_docs/", html, "text/html", "utf-8", null)
        root.addView(
            web, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        val line = View(activity)
        line.setBackgroundColor(if (night) 0xff3a3a3a.toInt() else 0xffe5dfd3.toInt())
        root.addView(
            line, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1
            )
        )
        val buttons = LinearLayout(activity)
        buttons.orientation = LinearLayout.HORIZONTAL
        val btnPad = dip(activity, 12)
        buttons.setPadding(pad, btnPad / 2, pad, btnPad / 2)
        val cancel = linkButton(activity, "取消", gray, font) {
            dialog.dismiss()
            exitApp(activity)
        }
        val next = linkButton(activity, "我同意", accent, font) {
            dialog.dismiss()
            if (step == 0) {
                showStep(activity, 1)
            } else {
                try {
                    activity.getSharedPreferences(SP_NAME, 0)
                        .edit()
                        .putBoolean(KEY_AGREED, true)
                        .putString(KEY_AGREED_SIGNATURE, signatureOf(activity))
                        .commit()
                } catch (ignored: Throwable) {
                    // 保存失败下次再弹，可接受。
                }
            }
        }
        val half = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        buttons.addView(cancel, half)
        buttons.addView(
            next, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(
            buttons, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        dialog.setContentView(root)
        dialog.show()
        try {
            val dm = activity.resources.displayMetrics
            dialog.window!!.setBackgroundDrawable(rounded)
            dialog.window!!.setLayout(
                (dm.widthPixels * 0.9f).toInt(), (dm.heightPixels * 0.8f).toInt()
            )
        } catch (ignored: Throwable) {
            // 窗口尺寸失败用默认。
        }
    }

    private fun linkButton(
        context: Context, text: String, color: Int, font: Typeface?,
        listener: View.OnClickListener
    ): TextView {
        val view = TextView(context)
        view.text = text
        view.typeface = font
        view.setTextColor(color)
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        view.gravity = Gravity.CENTER
        val pad = dip(context, 10)
        view.setPadding(pad, pad, pad, pad)
        view.setOnClickListener(listener)
        return view
    }

    private fun exitApp(activity: Activity) {
        try {
            if (Build.VERSION.SDK_INT >= 16) {
                activity.finishAffinity()
                return
            }
        } catch (ignored: Throwable) {
            // 低版本/异常回退 finish。
        }
        activity.finish()
    }

    private fun night(context: Context): Boolean {
        try {
            if (app.errang.com.poems.core.setting.AppSettings.isNightMode) return true
        } catch (ignored: Throwable) {
            // 读取失败按系统夜间判定。
        }
        return try {
            val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            mask == Configuration.UI_MODE_NIGHT_YES
        } catch (ignored: Throwable) {
            false
        }
    }

    private fun readAsset(context: Context, path: String): String {
        return try {
            val input = context.assets.open(path)
            try {
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val n = input.read(buffer)
                    if (n <= 0) break
                    out.write(buffer, 0, n)
                }
                String(out.toByteArray(), charset("UTF-8"))
            } finally {
                input.close()
            }
        } catch (ignored: Throwable) {
            ""
        }
    }

    private fun appFont(context: Context): Typeface? {
        try {
            return Typeface.createFromAsset(context.assets, "fonts/LXGWNeoZhiSong.ttf")
        } catch (ignored: Throwable) {
            // 资产缺失时退回全局已替换的 SERIF（同为霞鹜新致宋）。
        }
        return Typeface.SERIF
    }

    private fun dip(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)
}
