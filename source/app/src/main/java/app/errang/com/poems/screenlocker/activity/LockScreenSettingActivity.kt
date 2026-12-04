package app.errang.com.poems.screenlocker.activity

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import android.view.ViewGroup
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import app.errang.com.poems.core.app.ActivityStack
import app.errang.com.poems.gateway.WidgetRefresh
import app.errang.com.poems.main.activity.base.BaseActivity
import app.errang.com.poems.screenlocker.keepalive.KeepAlarm
import app.errang.com.poems.screenlocker.notification.LockScreenNotifier
import app.errang.com.poems.screenlocker.setting.LockScreenSettings
import app.errang.com.poems.screenlocker.trigger.LockScreenTrigger
import app.errang.com.poems.screenlocker.widget.LockScreenColorDialog
import app.errang.com.poems.screenlocker.widget.LockScreenTipDialog
import app.zengpu.com.utilskit.utils.AppLog
import app.zengpu.com.utilskit.widget.ToastUtils
import com.ShiWen.R

/** 仅按 v167 的设置页、AppSettingUtils 与原提示框流程翻译。 */
class LockScreenSettingActivity : BaseActivity(),
    View.OnClickListener, CompoundButton.OnCheckedChangeListener {

    private lateinit var statusText: TextView
    private lateinit var switchLock: SwitchCompat
    private lateinit var unlockL2R: TextView
    private lateinit var unlockB2T: TextView
    private lateinit var textVertical: TextView
    private lateinit var textHorizontal: TextView
    private lateinit var sizeDate: SeekBar
    private lateinit var sizeTime: SeekBar
    private lateinit var sizePoem: SeekBar
    private lateinit var sizeDateValue: TextView
    private lateinit var sizeTimeValue: TextView
    private lateinit var sizePoemValue: TextView
    private lateinit var textColorEntry: TextView
    private lateinit var formatDigital: TextView
    private lateinit var formatHanzi: TextView
    private lateinit var clockYearGanZhi: TextView
    private lateinit var clockYearAd: TextView
    private lateinit var clockDayGanZhi: TextView
    private lateinit var clockDayLunar: TextView
    private lateinit var clockDayGregorian: TextView
    private lateinit var clockHourNumber: TextView
    private lateinit var clockHourShichen: TextView
    private lateinit var switchTime: SwitchCompat

    fun refreshLockStatus() {
        switchLock.isChecked = LockScreenSettings.isScreenLockOn()
        statusText.text = if (LockScreenSettings.isScreenLockOn()) "锁屏已开启" else "锁屏已关闭"
    }

    private fun setActivationL2R(l2r: Boolean) {
        unlockL2R.isActivated = l2r
        unlockB2T.isActivated = !l2r
    }

    private fun setActivationVertical(vertical: Boolean) {
        textVertical.isActivated = vertical
        textHorizontal.isActivated = !vertical
    }

    /** v260：三档改滑块后，字号状态由 SeekBar 自身展示，这里只剩诗文字号回显。 */
    private fun bindSizeSeekBars() {
        sizeDate.max = SIZE_MAX - SIZE_MIN
        sizeTime.max = SIZE_MAX - SIZE_MIN
        sizePoem.max = SIZE_MAX - SIZE_MIN
        sizeDate.progress = LockScreenSettings.clockDateSize() - SIZE_MIN
        sizeTime.progress = LockScreenSettings.clockTimeSize() - SIZE_MIN
        sizePoem.progress = LockScreenSettings.textSize() - SIZE_MIN
        sizeDateValue.text = LockScreenSettings.clockDateSize().toString()
        sizeTimeValue.text = LockScreenSettings.clockTimeSize().toString()
        sizePoemValue.text = LockScreenSettings.textSize().toString()
        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                val size = progress + SIZE_MIN
                when (bar.id) {
                    R.id.sb_size_date -> {
                        LockScreenSettings.setClockDateSize(size)
                        sizeDateValue.text = size.toString()
                    }
                    R.id.sb_size_time -> {
                        LockScreenSettings.setClockTimeSize(size)
                        sizeTimeValue.text = size.toString()
                    }
                    else -> {
                        LockScreenSettings.setTextSize(size)
                        sizePoemValue.text = size.toString()
                    }
                }
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        }
        listOf(sizeDate, sizeTime, sizePoem).forEach { it.setOnSeekBarChangeListener(listener) }
    }

    /** v260：时间格式为数字时，年份/日期/时刻三组格式不可选。 */
    private fun refreshFormatRowsEnabled() {
        val enabled = !LockScreenSettings.isTimeDigital()
        intArrayOf(R.id.ll_clock_year, R.id.ll_clock_day, R.id.ll_clock_hour).forEach { id ->
            findViewById<View>(id).apply {
                alpha = if (enabled) 1f else 0.35f
                isEnabled = enabled
                descendants().forEach { child -> child.isEnabled = enabled }
            }
        }
    }

    private fun View.descendants(): List<View> {
        if (this !is ViewGroup) return emptyList()
        val list = mutableListOf<View>()
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            list += child
            list += child.descendants()
        }
        return list
    }

    private fun refreshTimeFormat() {
        formatDigital.isActivated = LockScreenSettings.isTimeDigital()
        formatHanzi.isActivated = !LockScreenSettings.isTimeDigital()
    }

    /** v259：汉字时钟的年份/日期/时刻格式状态。 */
    private fun refreshClockFormat() {
        val ganzhi = LockScreenSettings.isClockYearGanZhi()
        clockYearGanZhi.isActivated = ganzhi
        clockYearAd.isActivated = !ganzhi
        val dayMode = LockScreenSettings.clockDayMode()
        clockDayGanZhi.isActivated = dayMode == 0
        clockDayLunar.isActivated = dayMode == 1
        clockDayGregorian.isActivated = dayMode == 2
        val hourShichen = LockScreenSettings.clockHourMode() == 1
        clockHourShichen.isActivated = hourShichen
        clockHourNumber.isActivated = !hourShichen
    }

    private fun refreshWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        WidgetRefresh.updateWidget(this, manager, true)
        WidgetRefresh.updateWidget(this, manager, false)
    }

    private fun showTip(message: String, tag: String, centered: Boolean = true) {
        LockScreenTipDialog.create(message, true, centered).show(supportFragmentManager, tag)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting_lock_screen)
        bindAll()
    }

    private fun bindAll() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        val statusBar = findViewById<ImageView>(R.id.iv_status_bar)
        val heightId = resources.getIdentifier("status_bar_height", "dimen", "android")
        statusBar.layoutParams.height = if (heightId == 0) 0 else resources.getDimensionPixelSize(heightId)
        toolbar.title = "诗笺锁屏"
        toolbar.setTitleTextColor(resources.getColor(R.color.color_poem_title))
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        if (Build.VERSION.SDK_INT < 21) {
            toolbar.navigationIcon?.setColorFilter(resources.getColor(R.color.color_poem_title), PorterDuff.Mode.SRC_IN)
        }
        toolbar.setNavigationOnClickListener { finish() }
        statusText = findViewById(R.id.tv_lock_status)
        switchLock = findViewById(R.id.sc_switch_lock_screen)
        unlockL2R = findViewById(R.id.tv_unlock_l2r)
        unlockB2T = findViewById(R.id.tv_unlock_b2t)
        textVertical = findViewById(R.id.tv_text_vertical)
        textHorizontal = findViewById(R.id.tv_text_horizontal)
        sizeDate = findViewById(R.id.sb_size_date)
        sizeTime = findViewById(R.id.sb_size_time)
        sizePoem = findViewById(R.id.sb_size_poem)
        sizeDateValue = findViewById(R.id.tv_size_date_value)
        sizeTimeValue = findViewById(R.id.tv_size_time_value)
        sizePoemValue = findViewById(R.id.tv_size_poem_value)
        textColorEntry = findViewById(R.id.tv_text_color)
        formatDigital = findViewById(R.id.tv_time_format_digital)
        formatHanzi = findViewById(R.id.tv_time_format_hanzi)
        clockYearGanZhi = findViewById(R.id.tv_clock_year_ganzhi)
        clockYearAd = findViewById(R.id.tv_clock_year_ad)
        clockDayGanZhi = findViewById(R.id.tv_clock_day_ganzhi)
        clockDayLunar = findViewById(R.id.tv_clock_day_lunar)
        clockDayGregorian = findViewById(R.id.tv_clock_day_gregorian)
        clockHourNumber = findViewById(R.id.tv_clock_hour_number)
        clockHourShichen = findViewById(R.id.tv_clock_hour_shichen)
        switchTime = findViewById(R.id.sc_switch_show_time)
        refreshLockStatus()
        setActivationL2R(LockScreenSettings.isOrientationL2R())
        setActivationVertical(LockScreenSettings.isTextVertical())
        textColorEntry.setBackgroundColor(Color.parseColor(LockScreenSettings.textColor()))
        switchTime.isChecked = LockScreenSettings.isShowTime()
        findViewById<View>(R.id.ll_time_format).visibility = if (switchTime.isChecked) View.VISIBLE else View.GONE
        bindSizeSeekBars()
        refreshTimeFormat()
        refreshClockFormat()
        refreshFormatRowsEnabled()
        intArrayOf(
            R.id.ll_setting_notify, R.id.ll_setting_lock_sys, R.id.ll_setting_lock_theme,
            R.id.rl_setting_sys_0, R.id.rl_setting_sys_1, R.id.rl_setting_sys_2, R.id.rl_setting_sys_3,
            R.id.rl_setting_sys_4, R.id.rl_setting_sys_5,
            R.id.tv_unlock_l2r, R.id.tv_unlock_b2t, R.id.tv_text_vertical, R.id.tv_text_horizontal,
            R.id.ll_text_color,
            R.id.tv_time_format_digital, R.id.tv_time_format_hanzi,
            R.id.tv_clock_year_ganzhi, R.id.tv_clock_year_ad,
            R.id.tv_clock_day_ganzhi, R.id.tv_clock_day_lunar, R.id.tv_clock_day_gregorian,
            R.id.tv_clock_hour_number, R.id.tv_clock_hour_shichen
        ).forEach { findViewById<View>(it).setOnClickListener(this) }
        listOf(switchLock, switchTime)
            .forEach { it.setOnCheckedChangeListener(this) }
    }

    override fun onCheckedChanged(button: CompoundButton, checked: Boolean) {
        when (button.id) {
            R.id.sc_switch_lock_screen -> {
                val message = if (checked) {
                    "请确保相关权限都已授予"
                } else "确定要关闭锁屏吗？"
                LockScreenTipDialog.create(message, false).apply {
                    onConfirm = {
                        LockScreenSettings.setScreenLockOn(checked)
                        if (checked) KeepAlarm.start(this@LockScreenSettingActivity)
                        refreshWidgets()
                        if (checked) {
                            refreshLockStatus()
                            showTip("由于不同手机不同系统版本限制，锁屏运行可能有差异，请知悉。", "resultTip", false)
                        } else {
                            ToastUtils.show(this@LockScreenSettingActivity, "关闭锁屏成功。等待片刻方能生效。")
                            refreshLockStatus()
                        }
                    }
                    onReject = {
                        button.setOnCheckedChangeListener(null)
                        button.isChecked = !checked
                        button.setOnCheckedChangeListener(this@LockScreenSettingActivity)
                    }
                }.show(supportFragmentManager, if (checked) "open" else "close")
            }
            R.id.sc_switch_show_time -> {
                LockScreenSettings.setShowTime(checked)
                findViewById<View>(R.id.ll_time_format).visibility = if (checked) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.ll_text_color -> LockScreenColorDialog.show(this, "选择锁屏文字颜色", LockScreenSettings.textColor(), false) { color ->
                LockScreenSettings.setTextColor(color)
                textColorEntry.setBackgroundColor(Color.parseColor(LockScreenSettings.textColor()))
            }
            R.id.tv_clock_year_ganzhi -> {
                LockScreenSettings.setClockYearGanZhi(true)
                refreshClockFormat()
            }
            R.id.tv_clock_year_ad -> {
                LockScreenSettings.setClockYearGanZhi(false)
                refreshClockFormat()
            }
            R.id.tv_clock_day_ganzhi -> {
                LockScreenSettings.setClockDayMode(0)
                refreshClockFormat()
            }
            R.id.tv_clock_day_lunar -> {
                LockScreenSettings.setClockDayMode(1)
                refreshClockFormat()
            }
            R.id.tv_clock_day_gregorian -> {
                LockScreenSettings.setClockDayMode(2)
                refreshClockFormat()
            }
            R.id.tv_clock_hour_number -> {
                LockScreenSettings.setClockHourMode(0)
                refreshClockFormat()
            }
            R.id.tv_clock_hour_shichen -> {
                LockScreenSettings.setClockHourMode(1)
                refreshClockFormat()
            }
            R.id.ll_setting_notify -> showTip(
                "诗笺锁屏目前处于试验阶段。由于系统限制，此功能不能保证锁屏效果常在。锁屏的前提必须通过锁屏权限，该权限需要手动打开。诗文App不会获取用户隐私，也不会有强制向用户索取的恶意行径，诗文App是完全绿色安全的。开发者不保证锁屏功能是否会继续功能维护，也不能保证该功能是否能够完善。应用升级后需重新开关总开关。", "notify", false
            )
            R.id.ll_setting_lock_sys -> toggleSection(R.id.ll_setting_sys)
            R.id.ll_setting_lock_theme -> toggleSection(R.id.ll_setting_theme)
            R.id.rl_setting_sys_0 -> showTip("添加桌面小部件的的方法：\n长按桌面 —> 添加工具 —> 选择诗文小部件 —> 拖拽放置于桌面", "添加小部件", false)
            R.id.rl_setting_sys_1 -> openPermissionSettings()
            R.id.rl_setting_sys_2 -> if (!openAutoStartSettings()) {
                ToastUtils.show(this, "打开自启动设置失败，请根据您的机型手动设置。")
            }
            R.id.rl_setting_sys_3 -> try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                ToastUtils.show(this, "当前系统未提供省电计划白名单入口")
            }
            R.id.rl_setting_sys_4 -> openNotificationSetting()
            R.id.rl_setting_sys_5 -> openOverlaySetting()
            R.id.tv_unlock_l2r -> if (!unlockL2R.isActivated) {
                LockScreenSettings.setOrientationL2R(true)
                setActivationL2R(true)
            }
            R.id.tv_unlock_b2t -> if (!unlockB2T.isActivated) {
                LockScreenSettings.setOrientationL2R(false)
                setActivationL2R(false)
            }
            R.id.tv_text_vertical -> if (!textVertical.isActivated) {
                LockScreenSettings.setTextVertical(true)
                setActivationVertical(true)
            }
            R.id.tv_text_horizontal -> if (!textHorizontal.isActivated) {
                LockScreenSettings.setTextVertical(false)
                setActivationVertical(false)
            }
            R.id.tv_time_format_digital -> if (!formatDigital.isActivated) {
                LockScreenSettings.setTimeDigital(true)
                refreshTimeFormat()
                refreshFormatRowsEnabled()
            }
            R.id.tv_time_format_hanzi -> if (!formatHanzi.isActivated) {
                LockScreenSettings.setTimeDigital(false)
                refreshTimeFormat()
                refreshFormatRowsEnabled()
            }
        }
    }

    private fun toggleSection(id: Int) {
        val section = findViewById<View>(id)
        section.visibility = if (section.visibility == View.GONE) View.VISIBLE else View.GONE
    }

    private fun openApplicationDetails() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            data = Uri.fromParts("package", packageName, null)
        })
    }

    private fun openPermissionSettings() {
        AppLog.d("openAppPermissionEdit", "MANUFACTURER ${Build.MANUFACTURER}")
        if (Build.MANUFACTURER == "Xiaomi") {
            try {
                startActivity(Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    component = ComponentName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                    putExtra("extra_pkgname", packageName)
                })
            } catch (e: Exception) {
                e.printStackTrace()
                try {
                    startActivity(Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                        component = ComponentName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                        putExtra("extra_pkgname", packageName)
                    })
                } catch (fallback: Exception) {
                    fallback.printStackTrace()
                    openApplicationDetails()
                }
            }
            return
        }
        if (Build.MANUFACTURER == "Meizu") {
            try {
                startActivity(Intent("com.meizu.safe.security.SHOW_APPSEC").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    putExtra("packageName", packageName)
                })
            } catch (e: Exception) { e.printStackTrace() }
            return
        }
        val component = when (Build.MANUFACTURER) {
            "Huawei" -> ComponentName("com.huawei.systemmanager", "com.huawei.permissionmanager.ui.MainActivity")
            "Sony" -> ComponentName("com.sonymobile.cta", "com.sonymobile.cta.SomcCTAMainActivity")
            "OPPO" -> ComponentName("com.color.safecenter", "com.color.safecenter.permission.PermissionManagerActivity")
            "LG" -> ComponentName("com.android.settings", "com.android.settings.Settings\$AccessLockSummaryActivity")
            "Letv" -> ComponentName("com.letv.android.letvsafe", "com.letv.android.letvsafe.PermissionAndApps")
            else -> { openApplicationDetails(); return }
        }
        try {
            startActivity(Intent().apply {
                if (Build.MANUFACTURER == "LG") action = Intent.ACTION_MAIN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra("packageName", packageName)
                this.component = component
            })
        } catch (e: Exception) {
            e.printStackTrace()
            openApplicationDetails()
        }
    }

    private fun openAutoStartSettings(): Boolean = try {
        val intent = Intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.component = when (Build.MANUFACTURER) {
            "Xiaomi" -> ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
            "Letv" -> { intent.action = "com.letv.android.permissionautoboot"; null }
            "samsung" -> ComponentName("com.samsung.android.sm_cn", "com.samsung.android.sm.ui.ram.AutoRunActivity")
            "HUAWEI" -> ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")
            "vivo" -> ComponentName.unflattenFromString("com.iqoo.secure/.safeguard.PurviewTabActivity")
            "Meizu" -> ComponentName.unflattenFromString("com.meizu.safe/.permission.PermissionMainActivity")
            "OPPO" -> ComponentName.unflattenFromString("com.oppo.safe/.permission.startup.StartupAppListActivity")
            "ulong" -> ComponentName("com.yulong.android.coolsafe", ".ui.activity.autorun.AutoRunListActivity")
            else -> null
        }
        startActivity(intent)
        true
    } catch (_: Exception) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
        false
    }

    override fun onResume() {
        super.onResume()
        AppLog.d(TAG, "onResume activityCount ${ActivityStack.createdCount}")
        refreshPermissionState()
    }

    /** 只刷新状态，不主动申请任何权限（权限入口由用户手动点击）。 */
    private fun refreshPermissionState() {
        val notifyOk = LockScreenNotifier.canNotify(this)
        findViewById<TextView>(R.id.btn_go_4).text = if (notifyOk) "已开启" else "去开启"
        val overlayOk = LockScreenTrigger.canDrawOverlay(this)
        findViewById<TextView>(R.id.btn_go_5).text = if (overlayOk) "已开启" else "去开启"
    }

    /** 跳系统通知设置页（全屏通知拉起锁屏需要）。 */
    private fun openNotificationSetting() {
        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        } catch (ignored: Throwable) {
            openAppDetailSetting()
        }
    }

    /** 跳「显示在其他应用上层」授权页。 */
    private fun openOverlaySetting() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (ignored: Throwable) {
            openAppDetailSetting()
        }
    }

    private fun openAppDetailSetting() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (e: ActivityNotFoundException) {
            ToastUtils.show(this, "请在系统设置中手动开启本应用的权限")
        }
    }

    companion object {
        private const val TAG = "LockScreenSettingActivity"

        /** v260：字号滑块区间（x 单位）。 */
        private const val SIZE_MIN = 20
        private const val SIZE_MAX = 90

        @JvmStatic fun start(context: Context) {
            context.startActivity(Intent(context, LockScreenSettingActivity::class.java))
        }
    }
}
