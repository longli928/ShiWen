package app.errang.com.poems.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import com.ShiWen.R
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.NightModeEvent
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.gateway.CacheCleaner
import app.errang.com.poems.gateway.FavoriteExportActivity
import app.errang.com.poems.gateway.LoginEntry
import app.errang.com.poems.gateway.SettingAboutActivity
import app.errang.com.poems.gateway.SettingSplashActivity
import app.errang.com.poems.main.activity.base.BaseActivity
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.LoadingUtils
import app.zengpu.com.utilskit.widget.ToastUtils

/**
 * 系统设置页（jadx: main/activity/SettingSystemActivity.java 全量翻译）。
 *
 * 与原版一致：阅读设置 / 组件设置 / 开屏设置 / 夜间模式开关 / 清理缓存 / 声明与关于，
 * 以及网关注入的账户行（LoginEntry.attach）与收藏导出（FavoriteExportActivity.attach）。
 * 缓存统计与清理直调 [CacheCleaner]（原 app/a 的 d()/e()），RxJava 链改为后台线程。
 */
class SettingSystemActivity : BaseActivity(), View.OnClickListener {

    private lateinit var toolbar: Toolbar
    private lateinit var ivStatusBar: ImageView
    private lateinit var rlSettingRead: RelativeLayout
    private lateinit var rlSettingWidget: RelativeLayout
    private lateinit var scSwitch: SwitchCompat
    private lateinit var rlClearCache: RelativeLayout
    private lateinit var tvCache: TextView
    private lateinit var rlDeclaration: RelativeLayout
    private lateinit var rlSettingSplash: RelativeLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        toolbar = findViewById(R.id.toolbar)
        ivStatusBar = findViewById(R.id.iv_status_bar)
        rlSettingRead = findViewById(R.id.rl_setting_read)
        rlSettingWidget = findViewById(R.id.rl_setting_widget)
        scSwitch = findViewById(R.id.sc_switch)
        rlClearCache = findViewById(R.id.rl_clear_cache)
        tvCache = findViewById(R.id.tv_cache)
        rlDeclaration = findViewById(R.id.rl_declaration)
        rlSettingSplash = findViewById(R.id.rl_setting_splash)

        rlSettingRead.setOnClickListener(this)
        rlSettingWidget.setOnClickListener(this)
        rlClearCache.setOnClickListener(this)
        rlDeclaration.setOnClickListener(this)
        rlSettingSplash.setOnClickListener(this)

        setupToolbar()
        bindCacheAndNight()

        // 网关注入：设置页账户行与收藏导出入口（v167 原样行为）。
        LoginEntry.attach(this)
        FavoriteExportActivity.attach(this)
    }

    /** 原 w()：状态栏占位 + 标题/返回箭头。 */
    @Suppress("DEPRECATION")
    private fun setupToolbar() {
        val lp = ivStatusBar.layoutParams
        lp.height = SystemBarHelper.getStatusBarHeight(this)
        ivStatusBar.layoutParams = lp

        toolbar.setTitle("系统设置")
        val titleColor = resources.getColor(R.color.color_poem_title)
        toolbar.setTitleTextColor(titleColor)
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        if (android.os.Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(titleColor, android.graphics.PorterDuff.Mode.SRC_IN)
        }
        toolbar.setNavigationOnClickListener { finish() }
    }

    /** 原 x()：夜间开关初值 + 缓存大小文案 + 开关监听。 */
    private fun bindCacheAndNight() {
        scSwitch.isChecked = AppSettings.isNightMode
        val cache = CacheCleaner.size(this)
        tvCache.text = if (cache == "0") "很干净" else cache
        scSwitch.setOnCheckedChangeListener { _, checked ->
            AppSettings.isNightMode = checked
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
            finish()
            EventHub.post(NightModeEvent(checked))
        }
    }

    /** 原 presenter（main/e/b/e）：加载框 + 后台清理 + 成功/失败回调（n()/o()）。 */
    private fun clearCache() {
        LoadingUtils.show(this)
        Thread {
            val success = CacheCleaner.clear(this)
            runOnUiThread {
                LoadingUtils.dismiss()
                if (success) {
                    ToastUtils.show(this, "清理成功")
                    tvCache.text = "很干净"
                } else {
                    ToastUtils.show(this, "清理失败")
                }
            }
        }.start()
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.rl_clear_cache -> {
                if (tvCache.text.toString() != "很干净") {
                    clearCache()
                }
            }
            R.id.rl_declaration -> SettingAboutActivity.open(this)
            R.id.rl_setting_read -> SettingReadActivity.start(this)
            R.id.rl_setting_widget -> SettingWidgetActivity.start(this)
            R.id.rl_setting_splash -> SettingSplashActivity.open(this)
        }
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SettingSystemActivity::class.java))
        }
    }
}
