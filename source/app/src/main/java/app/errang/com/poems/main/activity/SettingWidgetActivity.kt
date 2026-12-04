package app.errang.com.poems.main.activity

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import com.ShiWen.R
import app.errang.com.poems.core.setting.WidgetSettings
import app.errang.com.poems.gateway.WidgetRefresh
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.screenlocker.widget.LockScreenColorDialog
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.ToastUtils

/**
 * 小组件设置页（jadx: main/activity/SettingWidgetActivity.java 全量翻译）。
 *
 * 字号四档（微 24 / 平 28 / 硕 32 / 广 36）与字体颜色，改动即刷新桌面小组件。
 * 原 flask colorpicker 圆形色轮换成项目内等价实现 [LockScreenColorDialog]。
 */
class SettingWidgetActivity : BaseActivity(), View.OnClickListener {

    private lateinit var toolbar: Toolbar
    private lateinit var ivStatusBar: ImageView
    private lateinit var tvSmall: TextView
    private lateinit var tvNormal: TextView
    private lateinit var tvBig: TextView
    private lateinit var tvHuge: TextView
    private lateinit var tvColorPreview: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting_widget)

        toolbar = findViewById(R.id.toolbar)
        ivStatusBar = findViewById(R.id.iv_status_bar)
        tvSmall = findViewById(R.id.tv_text_size_small)
        tvNormal = findViewById(R.id.tv_text_size_normal)
        tvBig = findViewById(R.id.tv_text_size_big)
        tvHuge = findViewById(R.id.tv_text_size_huge)
        tvColorPreview = findViewById(R.id.tv_text_color)

        for (view in listOf(tvSmall, tvNormal, tvBig, tvHuge)) {
            view.setOnClickListener(this)
        }
        findViewById<View>(R.id.ll_text_color).setOnClickListener(this)
        findViewById<View>(R.id.ll_widget_update).setOnClickListener(this)

        setupToolbar()
        bindState()
    }

    /** 原 n()：状态栏占位 + 标题/返回箭头。 */
    @Suppress("DEPRECATION")
    private fun setupToolbar() {
        val lp = ivStatusBar.layoutParams
        lp.height = SystemBarHelper.getStatusBarHeight(this)
        ivStatusBar.layoutParams = lp

        toolbar.setTitle("小组件设置")
        val titleColor = resources.getColor(R.color.color_poem_title)
        toolbar.setTitleTextColor(titleColor)
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        if (android.os.Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(titleColor, android.graphics.PorterDuff.Mode.SRC_IN)
        }
        toolbar.setNavigationOnClickListener { finish() }
    }

    /** 原 o()：按持久化设置恢复字号选中态与颜色预览。 */
    private fun bindState() {
        applyTextSize(WidgetSettings.textSize)
        tvColorPreview.setBackgroundColor(Color.parseColor(WidgetSettings.textColor))
    }

    /** 原 d(int)：字号选中态（24/28/32/36）。 */
    private fun applyTextSize(size: Int) {
        tvSmall.isActivated = size == 24
        tvNormal.isActivated = size == 28
        tvBig.isActivated = size == 32
        tvHuge.isActivated = size == 36
    }

    /** 原 w()：横竖两组桌面小组件立即重绘。 */
    private fun refreshWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        WidgetRefresh.updateWidget(this, manager, true)
        WidgetRefresh.updateWidget(this, manager, false)
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.tv_text_size_small,
            R.id.tv_text_size_normal,
            R.id.tv_text_size_big,
            R.id.tv_text_size_huge -> {
                if (view.isActivated) return
                WidgetSettings.textSize = when (view.id) {
                    R.id.tv_text_size_small -> 24
                    R.id.tv_text_size_normal -> 28
                    R.id.tv_text_size_big -> 32
                    else -> 36
                }
                applyTextSize(WidgetSettings.textSize)
                refreshWidgets()
            }
            R.id.ll_widget_update -> {
                refreshWidgets()
                ToastUtils.show(this, "已刷新")
            }
            R.id.ll_text_color -> {
                LockScreenColorDialog.show(
                    this,
                    "选择小组件字体颜色",
                    WidgetSettings.textColor,
                    false
                ) { color ->
                    WidgetSettings.setTextColor(color)
                    tvColorPreview.setBackgroundColor(Color.parseColor(WidgetSettings.textColor))
                    refreshWidgets()
                }
            }
        }
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SettingWidgetActivity::class.java))
        }
    }
}
