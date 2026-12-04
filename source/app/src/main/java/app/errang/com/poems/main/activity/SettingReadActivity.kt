package app.errang.com.poems.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import com.ShiWen.R
import app.errang.com.poems.core.event.EventHub
import app.errang.com.poems.core.event.ReadSettingsChangedEvent
import app.errang.com.poems.core.setting.ReadSettings
import app.errang.com.poems.gateway.EdgeTapSetting
import app.errang.com.poems.main.activity.base.BaseActivity
import app.zengpu.com.utilskit.utils.SystemBarHelper

/**
 * 阅读设置页（jadx: main/activity/SettingReadActivity.java 全量翻译）。
 *
 * 字号 / 切换章节（网关 [EdgeTapSetting]）/ 文字方向 / 竖排方向 / 行距 / 字距 / 下划线。
 * 与原版一致：只有字号变更会发 [ReadSettingsChangedEvent]，其余设置由阅读页下次进入时读取。
 */
class SettingReadActivity : BaseActivity(), View.OnClickListener {

    private lateinit var toolbar: Toolbar
    private lateinit var ivStatusBar: ImageView

    private lateinit var textSizeSmall: TextView
    private lateinit var textSizeNormal: TextView
    private lateinit var textSizeBig: TextView

    private lateinit var llVerticalSetting: LinearLayout
    private lateinit var textVertical: TextView
    private lateinit var textHorizontal: TextView
    private lateinit var textRtl: TextView
    private lateinit var textLtr: TextView

    private lateinit var lineSpacingSmall: TextView
    private lateinit var lineSpacingNormal: TextView
    private lateinit var lineSpacingBig: TextView

    private lateinit var charSpacingSmall: TextView
    private lateinit var charSpacingNormal: TextView
    private lateinit var charSpacingBig: TextView

