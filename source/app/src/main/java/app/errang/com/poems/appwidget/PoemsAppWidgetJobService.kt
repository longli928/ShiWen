package app.errang.com.poems.appwidget

import android.app.job.JobParameters
import android.app.job.JobService
import app.errang.com.poems.gateway.WidgetRefresh

/**
 * 小组件定时任务（jadx 蓝本：appwidget/PoemsAppWidgetJobService.java）。
 *
 * 周期/触发由原 a.a（PoemWidgetManager）注册；本服务与点击服务同一透传，
 * 拉取完成（UI 回调）后 jobFinished，随 M8 锁屏周期逻辑一并核对注册方。
 */
class PoemsAppWidgetJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        WidgetRefresh.fetchAsync(this, Runnable { jobFinished(params, false) })
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
