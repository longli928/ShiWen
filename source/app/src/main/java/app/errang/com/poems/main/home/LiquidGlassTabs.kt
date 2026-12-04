package app.errang.com.poems.main.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ShiWen.R
import kotlin.math.abs

internal fun Modifier.liquidGlassCapsule(surface: Color, water: Color, night: Boolean,
    tabCount: Int = 1, lens: Animatable<Float, AnimationVector1D>? = null): Modifier = drawWithCache {
            val light = Color.White
            val w = size.width
            val h = size.height
            val trackRadius = CornerRadius(h / 2)
            val trackBounds = Rect(0f, 0f, w, h)
            val track = Path().apply { addRoundRect(RoundRect(trackBounds, trackRadius)) }
            val lensPath = Path()
            val hairline = Stroke(1.dp.toPx())
            val trackRim = trackBounds.deflate(hairline.width / 2)
            val base = Brush.linearGradient(listOf(
                lerp(surface, water, if (night) .21f else .17f).copy(alpha = .39f),
                lerp(surface, water, if (night) .15f else .09f).copy(alpha = .16f),
                lerp(surface, water, if (night) .13f else .24f).copy(alpha = .32f)), end = Offset(w, h))
            val wave = Brush.linearGradient(listOf(Color.Transparent, water.copy(alpha = .31f),
                light.copy(alpha = if (night) .22f else .55f), Color.Transparent),
                start = Offset(w * .24f, -h), end = Offset(w * .73f, h * 2))
            val rim = Brush.verticalGradient(listOf(light.copy(alpha = if (night) .60f else .95f),
                water.copy(alpha = .26f), water.copy(alpha = .85f)), endY = h)
            val gloss = Brush.verticalGradient(listOf(light.copy(alpha = if (night) .21f else .55f),
                Color.Transparent, water.copy(alpha = .12f)), endY = h)
            val sheen = Brush.verticalGradient(listOf(light.copy(alpha = if (night) .16f else .40f),
                Color.Transparent, Color.Transparent), endY = h)
            // 单枚胶囊（FAB 展开项）用均匀描边和均匀底色，避免右下角叠出深色。
            val evenFill = lerp(surface, water, if (night) .20f else .26f).copy(alpha = if (night) .46f else .50f)
            val evenRim = Brush.linearGradient(listOf(water.copy(alpha = if (night) .34f else .52f),
                water.copy(alpha = if (night) .30f else .46f)), start = Offset(0f, 0f), end = Offset(w, h))
            val field: DrawScope.() -> Unit = {
                drawRect(base)
                drawOval(wave, Offset(-w * .16f, -h * .68f), Size(w * 1.08f, h * 1.6f))
                drawOval(water.copy(alpha = if (night) .13f else .12f),
                    Offset(w * .57f, h * .35f), Size(w * .64f, h * 1.40f))
            }
            val step = w / tabCount
            val inset = 3.dp.toPx()
            onDrawBehind {
                clipPath(track) {
                    if (lens == null) {
                        drawRect(evenFill)
                        drawOval(wave, Offset(-w * .16f, -h * .68f), Size(w * 1.08f, h * 1.6f))
                        drawRect(sheen)
                        drawLine(light.copy(alpha = if (night) .65f else .90f),
                            Offset(w * .26f, 1.dp.toPx()), Offset(w * .61f, 1.dp.toPx()), strokeWidth = hairline.width)
                    } else {
                        field()
                        val index = lens.value.coerceIn(0f, (tabCount - 1).toFloat())
                        val x = step * (index + .5f)
                        val center = Offset(if (layoutDirection == LayoutDirection.Ltr) x else w - x, h / 2)
                        val stretch = (abs(lens.velocity) * .025f).coerceAtMost(.18f)
                        val half = step * (.5f + stretch) - inset
                        val bounds = Rect((center.x - half).coerceAtLeast(inset), inset,
                            (center.x + half).coerceAtMost(w - inset), h)
                        val radius = CornerRadius(bounds.height / 2)
                        lensPath.reset()
                        lensPath.addRoundRect(RoundRect(bounds, radius))
                        // 透镜内重新采样放大的同一层水纹；文本由上层 NavigationBar 单独绘制。
                        clipPath(lensPath) {
                            scale(1.24f + stretch, 1.44f, center) { field() }
                            drawRect(gloss)
                        }
                        val lensRim = bounds.deflate(hairline.width / 2)
                        drawRoundRect(rim, lensRim.topLeft, lensRim.size, CornerRadius(lensRim.height / 2), style = hairline)
                        val glint = bounds.width * .24f
                        drawLine(light.copy(alpha = if (night) .65f else .90f),
                            Offset(center.x - glint, inset + 1.dp.toPx()), Offset(center.x + glint * .45f, inset + 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx())
                    }
                }
                // 描边沿中心线向两边扩展；内退半个线宽使最外沿正好落在 Tab 底边。
                drawRoundRect(if (lens == null) evenRim else rim, trackRim.topLeft, trackRim.size,
                    CornerRadius(trackRim.height / 2), style = hairline)
            }
}

@Composable
internal fun LiquidGlassTabs(tabs: List<String>, selected: Int, night: Boolean, onTab: (Int) -> Unit) {
    val lens = remember(tabs) { Animatable(selected.toFloat()) }
    LaunchedEffect(lens, selected) {
        lens.animateTo(selected.toFloat(), spring(dampingRatio = .94f, stiffness = 440f))
    }
    Box(Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, end = 12.dp).height(50.dp)
        .liquidGlassCapsule(MaterialTheme.colorScheme.surface, colorResource(R.color.home_glass_cyan), night, tabs.size, lens)) {
        NavigationBar(Modifier.fillMaxSize(), containerColor = Color.Transparent, tonalElevation = 0.dp,
            windowInsets = WindowInsets(0, 0, 0, 0)) {
            tabs.forEachIndexed { index, label ->
                val active = index == selected
                val interactions = remember { MutableInteractionSource() }
                val focused by interactions.collectIsFocusedAsState()
                Box(Modifier.weight(1f).fillMaxHeight().selectable(selected = active, role = Role.Tab,
                    interactionSource = interactions, indication = null, onClick = { onTab(index) }),
                    contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 16.sp, color = if (night) {
                            if (active) Color(0xFFF3F6FA) else Color(0xFFE0E8EB)
                        } else if (active) Color(0xFF21312E) else Color(0xFF34433E),
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        textDecoration = if (focused) TextDecoration.Underline else null)
                }
            }
        }
    }
}
