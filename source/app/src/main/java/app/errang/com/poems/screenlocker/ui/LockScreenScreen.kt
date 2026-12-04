package app.errang.com.poems.screenlocker.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Vibrator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.errang.com.poems.poems.text.PoemFormatter
import app.errang.com.poems.screenlocker.data.Sentence
import app.errang.com.poems.screenlocker.ui.components.VerticalPoemText
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 锁屏界面配置快照（一次读取，与原版 onCreate 时机一致）。 */
@Immutable
data class LockScreenConfig(
    /** true = 竖滑解锁（原 isOrientationL2R = false）。 */
    val verticalUnlock: Boolean,
    /** true = 诗句竖排。 */
    val textVertical: Boolean,
    val textSize: TextUnit,
    val textColor: Color,
    val showTime: Boolean,
    val digitalClock: Boolean,
    /** v260：日期行字号（x 单位，20~90）。 */
    val clockDateSize: Int = 34,
    /** v260：时间行字号（x 单位，20~90）。 */
    val clockTimeSize: Int = 84
)

private val ColorCardBackground = Color(0xFF444444)
private val ColorMoreText = Color(0xFFCCCCCC)
private val ColorLogo = Color(0xFFFDFBF8)

/**
 * 锁屏主界面（Compose 版，v255；v259 起删除副页、时钟改双行可拖动）。
 *
 * 壁纸 + 时钟 + 诗句 + 解锁提示；上滑/右滑把卡片推走，同时压暗背景（dim 0.8 → 0.1）。
 */
@Composable
fun LockScreenScreen(
    config: LockScreenConfig,
    sentence: Sentence,
    clock: LockScreenClock.Lines,
    wallpaper: Bitmap?,
    fallbackColor: Color,
    tilt: Offset,
    initialPoemOffset: Offset,
    onPoemOffsetChange: (Offset) -> Unit,
    onPoemOffsetCommit: (Offset) -> Unit,
    initialClockOffset: Offset,
    onClockOffsetCommit: (Offset) -> Unit,
    onRefreshPoem: () -> Unit,
    onDim: (Float) -> Unit,
    /** 滑动完成；参数为「取消/失败」回调（安全锁验证被取消时把卡片弹回原位）。 */
    onUnlock: (onCancelled: () -> Unit) -> Unit
) {
    val dimen = rememberLockScreenDimens()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val vibrator = remember(context) {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    var factor by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var poemRect by remember { mutableStateOf(Rect.Zero) }
    var clockRect by remember { mutableStateOf(Rect.Zero) }
    // 诗句/时钟矩形只作为「是否让出触摸」的判据，用 rememberUpdatedState 传入，避免手势协程被重启
    val currentPoemRect by rememberUpdatedState(poemRect)
    val currentClockRect by rememberUpdatedState(clockRect)

    LaunchedEffect(factor) { onDim(0.8f - factor * 0.7f) }

    /** 松手后的吸附/回弹（原 settleHorizontal/settleVertical）。 */
    val settle: (Boolean) -> Unit = { complete ->
        scope.launch {
            if (complete) {
                animate(
                    initialValue = factor,
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = if (config.verticalUnlock) 500 else 1000,
                        easing = LinearEasing
                    )
                ) { value, _ -> factor = value }
                onUnlock {
                    // 系统验证被取消：卡片回弹，允许重新滑动
                    scope.launch {
                        animate(
                            initialValue = 1f,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.7f,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) { value, _ -> factor = value }
                    }
                }
            } else {
                animate(
                    initialValue = factor,
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.55f,
                        stiffness = Spring.StiffnessMedium
                    )
                ) { value, _ -> factor = value }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorCardBackground)
            .unlockGesture(
                vertical = config.verticalUnlock,
                blockRects = { listOf(currentPoemRect, currentClockRect) },
                factor = { factor },
                onFactor = { factor = it },
                onDraggingChange = { dragging = it },
                onThresholdVibrate = { vibrator?.vibrate(60L) },
                onSettle = settle
            )
    ) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()

        // 前景卡片
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (config.verticalUnlock) {
                        translationY = -factor * height
                    } else {
                        translationX = factor * width
                    }
                    alpha = 1f - factor
                }
        ) {
            WallpaperLayer(wallpaper = wallpaper, fallbackColor = fallbackColor, tilt = tilt)

            if (config.showTime) {
                ClockLayer(
                    config = config,
                    clock = clock,
                    dimen = dimen,
                    initialOffset = initialClockOffset,
                    onOffsetCommit = onClockOffsetCommit,
                    onBounds = { clockRect = it }
                )
            }

            PoemLayer(
                config = config,
                sentence = sentence,
                initialOffset = initialPoemOffset,
                onOffsetChange = onPoemOffsetChange,
                onOffsetCommit = onPoemOffsetCommit,
                onRefresh = onRefreshPoem,
                onBounds = { poemRect = it }
            )

            Text(
                text = "诗文App",
                color = ColorLogo,
                fontSize = with(density) { dimen.x(13).toSp() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = dimen.x(30), bottom = dimen.x(30))
            )

            if (dragging) {
                Text(
                    text = if (config.verticalUnlock) "上滑解锁" else "右滑解锁",
                    color = Color.White,
                    // v256：改用系统字号（sp，随系统字体大小缩放）
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = dimen.x(150))
                )
            }
        }

    }
}

