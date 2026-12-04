package app.errang.com.poems.appwidget

import android.app.Service
import android.content.Intent
import android.os.IBinder
import app.errang.com.poems.gateway.WidgetRefresh

/**
 * 小组件刷新服务（jadx 蓝本：appwidget/PoemsAppWidgetService.java）。
 *
 * v167 点击链：widget 布局点击 → PendingIntent.getService → 本服务。
 * 服务本身仅透传到 [WidgetRefresh.fetchAsync]（拉取今日诗词并刷新横竖两块）。
 */
class PoemsAppWidgetService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        WidgetRefresh.fetchAsync(this)
        return START_NOT_STICKY
    }
}