    private lateinit var switchUnderLine: SwitchCompat

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting_read)

        toolbar = findViewById(R.id.toolbar)
        ivStatusBar = findViewById(R.id.iv_status_bar)

        textSizeSmall = findViewById(R.id.tv_text_size_small)
        textSizeNormal = findViewById(R.id.tv_text_size_normal)
        textSizeBig = findViewById(R.id.tv_text_size_big)

        llVerticalSetting = findViewById(R.id.ll_vertical_setting)
        textVertical = findViewById(R.id.tv_text_vertical)
        textHorizontal = findViewById(R.id.tv_text_horizontal)
        textRtl = findViewById(R.id.tv_text_rtl)
        textLtr = findViewById(R.id.tv_text_ltr)

        lineSpacingSmall = findViewById(R.id.tv_text_line_spacing_small)
        lineSpacingNormal = findViewById(R.id.tv_text_line_spacing_normal)
        lineSpacingBig = findViewById(R.id.tv_text_line_spacing_big)

        charSpacingSmall = findViewById(R.id.tv_text_char_spacing_small)
        charSpacingNormal = findViewById(R.id.tv_text_char_spacing_normal)
        charSpacingBig = findViewById(R.id.tv_text_char_spacing_big)

        switchUnderLine = findViewById(R.id.sc_switch_under_line)

        for (view in listOf(
            textSizeSmall, textSizeNormal, textSizeBig,
            textVertical, textHorizontal, textRtl, textLtr,
            lineSpacingSmall, lineSpacingNormal, lineSpacingBig,
            charSpacingSmall, charSpacingNormal, charSpacingBig
        )) {
            view.setOnClickListener(this)
        }

        setupToolbar()
        bindState()

        // 网关「切换章节」两侧/滚动选择器（v167 原样行为）。
        EdgeTapSetting.wire(this)
    }

    /** 原 n()：状态栏占位 + 标题/返回箭头。 */
    @Suppress("DEPRECATION")
    private fun setupToolbar() {
        val lp = ivStatusBar.layoutParams
        lp.height = SystemBarHelper.getStatusBarHeight(this)
        ivStatusBar.layoutParams = lp

        toolbar.setTitle("阅读设置")
        val titleColor = resources.getColor(R.color.color_poem_title)
        toolbar.setTitleTextColor(titleColor)
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        if (android.os.Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(titleColor, android.graphics.PorterDuff.Mode.SRC_IN)
        }
        toolbar.setOnClickListener(null)
        toolbar.setNavigationOnClickListener { finish() }
    }

    /** 原 o()：按持久化设置恢复全部选中态。 */
    private fun bindState() {
        applyTextSize(ReadSettings.textSize)
        applyTextDirection(ReadSettings.isVertical)
        applyLeftToRight(ReadSettings.isLeftToRight)
        applyLineSpacing(ReadSettings.lineSpacing)
        applyCharSpacing(ReadSettings.charSpacing)

        switchUnderLine.isChecked = ReadSettings.isUnderLine
        switchUnderLine.setOnCheckedChangeListener { _, checked ->
            ReadSettings.isUnderLine = checked
        }
    }

    /** 原 d(int)：字号选中态（小 16 / 中 18 / 大 20）。 */
    private fun applyTextSize(size: Int) {
        textSizeSmall.isActivated = size == 16
        textSizeNormal.isActivated = size == 18
        textSizeBig.isActivated = size == 20
    }

    /** 原 a(boolean)：竖排/横排选中态与竖排设置区显隐。 */
    private fun applyTextDirection(vertical: Boolean) {
        textVertical.isActivated = vertical
        textHorizontal.isActivated = !vertical
        llVerticalSetting.visibility = if (vertical) View.VISIBLE else View.GONE
    }

    /** 原 b(boolean)：竖排阅读方向（右→左 / 左→右）。 */
    private fun applyLeftToRight(leftToRight: Boolean) {
        textLtr.isActivated = leftToRight
        textRtl.isActivated = !leftToRight
    }

    /** 原 e(int)：行距选中态（小 8 / 中 15 / 大 20）。 */
    private fun applyLineSpacing(spacing: Int) {
        lineSpacingSmall.isActivated = spacing == 8
        lineSpacingNormal.isActivated = spacing == 15
        lineSpacingBig.isActivated = spacing == 20
    }

    /** 原 f(int)：字距选中态（小 1 / 中 2 / 大 3）。 */
    private fun applyCharSpacing(spacing: Int) {
        charSpacingSmall.isActivated = spacing == 1
        charSpacingNormal.isActivated = spacing == 2
        charSpacingBig.isActivated = spacing == 3
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.tv_text_size_small, R.id.tv_text_size_normal, R.id.tv_text_size_big -> {
                if (view.isActivated) return
                ReadSettings.textSize = when (view.id) {
                    R.id.tv_text_size_small -> 16
                    R.id.tv_text_size_normal -> 18
                    else -> 20
                }
                applyTextSize(ReadSettings.textSize)
                EventHub.post(ReadSettingsChangedEvent())
            }
            R.id.tv_text_vertical, R.id.tv_text_horizontal -> {
                if (view.isActivated) return
                ReadSettings.isVertical = view.id == R.id.tv_text_vertical
                applyTextDirection(ReadSettings.isVertical)
            }
            R.id.tv_text_rtl, R.id.tv_text_ltr -> {
                if (view.isActivated) return
                ReadSettings.isLeftToRight = view.id == R.id.tv_text_ltr
                applyLeftToRight(ReadSettings.isLeftToRight)
            }
            R.id.tv_text_line_spacing_small,
            R.id.tv_text_line_spacing_normal,
            R.id.tv_text_line_spacing_big -> {
                if (view.isActivated) return
                ReadSettings.lineSpacing = when (view.id) {
                    R.id.tv_text_line_spacing_small -> 8
                    R.id.tv_text_line_spacing_normal -> 15
                    else -> 20
                }
                applyLineSpacing(ReadSettings.lineSpacing)
            }
            R.id.tv_text_char_spacing_small,
            R.id.tv_text_char_spacing_normal,
            R.id.tv_text_char_spacing_big -> {
                if (view.isActivated) return
                ReadSettings.charSpacing = when (view.id) {
                    R.id.tv_text_char_spacing_small -> 1
                    R.id.tv_text_char_spacing_normal -> 2
                    else -> 3
                }
                applyCharSpacing(ReadSettings.charSpacing)
            }
        }
    }

    companion object {
        /** 原静态 a(Context)。 */
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SettingReadActivity::class.java))
        }
    }
}
