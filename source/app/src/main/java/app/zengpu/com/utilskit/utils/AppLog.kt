package app.zengpu.com.utilskit.utils

import android.util.Log

/**
 * 全局日志开关（jadx: app/zengpu/com/utilskit/utils/d.java）。
 *
 * 原版分级：a(int) 级别门槛，d() 打 Log.d（<=2 才出），e() 打 Log.e（<=5 才出）。
 * 直译保真：MIUI 会过滤 Log.d，网关诊断仍走 GwPage Log.e。
 */
object AppLog {

    private var level = 1

    /** 原 d.a(boolean)：release 关闭调试日志（false -> 门槛抬到 6）。 */
    @JvmStatic
    fun setEnabled(debug: Boolean) {
        level = if (debug) 1 else 6
    }

    /** 原 d.a(tag,msg)。 */
    @JvmStatic
    fun d(tag: String, msg: String) {
        if (level <= 2) Log.d(tag, msg)
    }

    /** 原 d.b(tag,msg)。 */
    @JvmStatic
    fun e(tag: String, msg: String) {
        if (level <= 5) Log.e(tag, msg)
    }
}
