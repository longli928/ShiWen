package app.zengpu.com.utilskit.utils

import java.util.Date

/**
 * 日期工具（jadx: app/zengpu/com/utilskit/utils/b.java）。
 */
object DateUtils {

    /** 原 a(Date)：当前时间是否晚于给定时间。 */
    @JvmStatic
    fun isAfterNow(date: Date): Boolean = Date().after(date)
}
