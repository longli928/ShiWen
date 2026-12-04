package app.errang.com.poems.gateway

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * v65ba：开屏日期改「月+日」，公历或农历可配置（SP gw_splash: date = solar/lunar，默认 lunar）。
 * 农历直接用系统自带 android.icu.util.ChineseCalendar（API 24+，反射调用，权威无自研表）；
 * 低版本或反射失败回退公历。SplashActivity.x() 已重定向到 text()。
 * 反射目标为系统框架类（android.icu），成员名未混淆。
 *
 * 注入点：app/errang/com/poems/main/activity/SplashActivity.smali（invoke-static text）。
 */
object SplashDate {
    private const val SP_NAME = "gw_splash"
    private const val KEY_DATE = "date"
    private val MONTHS = arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")

    /** 开屏日期文案：公历「11月5日」/ 农历「冬月初六」（闰月加「闰」前缀）。 */
    @JvmStatic
    fun text(context: Context): String {
        val now = GregorianCalendar()
        val mode = dateMode(context)
        if ("solar" == mode) return solarText(now)
        val lunar = lunarText(now)
        return lunar ?: solarText(now)
    }

    @JvmStatic
    fun dateMode(context: Context): String {
        val sp: SharedPreferences = context.applicationContext.getSharedPreferences(SP_NAME, 0)
        return sp.getString(KEY_DATE, "lunar") ?: "lunar"
    }

    private fun solarText(now: Calendar): String {
        // v65bd：公历日期用中文数字（十一月五日），与农历风格一致。
        return cn(now.get(Calendar.MONTH) + 1) + "月" + cn(now.get(Calendar.DAY_OF_MONTH)) + "日"
    }

    /** 1~31 转中文数字（十/十二/二十一/三十）。 */
    private fun cn(n: Int): String {
        val digits = arrayOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九")
        if (n <= 0 || n > 31) return n.toString()
        if (n < 10) return digits[n]
        val tens = n / 10
        val ones = n % 10
        val head = if (tens == 1) "十" else digits[tens] + "十"
        return if (ones == 0) head else head + digits[ones]
    }

    /** 反射 android.icu.util.ChineseCalendar；不可用时返回 null（调用方回退公历）。 */
    @JvmStatic
    fun lunarText(now: Calendar): String? {
        if (Build.VERSION.SDK_INT < 24) return null
        return try {
            val cls = Class.forName("android.icu.util.ChineseCalendar")
            val calendar = cls.getDeclaredConstructor().newInstance()
            cls.getMethod("setTimeInMillis", Long::class.javaPrimitiveType)
                .invoke(calendar, now.timeInMillis)
            val get = cls.getMethod("get", Int::class.javaPrimitiveType)
            val month = (get.invoke(calendar, Calendar.MONTH) as Int).toInt()
            val day = (get.invoke(calendar, Calendar.DAY_OF_MONTH) as Int).toInt()
            var isLeap = 0
            try {
                val leapField = cls.getField("IS_LEAP_MONTH")
                isLeap = (get.invoke(calendar, leapField.getInt(null)) as Int).toInt()
            } catch (ignored: Throwable) {
                // 无闰月字段时按非闰月处理。
            }
            if (month < 0 || month > 11 || day < 1 || day > 30) return null
            (if (isLeap == 1) "闰" else "") + MONTHS[month] + "月" + dayText(day)
        } catch (t: Throwable) {
            null
        }
    }

    private fun dayText(day: Int): String {
        val digits = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
        if (day == 10) return "初十"
        if (day == 20) return "二十"
        if (day == 30) return "三十"
        if (day < 10) return "初" + digits[day - 1]
        if (day < 20) return "十" + digits[day - 11]
        return "廿" + digits[day - 21]
    }
}
