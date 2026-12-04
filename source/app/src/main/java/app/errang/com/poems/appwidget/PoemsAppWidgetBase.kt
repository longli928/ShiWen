package app.errang.com.poems.appwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import app.errang.com.poems.gateway.WidgetRefresh

/**
 * 小组件基类（jadx 蓝本：appwidget/PoemsAppWidgetBase.java）。
 *
 * v167 网关已把原生 onUpdate/onReceive（gushiwen1.db 随机名句）整体重定向到
 * [WidgetRefresh.updateWidget]（今日诗词 jinrishici + 点击刷新），本类仅作透传，
 * 行为与 v167 一致；锁屏探测（M8）不在此回补。
 */
abstract class PoemsAppWidgetBase : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager?, ids: IntArray?) {
        WidgetRefresh.updateWidget(context, manager, vertical())
    }

    override fun onReceive(context: Context, intent: Intent) {
        WidgetRefresh.updateWidget(context, null, vertical())
        super.onReceive(context, intent)
    }

    /** 子类区分横竖。 */
    protected abstract fun vertical(): Boolean
}
