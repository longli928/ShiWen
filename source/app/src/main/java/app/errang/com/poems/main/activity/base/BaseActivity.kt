package app.errang.com.poems.main.activity.base

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.cardview.widget.CardView
import app.errang.com.poems.core.setting.AppSettings
import app.errang.com.poems.data.db.AssetsDatabaseHelper
import app.zengpu.com.utilskit.utils.SystemBarHelper
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import com.devilist.customstatusbar.CustomStatusBar

/**
 * Activity 基类（jadx: main/activity/base/BaseActivity.java 全量翻译）。
 *
 * 与原版差异（决策登记）：
 * - v167 的逐项权限回调用 ActivityCompat 实现，保留原调用位置与权限列表；
 * - 混淆成员名全部语义化（见重写项目文档映射表）。
 */
open class BaseActivity : AppCompatActivity(), SelectableTextView.MenuCallback {

    /** 原 P：assets 数据库帮手（ghydict/gushiwen1/pon）。 */
    protected var dbHelper: AssetsDatabaseHelper? = null

    /** 原 Q：低版本自绘状态栏。 */
    protected var customStatusBar: CustomStatusBar? = null

    /** 原 R：是否已挂自绘状态栏。 */
    private var customBarAttached = false

    private var permissionResult: ((String, Boolean) -> Unit)? = null

    /** v167 BaseActivity.a(String[], Consumer)：已授权项立即回调，其余统一申请。 */
    protected fun requestBaselinePermissions(
        permissions: Array<String>,
        onResult: (String, Boolean) -> Unit
    ) {
        val pending = permissions.filter { permission ->
            val granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
            if (granted) onResult(permission, true)
            !granted
        }
        if (pending.isEmpty()) return
        permissionResult = onResult
        ActivityCompat.requestPermissions(this, pending.toTypedArray(), REQUEST_BASELINE_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_BASELINE_PERMISSIONS) return
        val callback = permissionResult
        permissionResult = null
        permissions.forEachIndexed { index, permission ->
            callback?.invoke(permission, grantResults.getOrNull(index) == PackageManager.PERMISSION_GRANTED)
        }
    }

    /** 原 a(View)：SDK<=19 时向 decorView 追加自绘状态栏并全屏。 */
    protected fun attachLegacyStatusBar(view: View) {
        if (Build.VERSION.SDK_INT <= 19) {
            (window.decorView as ViewGroup).addView(view)
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    /** 原 a(CardView)：低版本卡片圆角兜底。 */
    protected fun legacyCardRadius(cardView: CardView) {
        if (Build.VERSION.SDK_INT <= 19) {
            cardView.radius = 1.1f
        }
    }

    /** 原 a(CardView,int,boolean)：低版本卡片阴影兜底（按屏幕宽度放大，底栏上移）。 */
    @Suppress("DEPRECATION")
    protected fun legacyCardElevation(cardView: CardView, elevationDp: Int, bottomBar: Boolean) {
        if (Build.VERSION.SDK_INT <= 19) {
            val doubled = elevationDp.toFloat() * 2
            val scale = doubled / (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.width + 1.0f
            cardView.scaleX = scale
            cardView.scaleY = scale
            cardView.translationY = if (bottomBar) doubled * 1.1f / 2 else 0f
        }
    }

    /** 原接口回调 a(ActionMenu)：选字菜单配置（背景色 + 「翻译」项）。 */
    override fun onActionMenu(menu: SelectableTextView.ActionMenu): Boolean {
        menu.setActionMenuBgColor(-1157627904)
        menu.setActionList(listOf("翻译"))
        return false
    }

    /** 原 b(String,String)：选字菜单动作回调（子类覆写，M3 详情页翻译链）。 */
    override fun onAction(action: String, selected: String) {
        onTextAction(action, selected)
    }

    protected open fun onTextAction(action: String?, text: String?) {}

    /** 原 p()：是否使用低版本自绘状态栏（子类可关）。 */
    protected open fun useCustomStatusBar(): Boolean = true

    /** 原 r()：按系统版本翻转沉浸位（锁屏 onCreate 在 setContentView 前调用）。 */
    @Suppress("DEPRECATION")
    protected fun r() {
        val decor = window.decorView
        var visibility = decor.systemUiVisibility
        if (Build.VERSION.SDK_INT >= 14) visibility = visibility xor 2
        if (Build.VERSION.SDK_INT >= 16) visibility = visibility xor 4
        if (Build.VERSION.SDK_INT >= 18) visibility = visibility xor 4096
        decor.systemUiVisibility = visibility
    }

    /** 原 t()：打开字典库 ghydict.db。 */
    protected fun openDictDatabase(): Boolean = openAssetDatabase("ghydict.db")

    /** 原 u()：打开 gushiwen1.db。 */
    protected fun openGushiwenDatabase(): Boolean = openAssetDatabase("gushiwen1.db")

    private fun openAssetDatabase(name: String): Boolean {
        val helper = AssetsDatabaseHelper(this, name)
        dbHelper = helper
        try {
            helper.prepare()
        } catch (e: java.io.IOException) {
            app.zengpu.com.utilskit.utils.AppLog.d(
                "AssetsDataBaseHelper", "Unable to create database: " + e.toString()
            )
        }
        return try {
            helper.open()
            true
        } catch (e: android.database.SQLException) {
            app.zengpu.com.utilskit.utils.AppLog.d(
                "AssetsDataBaseHelper", "Unable to open database: " + e.toString()
            )
            false
        }
    }

    /** 原 v()：关库。 */
    protected fun closeDatabase() {
        dbHelper?.close()
    }

    /** 原 b(boolean,boolean)：状态栏装配总入口。 */
    @Suppress("DEPRECATION")
    protected fun setupStatusBar(lightBar: Boolean, allowCustomBar: Boolean) {
        customBarAttached = allowCustomBar
        if (Build.VERSION.SDK_INT > 19) {
            if (lightBar) {
                SystemBarHelper.applyImmersive(this)
            }
        } else if (allowCustomBar) {
            customStatusBar = CustomStatusBar(this, this)
            if (lightBar) {
                customStatusBar?.setLightMode()
            } else {
                customStatusBar?.setDarkMode()
            }
            attachLegacyStatusBar(customStatusBar!!)
        }
    }

    @SuppressLint("MissingSuperCall")
    override fun onCreate(savedInstanceState: Bundle?) {
        val lightBar = !AppSettings.isNightMode
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)
        // v210：取消 4s 沉浸保持（v167 已删，重写时误留）——状态栏常显，仅保持透明背景沉浸。
        setupStatusBar(lightBar, useCustomStatusBar())
    }

    override fun onDestroy() {
        if (customBarAttached) {
            customStatusBar?.detach()
        }
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onResume() {
        super.onResume()
        if (customBarAttached && customStatusBar != null) {
            customStatusBar?.reattach()
        }
    }

    companion object {
        private const val TAG = "BaseActivity"
        private const val REQUEST_BASELINE_PERMISSIONS = 4200
    }
}
