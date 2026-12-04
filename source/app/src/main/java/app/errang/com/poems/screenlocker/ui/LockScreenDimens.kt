package app.errang.com.poems.screenlocker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 锁屏尺寸换算（对齐原 AutoLayout 方案）。
 *
 * 原工程把 x0~x1000 等 dimen 铺在 `values-<宽>x<高>/dimens.xml` 里，
 * 实测同一份数值满足 `xN = N * 屏幕高度(px) / 1080`
 *（例：1280x720 的 `x30` = 20.0px = 30*720/1080；480x320 的 `x30` = 8.88px）。
 * Compose 侧直接按屏高换算，避免为新页面再生成几十套 dimens。
 *
 * 注意：这里刻意用 dp（而非 sp）——与原布局一致，字号不随系统字体缩放；
 * 诗句正文仍用设置里的 sp，系统大字号只影响主内容。
 */
@Immutable
class LockScreenDimens internal constructor(
    private val scale: Float,
    private val density: Float
) {
    /** 设计稿单位 → dp。 */
    fun x(value: Int): Dp = (value * scale / density).dp

    fun xf(value: Float): Dp = (value * scale / density).dp

    /** 设计稿单位 → px（绘制/阈值用）。 */
    fun xPx(value: Float): Float = value * scale
}

@Composable
fun rememberLockScreenDimens(): LockScreenDimens {
    val metrics = LocalContext.current.resources.displayMetrics
    return remember(metrics) {
        val scale = if (metrics.heightPixels > 0) metrics.heightPixels / 1080f else metrics.density
        LockScreenDimens(scale, metrics.density)
    }
}
