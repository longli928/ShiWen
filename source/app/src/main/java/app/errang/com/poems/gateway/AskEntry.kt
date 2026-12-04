package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.Intent

/**
 * AI 问答页入口（阅读页底栏「问AI」点击进入，附当前诗文/章节标题与正文）。
 *
 * 调用方：诗文/典籍三变体阅读页（PoemdetailHorien / PoemDetailVertical /
 * PoemDetail / BookDetailHorien / BookDetailVertical / BookDetail）。
 */
object AskEntry {

    @JvmStatic
    fun open(context: Context, title: String?, content: String?) {
        try {
            val intent = Intent(context, AskActivity::class.java)
            intent.putExtra(AskActivity.EXTRA_TITLE, title ?: "")
            intent.putExtra(AskActivity.EXTRA_CONTENT, content ?: "")
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (ignored: Throwable) {
            // 无法启动时静默。
        }
    }
}
