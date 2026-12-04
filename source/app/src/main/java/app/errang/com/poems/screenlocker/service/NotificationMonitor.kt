package app.errang.com.poems.screenlocker.service

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * 通知监听（jadx 蓝本：screenlocker/service/NotificationMonitor.java）。
 * 原版为空壳透传（仅保持监听连接不断），改版同样仅保留连接语义。
 */
class NotificationMonitor : NotificationListenerService() {

    override fun onBind(intent: Intent?) = super.onBind(intent)

    override fun onListenerConnected() = super.onListenerConnected()

    override fun onNotificationPosted(sbn: StatusBarNotification?) = super.onNotificationPosted(sbn)

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) =
        super.onNotificationPosted(sbn, rankingMap)

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = super.onNotificationRankingUpdate(rankingMap)

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = super.onNotificationRemoved(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) =
        super.onNotificationRemoved(sbn, rankingMap)
}
