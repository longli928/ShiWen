package app.errang.com.poems.screenlocker.widget

import android.content.Context
import android.util.AttributeSet
import android.util.SparseArray
import androidx.appcompat.widget.AppCompatTextView
import app.zengpu.com.utilskit.utils.AppLog
import java.util.Calendar

/**
 * 锁屏时钟（jadx 蓝本：screenlocker/widget/MyTextClock.java，逐字搬运）。
 *
 * 格式：digital=false 时 `农历日 星期X 时辰`，digital=true 时 `M月D日星期X H时M分`；
 * vertical=true 每字一行；spilt 时用空格拆开。不做本地格式化改动。
 */
class MyTextClock @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatTextView(context, attrs, defStyleAttr) {

    private var digits: SparseArray<String>
    private var shichen: SparseArray<String>
    private var digital: Boolean = false
    private var vertical: Boolean = false
    private var split: Boolean = false
    private var handler: android.os.Handler = android.os.Handler()
    private var ticker: Runnable = object : Runnable {
        override fun run() {
            refresh()
            AppLog.d(TAG, "refreshTime")
            handler.postDelayed(this, 30000L)
        }
    }

    init {
        digits = SparseArray()
        shichen = SparseArray()
        initMaps()
    }

    private fun initMaps() {
        digits.put(0, "")
        digits.put(1, "一")
        digits.put(2, "二")
        digits.put(3, "三")
        digits.put(4, "四")
        digits.put(5, "五")
        digits.put(6, "六")
        digits.put(7, "七")
        digits.put(8, "八")
        digits.put(9, "九")
        shichen.put(0, "子时正 子夜")
        shichen.put(1, "丑时初 鸡鸣")
        shichen.put(2, "丑时正 鸡鸣")
        shichen.put(3, "寅时初 黎明")
        shichen.put(4, "寅时正 黎明")
        shichen.put(5, "卯时初 日出")
        shichen.put(6, "卯时正 日出")
        shichen.put(7, "辰时初 早食")
        shichen.put(8, "辰时正 早食")
        shichen.put(9, "巳时初 隅中")
        shichen.put(10, "巳时正 隅中")
        shichen.put(11, "午时初 日中")
        shichen.put(12, "午时正 日中")
        shichen.put(13, "未时初 日昳")
        shichen.put(14, "未时正 日昳")
        shichen.put(15, "申时初 晡时")
        shichen.put(16, "申时正 晡时")
        shichen.put(17, "酉时初 日落")
        shichen.put(18, "酉时正 日落")
        shichen.put(19, "戌时初 黄昏")
        shichen.put(20, "戌时正 黄昏")
        shichen.put(21, "亥时初 人定")
        shichen.put(22, "亥时正 人定")
        shichen.put(23, "子时初 子夜")
        shichen.put(24, "子时正 子夜")
    }

    private fun dayName(day: Int): String {
        if (day == 10) return "十日"
        if (day == 20) return "二十日"
        if (day == 30) return "三十日"
        if (day == 1) return "初日"
        val sb = StringBuilder()
        if (day < 10) {
            sb.append(digits[day])
        } else {
            val tens = day / 10
            val rest = day % 10
            if (tens != 1) sb.append(digits[tens])
            sb.append("十").append(digits[rest])
        }
        sb.append("日")
        return sb.toString()
    }

    private fun spread(str: String): String {
        var out = ""
        for (i in 0 until str.length) {
            out += str[i].toString() + "\n"
        }
        return out
    }

    private fun weekdayName(day: Int): String {
        if (day == 1) return "星期日"
        return "星期" + digits[day - 1]
    }

    private fun currentDay(): String {
        val calendar = Calendar.getInstance()
        val month = calendar.get(Calendar.MONTH) + 1
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val weekday = calendar.get(Calendar.DAY_OF_WEEK)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        AppLog.d("SplashActivity", "day $dayOfMonth")
        if (!digital) {
            if (vertical) {
                return spread(dayName(dayOfMonth) + " " + weekdayName(weekday) + " ") + spread(shichen[hour]!!)
            }
            if (split) {
                return dayName(dayOfMonth) + " " + weekdayName(weekday) + "\n" + shichen[hour]
            }
            return dayName(dayOfMonth) + "    " + weekdayName(weekday) + "    " + shichen[hour]
        }
        if (split) {
            return month.toString() + "月" + dayOfMonth + "日\n" + weekdayName(weekday) + "\n" +
                (if (hour < 10) "0" else "") + hour + "时" +
                (if (minute < 10) "0" else "") + minute + "分"
        }
        return month.toString() + "月" + dayOfMonth + "日  " + weekdayName(weekday) + "  " +
            (if (hour < 10) "0" else "") + hour + "时" +
            (if (minute < 10) "0" else "") + minute + "分"
    }

    private fun refresh() {
        setText(currentDay())
        invalidate()
    }

    /** 原 a()：100ms 后首次刷新并 30 秒轮询。 */
    fun startTicker() {
        handler.postDelayed(ticker, 100L)
    }

    /** 原 b()：停止刷新。 */
    fun stopTicker() {
        handler.removeCallbacks(ticker)
    }

    fun setDigital(value: Boolean) {
        digital = value
    }

    fun setSpilt(value: Boolean) {
        split = value
    }

    fun setVertical(value: Boolean) {
        vertical = value
    }

    companion object {
        private const val TAG = "MyTextClock"
    }
}