/**
 * 解锁手势（挂在根容器上，子级诗句/时钟先拿到事件）。
 *
 * 复刻 `LockSlideCoverView`：位移 * 1.1、过半或快速滑即完成、否则回弹；
 * 命中诗句矩形或时钟矩形时不接管（这两块自己消费触摸，v260 修「拖时钟同时触发上滑解锁」），
 * 松手偏移 1%~4% 震动一次。
 */
private fun Modifier.unlockGesture(
    vertical: Boolean,
    blockRects: () -> List<Rect>,
    factor: () -> Float,
    onFactor: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onThresholdVibrate: () -> Unit,
    onSettle: (complete: Boolean) -> Unit
): Modifier = pointerInput(vertical) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed || blockRects().any { it.contains(down.position) }) return@awaitEachGesture
        val maxDrag = if (vertical) size.height.toFloat() else size.width.toFloat()
        if (maxDrag <= 0f) return@awaitEachGesture
        onDraggingChange(true)
        try {
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var last = down.position
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                tracker.addPosition(change.uptimeMillis, change.position)
                val delta = change.position - last
                last = change.position
                val step = if (vertical) -delta.y / maxDrag else delta.x / maxDrag
                onFactor((factor() + step * 1.1f).coerceIn(0f, 1f))
                change.consume()
            }
            val percent = abs((factor() * 100).toInt())
            if (percent in 1..4) onThresholdVibrate()
            val velocity = tracker.calculateVelocity()
            val completed = factor() >= 0.5f ||
                (vertical && velocity.y < -2500f) ||
                (!vertical && velocity.x > 3000f)
            onSettle(completed)
        } finally {
            // 手势被打断（例如组合重启）也要复位提示，避免「上滑解锁」常驻
            onDraggingChange(false)
        }
    }
}

@Composable
private fun WallpaperLayer(wallpaper: Bitmap?, fallbackColor: Color, tilt: Offset) {
    Box(modifier = Modifier.fillMaxSize().background(fallbackColor)) {
        val bitmap = wallpaper ?: return@Box
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.1f
                    scaleY = 1.1f
                    val maxX = size.width * 0.05f
                    val maxY = size.height * 0.05f
                    translationX = tilt.x.coerceIn(-maxX, maxX)
                    translationY = tilt.y.coerceIn(-maxY, maxY)
                }
        )
    }
}

