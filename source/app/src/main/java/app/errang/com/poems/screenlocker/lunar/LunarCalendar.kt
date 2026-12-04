package app.errang.com.poems.screenlocker.lunar

import android.os.Build
import java.util.Calendar
import java.util.Locale

/**
 * 农历 / 节气 / 节日（v255 新增，锁屏主界面使用）。
 *
 * - 农历：API 24+ 走 `android.icu.util.ChineseCalendar`（系统内置 ICU 数据，非手写表），
 *   低版本（21~23）没有 ICU，返回 [Info.available] = false，锁屏回退原公历汉字写法；
 * - 节气：通用「寿星公式」`[Y*0.2422+C]-L` 近似（适用 1900~2100，个别年份有 ±1 天误差，
 *   不影响锁屏展示，后续如需精确可换天文算法）；
 * - 节日：公历固定节日 + 农历传统节日 + 除夕（腊月最后一天）。
 */
object LunarCalendar {

    /** 一次查询结果；[available] = false 表示系统无农历能力（API < 24）。 */
    data class Info(
        val available: Boolean,
        val lunarMonth: Int,          // 1..12
        val lunarDay: Int,            // 1..30
        val isLeapMonth: Boolean,
        val dayName: String,          // 初一 / 十二 / 廿三 / 三十
        val monthDayName: String,     // 冬月初三（副页/调试用）
        val solarTerm: String,        // 当天节气，空串表示无
        val festival: String          // 当天节日，空串表示无
    ) {
        /** 锁屏第一段文案：节日 > 节气 > 农历日 > 空（调用方回退公历）。 */
        val headline: String
            get() = when {
                festival.isNotEmpty() -> festival
                solarTerm.isNotEmpty() -> solarTerm
                else -> dayName
            }
    }

    private val EMPTY = Info(false, 0, 0, false, "", "", "", "")

    private val MONTH_NAMES = arrayOf(
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月"
    )

    /** 下标 1..9 = 一..九；下标 0 占位，写作「十」。 */
    private val DIGITS = arrayOf("十", "一", "二", "三", "四", "五", "六", "七", "八", "九")

    /** 24 节气（按公历 1 月起的顺序）。 */
    private val TERM_NAMES = arrayOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分",
        "清明", "谷雨", "立夏", "小满", "芒种", "夏至",
        "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
        "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    )

    /** 20 世纪（1900~1999）寿星公式常数。 */
    private val CENTURY_20 = doubleArrayOf(
        6.11, 20.84, 4.6295, 19.4599, 6.3826, 21.4155,
        5.59, 20.888, 6.318, 21.86, 6.5, 22.2,
        7.928, 23.65, 8.35, 23.95, 8.44, 23.822,
        9.098, 24.218, 8.218, 23.08, 7.9, 22.6
    )

    /** 21 世纪（2000~2099）寿星公式常数。 */
    private val CENTURY_21 = doubleArrayOf(
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646,
        4.81, 20.1, 5.52, 21.04, 5.678, 21.37,
        7.108, 22.83, 7.5, 23.13, 7.646, 23.042,
        8.318, 23.438, 7.438, 22.36, 7.18, 21.94
    )

    /** 查询指定时刻的农历/节气/节日。内部已做异常兜底，不会抛。 */
    @JvmStatic
    fun query(timeMillis: Long = System.currentTimeMillis()): Info {
        val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val term = solarTermOf(year, month, day)
        val lunar = lunarOf(timeMillis)
        if (lunar == null) {
            return Info(
                available = false,
                lunarMonth = 0,
                lunarDay = 0,
                isLeapMonth = false,
                dayName = "",
                monthDayName = "",
                solarTerm = term,
                festival = gregorianFestival(month, day)
            )
        }
        val (lunarMonth, lunarDay, leap) = lunar
        val festival = lunarFestival(lunarMonth, lunarDay, leap, timeMillis)
            .ifEmpty { gregorianFestival(month, day) }
        return Info(
            available = true,
            lunarMonth = lunarMonth,
            lunarDay = lunarDay,
            isLeapMonth = leap,
            dayName = lunarDayName(lunarDay),
            monthDayName = (if (leap) "闰" else "") + MONTH_NAMES[lunarMonth - 1] + lunarDayName(lunarDay),
            solarTerm = term,
            festival = festival
        )
    }

