package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/**
 * 阅读设置「切换章节」选择器（v65ac）：两侧 = 点按左右 1/3 换章；滚动（默认）= 仅滑动换章、点按不换。
 * 状态存 SharedPreferences("Poems_read") 的 gw_tap_chapter：true=两侧、false=滚动。
 * BookDetailHorienActivity.e(I) 入口闸门 allowTapTurn 同时盖住两条点按换章路径——
 * 原生正文左右 1/3 点击监听、PageTouch 的正文框外边缘热区（PageTouch 侧另有同值双保险）。
 *
 * 绑定时机（v65ac 修正）：onActivityCreated 时 setContentView 可能未完成（本项目 v63 已踩坑入规），
 * 全部查找放 decor.post 之后执行，未找到重试，id 查不到再按控件文本兜底遍历。
 * 全链路 Log.e（tag=GwPage）便于真机定位。
 *
 * 注入点：BookDetailHorienActivity.smali e(I)（invoke-static allowTapTurn）；
 * 其余 gateway（PageTouch 双保险 / 阅读设置页 lifecycle）静态调用 enabled/wire。
 */
object EdgeTapSetting {
    private const val TAG = "GwPage"
    private const val PREFS = "Poems_read"
    private const val KEY = "gw_tap_chapter"

    /** 点按换章是否允许（true=两侧，false=滚动，默认滚动）。 */
    @JvmStatic
    fun enabled(context: Context): Boolean {
        return try {
            val sp: SharedPreferences = context.getSharedPreferences(PREFS, 0)
            sp.getBoolean(KEY, false)
        } catch (e: Throwable) {
            false
        }
    }

    private fun set(context: Context, value: Boolean) {
        try {
            context.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY, value).commit()
        } catch (ignored: Throwable) {
        }
    }

    /** lifecycle 挂接 SettingReadActivity：初始化「两侧/滚动」选中态并持久化点击。 */
    @JvmStatic
    fun wire(activity: Activity) {
        try {
            val edgeId = activity.resources.getIdentifier(
                "tv_tap_mode_edge", "id", activity.packageName
            )
            val scrollId = activity.resources.getIdentifier(
                "tv_tap_mode_scroll", "id", activity.packageName
            )
            Log.e(TAG, "tapMode wire ids edge=$edgeId scroll=$scrollId")
            bind(activity, edgeId, scrollId, 0)
        } catch (e: Throwable) {
            Log.e(TAG, "tapMode wire err: $e")
        }
    }

    /** 逐帧重试绑定（首次约下一帧，其后每 120ms，最多 6 次）。 */
    private fun bind(activity: Activity, edgeId: Int, scrollId: Int, attempt: Int) {
        if (attempt > 6 || activity.isFinishing) return
        activity.window.decorView.postDelayed({
            val edge = chip(activity, edgeId, "两侧")
            val scroll = chip(activity, scrollId, "滚动")
            if (edge == null || scroll == null) {
                Log.e(
                    TAG, "tapMode bind retry=$attempt" +
                        " edge=${edge != null} scroll=${scroll != null}"
                )
                bind(activity, edgeId, scrollId, attempt + 1)
                return@postDelayed
            }
            val tapOn = enabled(activity)
            edge.isActivated = tapOn
            scroll.isActivated = !tapOn
            Log.e(TAG, "tapMode init tapOn=$tapOn retry=$attempt")
            edge.setOnClickListener {
                if (edge.isActivated) return@setOnClickListener
                set(activity, true)
                edge.isActivated = true
                scroll.isActivated = false
                Log.e(TAG, "tapMode -> edge")
            }
            scroll.setOnClickListener {
                if (scroll.isActivated) return@setOnClickListener
                set(activity, false)
                scroll.isActivated = true
                edge.isActivated = false
                Log.e(TAG, "tapMode -> scroll")
            }
        }, if (attempt == 0) 1L else 120L)
    }

    /** 先按 id 找（ setContentView 完成后必中），再按文本遍历兜底。 */
    private fun chip(activity: Activity, id: Int, text: String): TextView? {
        if (id != 0) {
            val raw: Any? = activity.findViewById<View>(id)
            if (raw is TextView) return raw
        }
        val content = activity.findViewById<View>(android.R.id.content)
        return if (content != null) findByText(content, text) else null
    }

    private fun findByText(root: View, text: String): TextView? {
        if (root is TextView) {
            val cs = root.text
            if (text.contentEquals(cs)) return root
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findByText(root.getChildAt(i), text)
                if (found != null) return found
            }
        }
        return null
    }
}
