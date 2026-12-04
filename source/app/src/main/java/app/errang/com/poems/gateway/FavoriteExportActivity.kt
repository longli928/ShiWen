package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date

/**
 * 设置页「导出本地收藏」：把 p.db 的本地诗文收藏（Favorite type=3）与文字收藏（Guhanzi 表）
 * 导出为 HTML。路径由用户经系统文件选择器（ACTION_CREATE_DOCUMENT，API 19+）自选。
 * 本类同时是一个透明 Activity，仅承担选文件与写文件的载体；入口行由 attach() 程序化插入
 * （LoginEntry 同款），插在「清理缓存」行之后。
 *
 * 入口行 attach(Activity) 由设置页（M6/M9）接入；Activity 本体由入口行点击启动。
 */
@Suppress("DEPRECATION")
class FavoriteExportActivity : Activity() {

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        if (Build.VERSION.SDK_INT < 19) {
            GwToast.show(this, "系统版本过低，不支持选择导出位置")
            finish()
            return
        }
        try {
            val intent = Intent("android.intent.action.CREATE_DOCUMENT")
            intent.addCategory("android.intent.category.OPENABLE")
            intent.type = "text/html"
            intent.putExtra("android.intent.extra.TITLE", defaultName())
            startActivityForResult(intent, REQ_CREATE_DOC)
        } catch (t: Throwable) {
            GwToast.show(this, "无法打开系统文件选择器")
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQ_CREATE_DOC || resultCode != RESULT_OK
            || data == null || data.data == null
        ) {
            finish()
            return
        }
        val uri = data.data!!
        val app = applicationContext
        val self = this
        object : Thread() {
            override fun run() {
                val counts = intArrayOf(-1, -1)
                val html = buildHtml(app, counts)
                val message: String
                if (counts[0] + counts[1] <= 0) {
                    message = "没有可导出的收藏"
                } else {
                    val wrote = write(self, uri, html)
                    message = if (wrote)
                        "导出成功：诗文 " + counts[0] + " 条 · 文字 " + counts[1] + " 条"
                    else
                        "导出失败，请重试"
                }
                self.runOnUiThread(object : Runnable {
                    override fun run() {
                        GwToast.show(self, message)
                        self.finish()
                    }
                })
            }
        }.start()
    }

    companion object {
        private const val TAG = "gateway_export_row"
        private const val REQ_CREATE_DOC = 4666

        // ---------- 入口行注入（设置页 onCreate 末尾调用） ----------

        @JvmStatic
        fun attach(activity: Activity) {
            try {
                val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
                if (content.childCount == 0) return
                val root = content.getChildAt(0)
                if (root !is LinearLayout) return
                val column = root
                if (column.findViewWithTag<View>(TAG) != null) return
                val anchor = anchorIndex(column)
                // 「清理缓存」行后紧跟原生分割线：新行插到原生线之后（复用它作上边线），
                // 再补一条同款线作下边线——保证上下各一条、无双线。
                val rowAt = Math.min(anchor + 2, column.childCount)
                column.addView(row(activity), rowAt)
                column.addView(divider(activity), rowAt + 1)
            } catch (ignored: Throwable) {
                // 布局与预期不符时静默跳过，不影响原设置页。
            }
        }

        /** 锚点=「清理缓存」行下标；找不到则退回末尾。 */
        private fun anchorIndex(column: LinearLayout): Int {
            try {
                val id = column.resources.getIdentifier(
                    "rl_clear_cache", "id", column.context.packageName
                )
                if (id != 0) {
                    val v = column.findViewById<View>(id)
                    if (v != null) {
                        val i = column.indexOfChild(v)
                        if (i >= 0) return i
                    }
                }
            } catch (ignored: Throwable) {
            }
            return Math.max(0, column.childCount - 1)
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
            row.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View) {
                    try {
                        activity.startActivity(Intent(activity, FavoriteExportActivity::class.java))
                    } catch (t: Throwable) {
                        GwToast.show(activity, "无法打开导出")
                    }
                }
            })

            val label = TextView(activity)
            label.text = "导出本地收藏"
            label.typeface = LoginEntry.appFont(activity)
            label.setTextColor(color(context, "color_poem_title", 0xff3d3d3d.toInt()))
            label.setTextSize(
                android.util.TypedValue.COMPLEX_UNIT_PX,
                dim(context, "x50", dp(context, 17)).toFloat()
            )
            val labelLayout = RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            labelLayout.addRule(RelativeLayout.ALIGN_PARENT_LEFT)
            labelLayout.addRule(RelativeLayout.CENTER_VERTICAL)
            row.addView(label, labelLayout)

            val arrow = TextView(activity)
            var arrowIcon = activity.resources
                .getIdentifier("ic_jiantou_you", "mipmap", activity.packageName)
            if (arrowIcon == 0) arrowIcon = activity.resources
                .getIdentifier("ic_jiantou_you", "drawable", activity.packageName)
            if (arrowIcon != 0) {
                arrow.setBackgroundResource(arrowIcon)
                // 与原生条目箭头颜色一致（运行时 setBackgroundResource 的视图不吃系统着色）。
                LoginEntry.tintArrow(arrow)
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
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dim(activity, "x1", 1))
            )
            layout.leftMargin = dim(activity, "x40", dp(activity, 14))
            line.layoutParams = layout
            line.setBackgroundColor(color(activity, "color_tablayout_divide", 0xffaaaaaa.toInt()))
            return line
        }

        // ---------- 选文件与写文件 ----------

        private fun defaultName(): String {
            return "诗文收藏_" + SimpleDateFormat("yyyy-MM-dd").format(Date()) + ".html"
        }

        private fun write(context: Context, uri: Uri, html: String): Boolean {
            var os: OutputStream? = null
            return try {
                os = context.contentResolver.openOutputStream(uri)
                os!!.write(html.toByteArray(charset("UTF-8")))
                os.flush()
                true
            } catch (t: Throwable) {
                false
            } finally {
                try {
                    os?.close()
                } catch (ignored: Throwable) {
                }
            }
        }

        // ---------- 读库与 HTML 生成 ----------

        /** counts:[0]=本地诗文条数（Favorite type=3），[1]=文字条数（Guhanzi）。 */
        private fun buildHtml(context: Context, counts: IntArray): String {
            val poems = StringBuilder()
            var poemCount = 0
            val hanzis = StringBuilder()
            var hanziCount = 0
            var db: SQLiteDatabase? = null
            try {
                val file: File? = context.getDatabasePath("p.db")
                if (file != null && file.exists()) {
                    val opened: SQLiteDatabase = SQLiteDatabase.openDatabase(
                        file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
                    )
                    db = opened
                    val c: Cursor? = opened.rawQuery(
                        "SELECT name, author, cont FROM Favorite WHERE type=3 ORDER BY id DESC", null
                    )
                    while (c != null && c.moveToNext()) {
                        poemCount++
                        poems.append("<div class=\"poem\"><div class=\"t\">")
                            .append(esc(c.getString(0))).append("</div>")
                        val author = c.getString(1)
                        if (author != null && author.length > 0) {
                            poems.append("<div class=\"a\">").append(esc(author)).append("</div>")
                        }
                        poems.append("<div class=\"c\">").append(esc(nl(c.getString(2))))
                            .append("</div></div>")
                    }
                    c?.close()
                    val h: Cursor? = opened.rawQuery(
                        "SELECT hanzi, yinjie, shiyi, bushou, zongbihuashu, bishun "
                            + "FROM Guhanzi ORDER BY id DESC", null
                    )
                    while (h != null && h.moveToNext()) {
                        hanziCount++
                        hanzis.append("<div class=\"hz\"><div class=\"z\">")
                            .append(esc(h.getString(0))).append("</div>")
                        val yinjie = h.getString(1)
                        if (yinjie != null && yinjie.length > 0) {
                            hanzis.append("<div class=\"p\">").append(esc(yinjie)).append("</div>")
                        }
                        hanzis.append("<div class=\"d\">")
                            .append(esc(or(h.getString(3), "—")))
                            .append("部 · ")
                            .append(if (h.isNull(4)) "—" else h.getInt(4).toString())
                            .append("画</div>")
                        hanzis.append("<div class=\"s\">").append(esc(or(h.getString(2), "")))
                            .append("</div>")
                        val bishun = h.getString(5)
                        if (bishun != null && bishun.length > 0) {
                            hanzis.append("<div class=\"b\">笔顺：").append(esc(bishun)).append("</div>")
                        }
                        hanzis.append("</div>")
                    }
                    h?.close()
                }
            } catch (ignored: Throwable) {
                // 读库失败按空处理。
            } finally {
                try {
                    db?.close()
                } catch (ignored: Throwable) {
                }
            }
            counts[0] = poemCount
            counts[1] = hanziCount

            val whenText = SimpleDateFormat("yyyy-MM-dd HH:mm").format(Date())
            val html = StringBuilder()
            html.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>诗文 · 我的收藏</title><style>")
                .append("body{font-family:\"Kaiti SC\",\"KaiTi\",\"STKaiti\",serif;")
                .append("max-width:720px;margin:0 auto;padding:24px 16px;color:#333;background:#faf8f3;}")
                .append("h1{font-size:22px;text-align:center;margin:8px 0 4px;}")
                .append(".meta{text-align:center;color:#999;font-size:12px;margin-bottom:8px;}")
                .append("h2{font-size:18px;border-left:4px solid #b03a2e;padding-left:8px;margin:28px 0 12px;}")
                .append(".poem{margin:0 0 16px;padding:14px 16px;background:#fff;")
                .append("border:1px solid #eee0cf;border-radius:8px;}")
                .append(".poem .t{font-size:17px;font-weight:bold;}")
                .append(".poem .a{color:#8a6d3b;font-size:13px;margin:2px 0 8px;}")
                .append(".poem .c{font-size:15px;line-height:1.9;white-space:pre-wrap;}")
                .append(".grid{display:flex;flex-wrap:wrap;gap:12px;}")
                .append(".hz{width:150px;padding:12px;background:#fff;border:1px solid #eee0cf;")
                .append("border-radius:8px;box-sizing:border-box;}")
                .append(".hz .z{font-size:30px;text-align:center;}")
                .append(".hz .p{color:#b03a2e;text-align:center;font-size:13px;margin:2px 0 4px;}")
                .append(".hz .d{color:#999;font-size:12px;text-align:center;margin-bottom:6px;}")
                .append(".hz .s{font-size:13px;line-height:1.6;}")
                .append(".hz .b{color:#999;font-size:12px;margin-top:4px;}")
                .append(".empty{color:#aaa;text-align:center;margin:16px 0;}")
                .append("</style></head><body>")
                .append("<h1>诗文 · 我的收藏</h1>")
                .append("<div class=\"meta\">导出于 ").append(whenText)
                .append(" · 本地收藏 ").append(poemCount).append(" 条 · 文字收藏 ")
                .append(hanziCount).append(" 条</div>")
                .append("<h2>本地收藏（诗文）</h2>")
            if (poemCount > 0) html.append(poems)
            else html.append("<div class=\"empty\">（空）</div>")
            html.append("<h2>文字收藏（汉字）</h2>")
            if (hanziCount > 0) html.append("<div class=\"grid\">").append(hanzis).append("</div>")
            else html.append("<div class=\"empty\">（空）</div>")
            html.append("</body></html>")
            return html.toString()
        }

        private fun nl(s: String?): String {
            return if (s == null) "" else s.replace("\r\n", "\n").replace("\r", "\n")
        }

        private fun or(s: String?, fallback: String): String {
            return if (s == null || s.length == 0) fallback else s
        }

        private fun esc(s: String?): String {
            if (s == null) return ""
            val out = StringBuilder(s.length)
            for (i in 0 until s.length) {
                val ch = s[i]
                if (ch == '&') out.append("&amp;")
                else if (ch == '<') out.append("&lt;")
                else if (ch == '>') out.append("&gt;")
                else if (ch == '"') out.append("&quot;")
                else out.append(ch)
            }
            return out.toString()
        }

        // ---------- 资源取值兜底 ----------

        private fun dim(context: Context, name: String, fallback: Int) = GwRes.dim(context, name, fallback)

        private fun color(context: Context, name: String, fallback: Int) = GwRes.color(context, name, fallback)

        private fun dp(context: Context, value: Int): Int {
            return Math.round(value * context.resources.displayMetrics.density)
        }
    }
}
