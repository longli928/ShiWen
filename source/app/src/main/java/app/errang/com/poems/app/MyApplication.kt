package app.errang.com.poems.app

import android.app.Application
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import app.errang.com.poems.core.app.ActivityStack
import app.errang.com.poems.core.graphics.SystemFontInjector
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.gateway.FontGlobal
import app.zengpu.com.utilskit.utils.AppInfo
import app.zengpu.com.utilskit.utils.AppLog

/**
 * 全局 Application（jadx: app/MyApplication.java 全量翻译）。
 *
 * 与原版差异（均经决策登记）：
 * - D-003 友盟 MobclickAgent（app.c.c）与 Crasheye（app.c.b）初始化去除；
 * - multidex 兼容初始化去除（minSdk 21 系统原生支持）；
 * - 锁屏后台初始化线程（screenlocker.b.b）：M8 锁屏里程碑回补。
 */
class MyApplication : Application() {

    private var activityStack: ActivityStack? = null

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 渠道号：原版读 UMENG_CHANNEL meta-data（清单未声明，恒回退默认值，行为一致）
        val channel = try {
            val appInfo = AppInfo.getApplicationInfo(this)
            appInfo?.metaData?.getString("UMENG_CHANNEL") ?: "android_default"
        } catch (e: Exception) {
            "android_default"
        }

        if (activityStack == null) {
            activityStack = ActivityStack().also { it.install(this) }
        }

        // 夜间模式映射（原 e.d(b.c()?2:1)）
        AppCompatDelegate.setDefaultNightMode(
            if (AppSettings.isNightMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO)

        // 全局字体：SERIF 注入霞鹜新致宋（assets/fonts/LXGWNeoZhiSong.ttf，v167 同路径）
        runCatching { SystemFontInjector.replace("fonts/LXGWNeoZhiSong.ttf") }
        // v210：恢复 v167 FontGlobal 全局字体统一（DEFAULT/DEFAULT_BOLD/SANS_SERIF/sDefaults/系统字体映射）
        runCatching { FontGlobal.apply(this) }

        // 原版 release 关调试日志（d.a(this.c=false)）
        AppLog.setEnabled(false)

        // v255：锁屏改为只读系统壁纸，必应壁纸索引预取（screenlocker.b.b）已下线。

        Log.e(TAG, "gw boot v323 kotlin-m102 agreement-reconsent channel=$channel")
    }

    companion object {
        private const val TAG = "GwPage"

        private lateinit var instance: MyApplication

        /** 原静态 a()。 */
        @JvmStatic
        fun app(): MyApplication = instance

        /** 原静态 b()：全局 Context。 */
        @JvmStatic
        fun context(): android.content.Context = instance.applicationContext
    }
}
