package app.errang.com.poems.poems.ui

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.PopupWindow
import androidx.fragment.app.Fragment
import com.ShiWen.R
import app.errang.com.poems.data.db.AssetsDatabaseHelper
import app.zengpu.com.utilskit.widget.textView.SelectableTextView
import app.zengpu.com.utilskit.utils.AppLog
import java.io.IOException

/**
 * 诗文页 Fragment 基类（jadx 蓝本：app/errang/com/poems/main/c/a.java）。
 *
 * 负责：布局懒加载、选词菜单（翻译）、ghydict.db / pon.db 的打开与关闭、
 * 以及「翻译」结果弹窗（dialog_hanzi_fanyi，右上角浮层）。
 */
abstract class BasePoemFragment : Fragment(), SelectableTextView.MenuCallback {

    /** 字典库（ghydict.db），原字段 a。 */
    protected var dictDb: AssetsDatabaseHelper? = null

    /** 诗文映射库（pon.db），原字段 b。 */
    protected var ponDb: AssetsDatabaseHelper? = null

    /** 原字段 c / d，供子类按原逻辑使用。 */
    protected var pageType: Int = 1
    protected var canShow: Boolean = true

    /** 原 a()：布局资源 id。 */
    protected abstract fun layoutId(): Int

    /** 原 b()：视图初始化。 */
    protected abstract fun initView()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(layoutId(), null)
        setHasOptionsMenu(true)
        return view
    }

    /** 原 a(String,View)：翻译结果浮层。 */
    protected fun showTranslatePopup(str: String, anchor: View) {
        val activity = activity ?: return
        val content = activity.layoutInflater.inflate(R.layout.dialog_hanzi_fanyi, null, false)
        content.isFocusable = true
        content.isFocusableInTouchMode = true
        val textView = content.findViewById<SelectableTextView>(R.id.tv_content)
        textView.setText(str)
        if (str == "没有结果") {
            textView.setTextJustify(false)
            textView.gravity = 17
        }
        val windowManager = activity.getSystemService(ContextWindowService) as WindowManager
        val width = windowManager.defaultDisplay.width
        val height = windowManager.defaultDisplay.height
        val margin = popupMargin()
        val popup = PopupWindow(content, width * 3 / 4, height - margin * 4, true)
        popup.isFocusable = true
        popup.isOutsideTouchable = false
        popup.setBackgroundDrawable(ColorDrawable(0))
        popup.animationStyle = R.style.PopWindowAnimationFadeRightIn
        popup.showAtLocation(anchor, android.view.Gravity.TOP or android.view.Gravity.LEFT, 10, margin * 2)
    }

    /** 原 a(ActionMenu)：追加「翻译」菜单项。 */
    override fun onActionMenu(menu: SelectableTextView.ActionMenu): Boolean {
        menu.setActionMenuBgColor(-1157627904)
        menu.setActionList(arrayListOf("翻译"))
        return false
    }

    /** 原 b(String,String)：菜单项点击，默认无动作。 */
    override fun onAction(action: String, selected: String) = Unit

    /** 原 ai()：打开 pon.db。 */
    protected fun openPonDb(): Boolean {
        val context = activity ?: return false
        val helper = AssetsDatabaseHelper(context, "pon.db")
        ponDb = helper
        try {
            helper.prepare()
        } catch (e: IOException) {
            AppLog.d("AssetsDataBaseHelper", "Unable to create database: " + e.toString())
        }
        return try {
            helper.open()
            true
        } catch (e: android.database.SQLException) {
            AppLog.d("AssetsDataBaseHelper", "Unable to open database: " + e.toString())
            false
        }
    }

    /** 原 aj() / ak()：关闭字典库与 pon 库。 */
    protected fun closeDbs() {
        dictDb?.close()
        dictDb = null
        ponDb?.close()
        ponDb = null
    }

    /** 原 al()：浮层边距（原 dimen x180，v284 改为 xN×0.4549dp 直接换算）。 */
    protected fun popupMargin(): Int =
        (180 * 0.4549f * resources.displayMetrics.density).toInt()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        initView()
    }

    /** 原 e()：打开 ghydict.db。 */
    protected fun openDictDb(): Boolean {
        val context = activity ?: return false
        val helper = AssetsDatabaseHelper(context, "ghydict.db")
        dictDb = helper
        try {
            helper.prepare()
        } catch (e: IOException) {
            AppLog.d("AssetsDataBaseHelper", "Unable to create database: " + e.toString())
        }
        return try {
            helper.open()
            true
        } catch (e: android.database.SQLException) {
            AppLog.d("AssetsDataBaseHelper", "Unable to open database: " + e.toString())
            false
        }
    }

    companion object {
        private const val ContextWindowService = "window"
    }
}
