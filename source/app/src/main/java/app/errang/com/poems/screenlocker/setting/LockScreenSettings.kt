package app.errang.com.poems.screenlocker.setting

import android.content.Context
import android.content.SharedPreferences
import android.text.TextUtils

/***
 * 锁屏偏好层（jadx 蓝本：screenlocker/e/a.java，混淆 a → LockScreenSettings）。
 *
 * SP 名 `Poems_screenLock` 不变（原位升级）；字段名/默认值逐字搬运。
 */
object LockScreenSettings {

    private const val SP_NAME = "Poems_screenLock"

    /**
     * 与 MyApplication.b() 等价：全局单例 SP 惰性打开（v198 补 init 缺失兜底，
     * 防止偏好先于 Activity.onCreate 访问）。
     */
    private val sp: SharedPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        app.errang.com.poems.app.MyApplication.context()
            .getSharedPreferences(SP_NAME, Context.MODE_MULTI_PROCESS)
    }

    private fun isHexColor(s: String?): Boolean {
        if (TextUtils.isEmpty(s)) return false
        val str = s!!
        return str.startsWith("#") && (str.length == 4 || str.length == 5 || str.length == 7 || str.length == 9)
    }

    private inline fun <V> safe(default: V, block: () -> V): V = try {
        block()
    } catch (ignored: Throwable) {
        default
    }

    /** 是否开启锁屏。 */
    fun isScreenLockOn(): Boolean = safe(false) { sp.getBoolean("key_open_screen_lock", false) }

    fun setScreenLockOn(on: Boolean) {
        sp.edit().putBoolean("key_open_screen_lock", on).commit()
    }

    /** 解锁方向是否为左→右。 */
    fun isOrientationL2R(): Boolean = safe(false) { sp.getBoolean("key_unlock_orientation_l2r", false) }

    fun setOrientationL2R(l2r: Boolean) {
        sp.edit().putBoolean("key_unlock_orientation_l2r", l2r).commit()
    }

    /** 解锁文字是否竖排。 */
    fun isTextVertical(): Boolean = safe(true) { sp.getBoolean("key_unlock_text_vertical", true) }

    fun setTextVertical(vertical: Boolean) {
        sp.edit().putBoolean("key_unlock_text_vertical", vertical).commit()
    }

    /** 诗句字号：v260 起取消 16/20/23 三档，改 20~90 无级调节。 */
    fun textSize(): Int = safe(20) { sp.getInt("key_lock_screen_text_size", 20) }.coerceIn(20, 90)

    fun setTextSize(size: Int) {
        sp.edit().putInt("key_lock_screen_text_size", size.coerceIn(20, 90)).commit()
    }

    /** 时钟日期行字号（x 单位，20~90，默认 34）。 */
    fun clockDateSize(): Int =
        safe(34) { sp.getInt("key_lock_screen_clock_date_size", 34) }.coerceIn(20, 90)

    fun setClockDateSize(size: Int) {
        sp.edit().putInt("key_lock_screen_clock_date_size", size.coerceIn(20, 90)).commit()
    }

    /** 时钟时间行字号（x 单位，20~90，默认 84）。 */
    fun clockTimeSize(): Int =
        safe(84) { sp.getInt("key_lock_screen_clock_time_size", 84) }.coerceIn(20, 90)

    fun setClockTimeSize(size: Int) {
        sp.edit().putInt("key_lock_screen_clock_time_size", size.coerceIn(20, 90)).commit()
    }

    fun textColor(): String {
        val c = safe("#ffffffff") { sp.getString("key_lock_screen_text_color", "#ffffffff") }
        return if (isHexColor(c)) c!! else "#ffffffff"
    }

    fun setTextColor(color: String) {
        if (isHexColor(color)) sp.edit().putString("key_lock_screen_text_color", color).commit()
    }

    fun underbgColor(): String {
        val c = safe("#ff4a4a4a") { sp.getString("key_lock_screen_underbg_color", "#ff4a4a4a") }
        return if (isHexColor(c)) c!! else "#ff4a4a4a"
    }

    fun setUnderbgColor(color: String) {
        if (isHexColor(color)) sp.edit().putString("key_lock_screen_underbg_color", color).commit()
    }

    fun bgColor(): String {
        val c = safe("#fffdfbf8") { sp.getString("key_lock_screen_bg_color", "#fffdfbf8") }
        return if (isHexColor(c)) c!! else "#fffdfbf8"
    }

    fun setBgColor(color: String) {
        if (isHexColor(color)) sp.edit().putString("key_lock_screen_bg_color", color).commit()
    }

    fun wallpaperType(): Int = safe(0) { sp.getInt("key_lock_screen_wallper_type", 0) }

    fun setWallpaperType(type: Int) {
        sp.edit().putInt("key_lock_screen_wallper_type", type).commit()
    }

    fun bgImagePath(): String = safe("") { sp.getString("key_lock_screen_bg_image", "") ?: "" }

    fun setBgImagePath(path: String) {
        sp.edit().putString("key_lock_screen_bg_image", path).commit()
    }

    /** 系统壁纸快照（按壁纸 id 后缀记录）。 */
    fun wallpaperLast(): String = safe("") { sp.getString("key_lock_screen_wallpaper_shake_last", "") ?: "" }

    fun setWallpaperLast(id: String) {
        sp.edit().putString("key_lock_screen_wallpaper_shake_last", id).commit()
    }

    fun bingTimestamp(): String = safe("") { sp.getString("key_lock_screen_fetch_bing_timestamp", "") ?: "" }

    fun setBingTimestamp(ts: String) {
        sp.edit().putString("key_lock_screen_fetch_bing_timestamp", ts).commit()
    }

    fun lastTrans(): FloatArray = floatArrayOf(
        safe(0f) { sp.getFloat("key_lock_screen_poem_last_trans_x", 0f) },
        safe(0f) { sp.getFloat("key_lock_screen_poem_last_trans_y", 0f) }
    )

    fun setLastTrans(x: Float, y: Float) {
        sp.edit().putFloat("key_lock_screen_poem_last_trans_x", x)
            .putFloat("key_lock_screen_poem_last_trans_y", y).commit()
    }

    fun isWallpaperShake(): Boolean = safe(false) { sp.getBoolean("key_lock_screen_wallpaper_switch_shake", false) }

    fun setWallpaperShake(shake: Boolean) {
        sp.edit().putBoolean("key_lock_screen_wallpaper_switch_shake", shake).commit()
    }

    fun isPoemShake(): Boolean = safe(false) { sp.getBoolean("key_lock_screen_poem_switch_shake", false) }

    fun setPoemShake(shake: Boolean) {
        sp.edit().putBoolean("key_lock_screen_poem_switch_shake", shake).commit()
    }

    fun isShowUnderbg(): Boolean = safe(true) { sp.getBoolean("key_lock_screen_show_underbg", true) }

    fun setShowUnderbg(show: Boolean) {
        sp.edit().putBoolean("key_lock_screen_show_underbg", show).commit()
    }

    fun isShowTime(): Boolean = safe(true) { sp.getBoolean("key_lock_screen_show_time", true) }

    fun setShowTime(show: Boolean) {
        sp.edit().putBoolean("key_lock_screen_show_time", show).commit()
    }

    fun isTimeDigital(): Boolean = safe(false) { sp.getBoolean("key_lock_screen_time_format_digital", false) }

    fun setTimeDigital(digital: Boolean) {
        sp.edit().putBoolean("key_lock_screen_time_format_digital", digital).commit()
    }

    // ---- v259 汉字时钟格式 + 位置 ----

    /** 年：true=干支年（丙午年），false=公元年（2026年）。 */
    fun isClockYearGanZhi(): Boolean =
        safe(true) { sp.getBoolean("key_lock_screen_clock_year_ganzhi", true) }

    fun setClockYearGanZhi(ganzhi: Boolean) {
        sp.edit().putBoolean("key_lock_screen_clock_year_ganzhi", ganzhi).commit()
    }

    /** 日：0=干支日，1=农历日，2=公历日。 */
    fun clockDayMode(): Int = safe(1) { sp.getInt("key_lock_screen_clock_day_mode", 1) }

    fun setClockDayMode(mode: Int) {
        sp.edit().putInt("key_lock_screen_clock_day_mode", mode).commit()
    }

    /** 时：0=数字时，1=生肖时（时辰+刻）。 */
    fun clockHourMode(): Int = safe(1) { sp.getInt("key_lock_screen_clock_hour_mode", 1) }

    fun setClockHourMode(mode: Int) {
        sp.edit().putInt("key_lock_screen_clock_hour_mode", mode).commit()
    }

    /** 时钟拖放位置（px，相对居中点）。 */
    fun clockTrans(): FloatArray = floatArrayOf(
        safe(0f) { sp.getFloat("key_lock_screen_clock_trans_x", 0f) },
        safe(0f) { sp.getFloat("key_lock_screen_clock_trans_y", 0f) }
    )

    fun setClockTrans(x: Float, y: Float) {
        sp.edit().putFloat("key_lock_screen_clock_trans_x", x)
            .putFloat("key_lock_screen_clock_trans_y", y).commit()
    }
}
