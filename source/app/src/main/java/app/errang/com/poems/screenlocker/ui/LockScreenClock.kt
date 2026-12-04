package app.errang.com.poems.screenlocker.ui

import app.errang.com.poems.screenlocker.lunar.GanZhi
import app.errang.com.poems.screenlocker.lunar.LunarCalendar
import java.util.Calendar
import java.util.Locale

/**
 * 锁屏时钟文案（从 `widget/MyTextClock.kt` 抽出的纯函数，Compose 直接复用）。
 *
 * 文案规则与基准包逐字一致：
 * - 汉字模式：`农历日    星期X    时辰`；数字模式：`M月D日  星期X  HH时MM分`。
 * - v255 新增：汉字模式的第一段优先取「节日 > 节气 > 真农历日」，
 *   农历取不到（API < 24）时回退原来的公历汉字日（`dayName`），保证旧机型观感不变。
 * - 时辰表、`十日/二十日/三十日/初日` 等写法原样保留。
 */
object LockScreenClock {

    private val DIGITS = arrayOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九")

    /** 含「零」的汉字数字表（v260 数字时/公元年用）。 */
    private val CN_DIGITS = arrayOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九")

    /** 原 MyTextClock.initMaps 的时辰表（24 项，逐字保留）。 */
    private val SHICHEN = arrayOf(
        "子时正 子夜", "丑时初 鸡鸣", "丑时正 鸡鸣", "寅时初 黎明", "寅时正 黎明",
        "卯时初 日出", "卯时正 日出", "辰时初 早食", "辰时正 早食", "巳时初 隅中",
        "巳时正 隅中", "午时初 日中", "午时正 日中", "未时初 日昳", "未时正 日昳",
        "申时初 晡时", "申时正 晡时", "酉时初 日落", "酉时正 日落", "戌时初 黄昏",
        "戌时正 黄昏", "亥时初 人定", "亥时正 人定", "子时初 子夜", "子时正 子夜"
    )

    /** 原 dayName：`初日 / 一日…九日 / 十日 / 十一日… / 二十日 / 三十日`。 */
    fun dayName(day: Int): String {
        if (day == 10) return "十日"
        if (day == 20) return "二十日"
        if (day == 30) return "三十日"
        if (day == 1) return "初日"
        val sb = StringBuilder()
        if (day < 10) {
            sb.append(DIGITS[day])
        } else {
            val tens = day / 10
            val rest = day % 10
            if (tens != 1) sb.append(DIGITS[tens])
            sb.append("十").append(DIGITS[rest])
        }
        sb.append("日")
        return sb.toString()
    }

    fun weekdayName(dayOfWeek: Int): String = LunarCalendar.weekdayName(dayOfWeek)

    /** 数字模式文案（原 `currentDay()` 的 digital 分支，spilt=false）。 */
    fun digitalText(now: Calendar): String {
        val month = now.get(Calendar.MONTH) + 1
        val day = now.get(Calendar.DAY_OF_MONTH)
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val minute = now.get(Calendar.MINUTE)
        val hh = (if (hour < 10) "0" else "") + hour
        val mm = (if (minute < 10) "0" else "") + minute
        return "${month}月${day}日  ${weekdayName(now.get(Calendar.DAY_OF_WEEK))}  ${hh}时${mm}分"
    }

    // ---- v259：汉字时钟改为「年月日 / 时分」两行 ----

    /** 日期格式：干支日（干支月 + 日柱）/ 农历日 / 公历日。 */
    const val DAY_GANZHI = 0
    const val DAY_LUNAR = 1
    const val DAY_GREGORIAN = 2

    /** 时刻格式：数字时（14时35分）/ 生肖时（未时正）。 */
    const val HOUR_NUMBER = 0
    const val HOUR_SHICHEN = 1

    /** 两行时钟文案；数字格式时钟只用 [dateLine]，[timeLine] 为空。 */
    data class Lines(val dateLine: String, val timeLine: String)

    /** 汉字数字（0~99）：`十一` `二十九` `三十`。 */
    fun cnNumber(n: Int): String = when {
        n <= 0 -> "零"
        n < 10 -> CN_DIGITS[n]
        n < 20 -> "十" + if (n % 10 == 0) "" else CN_DIGITS[n % 10]
        else -> CN_DIGITS[n / 10] + "十" + if (n % 10 == 0) "" else CN_DIGITS[n % 10]
    }

    /** 四位年份逐字转汉字：2026 → `二〇二六`。 */
    fun cnYear(year: Int): String = year.toString()
        .map { if (it == '0') '〇' else CN_DIGITS[it - '0'][0] }
        .joinToString("")

    /** 数字格式两行：`2026年11月28日` / `14:35`（v260）。 */
    fun digitalLines(now: Calendar): Lines {
        val dateLine = "${now.get(Calendar.YEAR)}年" +
            "${now.get(Calendar.MONTH) + 1}月${now.get(Calendar.DAY_OF_MONTH)}日"
        val timeLine = String.format(
            Locale.US,
            "%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE)
        )
        return Lines(dateLine, timeLine)
    }

    /**
     * 汉字格式两行文案：第一行「年月日」，第二行「时分」（大字号）。
     *
     * - 年：干支年（丙午年）/ 公元年（二〇二六年）；
     * - 日：干支日（乙亥月 丙午日）/ 农历日（十月 二十日，附节日或节气）/ 公历日（十一月二十八日）；
     * - 时：数字时（十一时二十九分）/ 生肖时（未时正，沿用原版时辰表）。
     */
    fun hanziLines(
        now: Calendar,
        lunar: LunarCalendar.Info?,
        yearGanZhi: Boolean,
        dayMode: Int,
        hourMode: Int
    ): Lines {
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH) + 1
        val day = now.get(Calendar.DAY_OF_MONTH)
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val minute = now.get(Calendar.MINUTE)
        val yearText = if (yearGanZhi) GanZhi.yearGanZhi(now) + "年" else cnYear(year) + "年"
        val dateLine = when (dayMode) {
            DAY_GANZHI -> "$yearText ${GanZhi.monthGanZhi(now)}月 ${GanZhi.dayGanZhi(now)}日"
            DAY_GREGORIAN -> "$yearText ${cnNumber(month)}月${cnNumber(day)}日"
            else -> {
                val base = if (lunar != null && lunar.available) {
                    "$yearText " +
                        LunarCalendar.lunarMonthName(lunar.lunarMonth, lunar.isLeapMonth) +
                        dayName(lunar.lunarDay)
                } else {
                    "$yearText ${cnNumber(month)}月${cnNumber(day)}日"
                }
                val extra = lunar?.let { it.festival.ifEmpty { it.solarTerm } }.orEmpty()
                if (extra.isEmpty()) base else "$base · $extra"
            }
        }
        val timeLine = if (hourMode == HOUR_SHICHEN) {
            SHICHEN.getOrElse(hour) { SHICHEN[0] }.substringBefore(' ')
        } else {
            cnNumber(hour) + "时" + cnNumber(minute) + "分"
        }
        return Lines(dateLine, timeLine)
    }
}