    /** 农历月日：返回 (月 1..12, 日 1..30, 是否闰月)；API < 24 或异常返回 null。 */
    @Suppress("PrivateApi")
    private fun lunarOf(timeMillis: Long): Triple<Int, Int, Boolean>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        return try {
            val cc = android.icu.util.ChineseCalendar()
            cc.timeInMillis = timeMillis
            val month = cc.get(android.icu.util.ChineseCalendar.MONTH) + 1
            val day = cc.get(android.icu.util.ChineseCalendar.DAY_OF_MONTH)
            val leap = cc.get(android.icu.util.ChineseCalendar.IS_LEAP_MONTH) == 1
            if (month !in 1..12 || day !in 1..30) null else Triple(month, day, leap)
        } catch (ignored: Throwable) {
            null
        }
    }

    /** 农历日汉字：初一…初十、十一…十九、二十、廿一…廿九、三十。 */
    fun lunarDayName(day: Int): String {
        if (day !in 1..30) return ""
        return when {
            day == 10 -> "初十"
            day == 20 -> "二十"
            day == 30 -> "三十"
            day < 10 -> "初" + DIGITS[day]
            day < 20 -> "十" + DIGITS[day - 10]
            day < 30 -> "廿" + DIGITS[day - 20]
            else -> ""
        }
    }

    /** 农历月名（`十月` / `闰四月`），v259 起时钟「农历日」格式使用。 */
    fun lunarMonthName(month: Int, leap: Boolean): String {
        if (month !in 1..12) return ""
        return (if (leap) "闰" else "") + MONTH_NAMES[month - 1]
    }

    /** 对外暴露节气日（干支月柱计算用）；超范围返回 -1。 */
    fun termDay(year: Int, index: Int): Int = solarTermDay(year, index)

    /**
     * 寿星公式求节气日：`day = floor(Y*0.2422 + C) - L`，
     * Y = 年份后两位；L 在 20 世纪取 `Y/4`、21 世纪取 `(Y-1)/4`。
     */
    private fun solarTermDay(year: Int, index: Int): Int {
        val table = when (year / 100) {
            19 -> CENTURY_20
            20 -> CENTURY_21
            else -> return -1
        }
        val c = table[index]
        val y = year % 100
        val l = if (year < 2000) y / 4 else (y - 1) / 4
        return Math.floor(y * 0.2422 + c).toInt() - l
    }

    /** 当天节气名；无则空串。 */
    fun solarTermOf(year: Int, month: Int, day: Int): String {
        for (index in TERM_NAMES.indices) {
            if (index / 2 + 1 != month) continue
            if (solarTermDay(year, index) == day) return TERM_NAMES[index]
        }
        return ""
    }

    /** 公历固定节日（只保留大众熟知的几个）。 */
    private fun gregorianFestival(month: Int, day: Int): String = when {
        month == 1 && day == 1 -> "元旦"
        month == 2 && day == 14 -> "情人节"
        month == 3 && day == 8 -> "妇女节"
        month == 3 && day == 12 -> "植树节"
        month == 5 && day == 1 -> "劳动节"
        month == 5 && day == 4 -> "青年节"
        month == 6 && day == 1 -> "儿童节"
        month == 7 && day == 1 -> "建党节"
        month == 8 && day == 1 -> "建军节"
        month == 9 && day == 10 -> "教师节"
        month == 10 && day == 1 -> "国庆节"
        month == 12 && day == 25 -> "圣诞节"
        else -> ""
    }

    /** 农历传统节日 + 除夕（次日为正月初一即除夕）。 */
    private fun lunarFestival(
        month: Int,
        day: Int,
        leap: Boolean,
        timeMillis: Long
    ): String {
        if (leap) return ""
        when (month to day) {
            1 to 1 -> return "春节"
            1 to 15 -> return "元宵节"
            2 to 2 -> return "龙抬头"
            5 to 5 -> return "端午节"
            7 to 7 -> return "七夕"
            7 to 15 -> return "中元节"
            8 to 15 -> return "中秋节"
            9 to 9 -> return "重阳节"
            12 to 8 -> return "腊八节"
        }
        if (month == 12) {
            val next = lunarOf(timeMillis + 24L * 60 * 60 * 1000) ?: return ""
            if (next.first == 1 && next.second == 1) return "除夕"
        }
        return ""
    }

    /** 星期几（1=周日 … 7=周六）对应的「星期一」文案，供时钟复用。 */
    fun weekdayName(dayOfWeek: Int): String {
        val digits = arrayOf("", "一", "二", "三", "四", "五", "六")
        if (dayOfWeek !in 1..7) return ""
        return if (dayOfWeek == 1) "星期日" else "星期" + digits[dayOfWeek - 1]
    }

    /** yyyy-MM-dd（每日一诗缓存键用）。 */
    fun todayKey(timeMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
