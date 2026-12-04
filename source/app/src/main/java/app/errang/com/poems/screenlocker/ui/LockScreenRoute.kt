package app.errang.com.poems.screenlocker.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import app.errang.com.poems.screenlocker.data.LockScreenBackground
import app.errang.com.poems.screenlocker.data.LockScreenPoem
import app.errang.com.poems.screenlocker.data.Sentence
import app.errang.com.poems.screenlocker.lunar.LunarCalendar
import app.errang.com.poems.screenlocker.setting.LockScreenSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.sin

/**
 * 锁屏界面数据装配层（Compose 版，v255 起）。
 *
 * 职责：读一次设置 → 拉系统壁纸 → 每日一诗 → 30s 时钟轮询 → 屏幕倾斜视差，
 * 把纯数据交给 [LockScreenScreen]。所有原始数据读取仍走既有数据层
 *（[LockScreenSettings] / [LockScreenPoem] / [LockScreenBackground]），不复制一套。
 */
@Composable
fun LockScreenRoute(
    onDim: (Float) -> Unit,
    onUnlock: (onCancelled: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    // 设置快照（与原版 onCreate 一次性读取一致）
    val config = remember {
        LockScreenConfig(
            verticalUnlock = !LockScreenSettings.isOrientationL2R(),
            textVertical = LockScreenSettings.isTextVertical(),
            textSize = LockScreenSettings.textSize().sp,
            textColor = parseColor(LockScreenSettings.textColor(), Color.White),
            showTime = LockScreenSettings.isShowTime(),
            digitalClock = LockScreenSettings.isTimeDigital(),
            clockDateSize = LockScreenSettings.clockDateSize(),
            clockTimeSize = LockScreenSettings.clockTimeSize()
        )
    }
    val fallbackColor = remember { Color(LockScreenBackground.fallbackColor()) }

    // 时钟：原版 100ms 首刷 + 30s 轮询
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        delay(100L)
        nowMillis = System.currentTimeMillis()
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val calendar = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val lunar = remember(nowMillis, config.digitalClock) {
        if (config.digitalClock) null else LunarCalendar.query(nowMillis)
    }
    val clock = remember(calendar, lunar, config.digitalClock) {
        if (config.digitalClock) {
            LockScreenClock.digitalLines(calendar)
        } else {
            LockScreenClock.hanziLines(
                now = calendar,
                lunar = lunar,
                yearGanZhi = LockScreenSettings.isClockYearGanZhi(),
                dayMode = LockScreenSettings.clockDayMode(),
                hourMode = LockScreenSettings.clockHourMode()
            )
        }
    }

    // 时钟位置（px，相对居中点，v259 起支持长按拖动）
    var clockOffset by remember {
        val saved = LockScreenSettings.clockTrans()
        mutableStateOf(Offset(saved[0], saved[1]))
    }

    // 壁纸：只读系统壁纸，失败回落底色
    var wallpaper by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) {
        wallpaper = withContext(Dispatchers.IO) { LockScreenBackground.loadSystemBitmap(context) }
    }

    // 诗句：每日一诗（当天已取过则用缓存，点击/摇一摇强制换新）
    var sentence by remember { mutableStateOf(Sentence()) }
    LaunchedEffect(Unit) {
        activity?.let { sentence = LockScreenPoem.daily(it) { fresh -> sentence = fresh } }
    }
    val refreshPoem: () -> Unit = {
        activity?.let { LockScreenPoem.refresh(it) { fresh -> sentence = fresh } }
    }

    // 诗句位置（px，原 key_lock_screen_poem_last_trans_x/y）
    var poemOffset by remember {
        val saved = LockScreenSettings.lastTrans()
        mutableStateOf(Offset(saved[0], saved[1]))
    }

    // 传感器：仅保留屏幕倾斜视差（v256 起移除摇一摇换句）
    var tilt by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val orientation = manager?.getDefaultSensor(Sensor.TYPE_ORIENTATION)
        var listener: SensorEventListener? = null
        if (manager != null && orientation != null) {
            listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    if (event.sensor.type != Sensor.TYPE_ORIENTATION || values.size < 3) return
                    tilt = Offset(
                        -2f * sin(Math.toRadians(values[2].toDouble())).toFloat(),
                        -2f * sin(Math.toRadians(values[1].toDouble())).toFloat()
                    )
                }
            }
            manager.registerListener(listener, orientation, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose {
            listener?.let { manager?.unregisterListener(it) }
        }
    }

    LockScreenScreen(
        config = config,
        sentence = sentence,
        clock = clock,
        wallpaper = wallpaper,
        fallbackColor = fallbackColor,
        tilt = tilt,
        initialPoemOffset = poemOffset,
        onPoemOffsetChange = { poemOffset = it },
        onPoemOffsetCommit = { poemOffset = it; LockScreenSettings.setLastTrans(it.x, it.y) },
        initialClockOffset = clockOffset,
        onClockOffsetCommit = {
            clockOffset = it
            LockScreenSettings.setClockTrans(it.x, it.y)
        },
        onRefreshPoem = refreshPoem,
        onDim = onDim,
        onUnlock = onUnlock
    )
}

private fun parseColor(value: String, fallback: Color): Color = try {
    Color(android.graphics.Color.parseColor(value))
} catch (ignored: Throwable) {
    fallback
}
