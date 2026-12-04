package app.errang.com.poems.screenlocker.lunar

import java.util.Calendar

/**
 * 干支（v259 新增，锁屏汉字时钟使用）。
 *
 * - **年柱**：以「立春」为界（传统八字口径），公式 `(year - 4) mod 60`；
 * - **月柱**：按 12 个「节」（小寒/立春/惊蛰…）划分月建，月干用「五虎遁」
 *   （甲己之年丙作首、乙庚之岁戊为头…）从寅月顺推；
 * - **日柱**：儒略日 `JDN` 取 `(JDN + 49) mod 60`（以 2000-01-01 为戊午日校准）。
 *
 * 节气日复用 [LunarCalendar.termDay] 的寿星公式，个别年份有 ±1 天误差，
 * 对锁屏展示无影响；如需精确可换天文算法。
 */
object GanZhi {

    private val STEMS = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val BRANCHES = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

    /** 12 个「节」在 TERM_NAMES 中的下标（小寒、立春、惊蛰…大雪）。 */
    private val JIE_INDEX = intArrayOf(0, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22)

    private fun mod(value: Int, base: Int): Int = ((value % base) + base) % base

    /** 儒略日（公历 y-m-d，正午口径）。 */
    private fun jdn(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun todayJdn(cal: Calendar): Int = jdn(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )

    /** 某年某个「节」的儒略日；公式缺年份时回退到当月 6 日。 */
    private fun jieJdn(year: Int, index: Int): Int {
        val month = index / 2 + 1
        val day = LunarCalendar.termDay(year, index)
        return jdn(year, month, if (day in 1..31) day else 6)
    }

    /** 立春为界的干支年（例：2026-11-28 → 丙午）。 */
    fun yearGanZhi(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val gzYear = if (todayJdn(cal) >= jieJdn(year, 2)) year else year - 1
        val idx = mod(gzYear - 4, 60)
        return STEMS[idx % 10] + BRANCHES[idx % 12]
    }

    /** 日柱（例：丙午）。 */
    fun dayGanZhi(cal: Calendar): String {
        val idx = mod(todayJdn(cal) + 49, 60)
        return STEMS[idx % 10] + BRANCHES[idx % 12]
    }

    /** 月柱（例：乙亥），按节气月建 + 五虎遁。 */
    fun monthGanZhi(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val today = todayJdn(cal)
        val gzYear = if (today >= jieJdn(year, 2)) year else year - 1
        // 五虎遁：寅月天干 = 年干 * 2 + 2
        val yinStem = mod(mod(gzYear - 4, 10) * 2 + 2, 10)
        var branch = 1
        var best = Int.MIN_VALUE
        for (yy in intArrayOf(year - 1, year, year + 1)) {
            for (index in JIE_INDEX) {
                val j = jieJdn(yy, index)
                if (j <= today && j > best) {
                    best = j
                    branch = mod(index / 2 + 1, 12)
                }
            }
        }
        val offset = mod(branch - 2, 12)
        return STEMS[mod(yinStem + offset, 10)] + BRANCHES[branch]
    }
}