@Composable
private fun PoemLayer(
    config: LockScreenConfig,
    sentence: Sentence,
    initialOffset: Offset,
    onOffsetChange: (Offset) -> Unit,
    onOffsetCommit: (Offset) -> Unit,
    onRefresh: () -> Unit,
    onBounds: (Rect) -> Unit
) {
    val content = remember(sentence.nameStr) { PoemFormatter.formatContent(sentence.nameStr, "诗") }
    var poemSize by remember { mutableStateOf(IntSize.Zero) }
    val currentOffset by rememberUpdatedState(initialOffset)
    val currentRefresh by rememberUpdatedState(onRefresh)
    val currentOnOffset by rememberUpdatedState(onOffsetChange)
    val currentOnCommit by rememberUpdatedState(onOffsetCommit)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxX = ((constraints.maxWidth - poemSize.width) / 2f).coerceAtLeast(0f)
        val maxY = ((constraints.maxHeight - poemSize.height) / 2f).coerceAtLeast(0f)
        val offset = initialOffset
        val clampedX = offset.x.coerceIn(-maxX, maxX)
        val clampedY = offset.y.coerceIn(-maxY, maxY)

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .onSizeChanged { poemSize = it }
                .offsetPx(clampedX, clampedY)
                .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                .pointerInput(config.textVertical, maxX, maxY) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = down.uptimeMillis
                        var last = down.position
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val delta = change.position - last
                            if (!dragged && delta.getDistance() > viewConfiguration.touchSlop) {
                                dragged = true
                            }
                            if (dragged) {
                                last = change.position
                                val start = currentOffset
                                val next = Offset(
                                    (start.x + delta.x).coerceIn(-maxX, maxX),
                                    (start.y + delta.y).coerceIn(-maxY, maxY)
                                )
                                currentOnOffset(next)
                                change.consume()
                            }
                            if (!change.pressed) {
                                if (dragged) {
                                    currentOnCommit(currentOffset)
                                } else if (change.uptimeMillis - downTime < 500L) {
                                    currentRefresh()
                                }
                                break
                            }
                        }
                    }
                }
        ) {
            if (config.textVertical) {
                VerticalPoemText(
                    text = content,
                    fontSize = config.textSize,
                    color = config.textColor,
                    modifier = Modifier.padding(end = 18.dp),
                    charSpacing = 8.dp,
                    lineSpacing = 15.dp
                )
            } else {
                Text(
                    text = content,
                    color = config.textColor,
                    fontSize = config.textSize,
                    textAlign = TextAlign.Center,
                    lineHeight = (config.textSize.value * 1.3f).sp
                )
            }
        }
    }
}

/**
 * 时钟（v259）：汉字格式为「年月日 / 时分」两行，整体默认居中，长按可拖动并持久化位置；
 * 数字格式保持原样（左上角单行）。
 */
@Composable
private fun ClockLayer(
    config: LockScreenConfig,
    clock: LockScreenClock.Lines,
    dimen: LockScreenDimens,
    initialOffset: Offset,
    onOffsetCommit: (Offset) -> Unit,
    onBounds: (Rect) -> Unit
) {
    val density = LocalDensity.current
    var offset by remember { mutableStateOf(initialOffset) }
    var dragging by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxX = constraints.maxWidth / 2f - with(density) { dimen.x(60).toPx() }
        val maxY = constraints.maxHeight / 2f - with(density) { dimen.x(160).toPx() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .offsetPx(offset.x, offset.y)
                .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            onOffsetCommit(offset)
                        },
                        onDragCancel = {
                            dragging = false
                            onOffsetCommit(offset)
                        }
                    ) { change, drag ->
                        change.consume()
                        offset = Offset(
                            (offset.x + drag.x).coerceIn(-maxX, maxX),
                            (offset.y + drag.y).coerceIn(-maxY, maxY)
                        )
                    }
                }
                .graphicsLayer { alpha = if (dragging) 0.85f else 1f }
        ) {
            Text(
                text = clock.dateLine,
                color = config.textColor,
                fontSize = with(density) { dimen.x(config.clockDateSize).toSp() },
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center
            )
            Text(
                text = clock.timeLine,
                color = config.textColor,
                fontSize = with(density) { dimen.x(config.clockTimeSize).toSp() },
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center,
                // v260：日期行与时间行的间距 = 一个日期行的高度
                modifier = Modifier.padding(top = dimen.x(config.clockDateSize))
            )
        }
    }
}

/** 像素级偏移（诗句/时钟拖拽位置以 px 持久化，与原版一致）。 */
private fun Modifier.offsetPx(x: Float, y: Float): Modifier =
    this.then(
        Modifier.graphicsLayer {
            translationX = x
            translationY = y
        }
    )
