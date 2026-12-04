package app.errang.com.poems.main.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect

@Composable
internal fun HomeHeaderScenery(night: Boolean, modifier: Modifier = Modifier) {
    Spacer(modifier.drawWithCache {
        val left = size.width / 2f
        val h = size.height
        if (left <= 0f || h <= 0f) return@drawWithCache onDrawBehind {}
        fun x(f: Float) = left + f * left
        val unit = minOf(h, left * .46f)
        val sky = if (night) Color(0xFF1B2B45) else Color(0xFFE3EFEB)
        val backdrop = Brush.horizontalGradient(0f to sky.copy(alpha = 0f), .37f to sky, 1f to sky,
            startX = left, endX = size.width)
        val back = Path()
        val front = Path()
        val details = Path()
        if (night) {
            // 云边用平滑曲线，和日景的折线山脊区分。
            back.apply {
                moveTo(x(.08f), h); quadraticBezierTo(x(.17f), h * .84f, x(.25f), h * .91f)
                cubicTo(x(.28f), h * .69f, x(.35f), h * .64f, x(.40f), h * .76f)
                cubicTo(x(.44f), h * .64f, x(.52f), h * .69f, x(.55f), h * .84f)
                cubicTo(x(.62f), h * .76f, x(.69f), h * .84f, x(.73f), h)
                close()
            }
            front.apply {
                moveTo(x(.50f), h); quadraticBezierTo(x(.57f), h * .86f, x(.65f), h * .91f)
                cubicTo(x(.68f), h * .72f, x(.74f), h * .64f, x(.79f), h * .73f)
                cubicTo(x(.84f), h * .45f, x(.93f), h * .44f, x(.96f), h * .64f)
                quadraticBezierTo(x(.99f), h * .60f, x(1f), h * .62f); lineTo(x(1f), h); close()
            }
            fun star(fx: Float, fy: Float, fraction: Float) {
                val cx = x(fx); val cy = h * fy; val r = unit * fraction
                details.apply {
                    moveTo(cx, cy - r); lineTo(cx + r * .32f, cy - r * .25f); lineTo(cx + r, cy)
                    lineTo(cx + r * .32f, cy + r * .25f); lineTo(cx, cy + r)
                    lineTo(cx - r * .32f, cy + r * .25f); lineTo(cx - r, cy)
                    lineTo(cx - r * .32f, cy - r * .25f); close()
                }
            }
            star(.20f, .48f, .023f); star(.31f, .21f, .039f); star(.42f, .44f, .023f)
            star(.49f, .16f, .021f); star(.58f, .35f, .045f); star(.66f, .12f, .021f)
            star(.85f, .22f, .036f); star(.94f, .35f, .021f)
            val cx = x(.748f); val cy = h * .34f; val r = unit * .205f
            val moon = Path().apply {
                moveTo(cx + r * .38f, cy - r * .96f)
                cubicTo(cx - r * .49f, cy - r * 1.11f, cx - r * 1.07f, cy - r * .38f, cx - r * .90f, cy + r * .35f)
                cubicTo(cx - r * .68f, cy + r * 1.12f, cx + r * .46f, cy + r * 1.14f, cx + r * .88f, cy + r * .38f)
                cubicTo(cx + r * .15f, cy + r * .57f, cx - r * .33f, cy - r * .46f, cx + r * .38f, cy - r * .96f)
                close()
            }
            onDrawBehind {
                clipRect(left = left) {
                    drawRect(backdrop); drawPath(details, Color(0xFFE0E9F3)); drawPath(moon, Color(0xFFFFDF9C))
                    drawPath(back, Color(0xFF30435D)); drawPath(front, Color(0xFF485D75))
                }
            }
        } else {
            back.apply {
                moveTo(left, h); lineTo(x(.14f), h * .80f); lineTo(x(.25f), h * .53f)
                lineTo(x(.32f), h * .68f); lineTo(x(.44f), h * .43f); lineTo(x(.58f), h * .72f)
                lineTo(x(.73f), h * .32f); lineTo(x(.80f), h * .48f); lineTo(x(.85f), h * .40f)
                lineTo(x(1f), h * .71f); lineTo(x(1f), h); close()
            }
            front.apply {
                moveTo(x(.15f), h); lineTo(x(.33f), h * .75f); lineTo(x(.43f), h * .84f)
                lineTo(x(.57f), h * .54f); lineTo(x(.63f), h * .67f); lineTo(x(.70f), h * .59f)
                lineTo(x(.79f), h * .77f); lineTo(x(.91f), h * .50f); lineTo(x(1f), h * .59f)
                lineTo(x(1f), h); close()
            }
            val foothill = Path().apply {
                moveTo(x(.48f), h); quadraticBezierTo(x(.61f), h * .82f, x(.69f), h * .87f)
                quadraticBezierTo(x(.78f), h * .92f, x(.86f), h * .79f)
                quadraticBezierTo(x(.94f), h * .67f, x(1f), h * .73f); lineTo(x(1f), h); close()
            }
            fun bird(fx: Float, fy: Float, scale: Float) {
                val cx = x(fx); val cy = h * fy; val r = unit * scale
                details.apply {
                    moveTo(cx - r, cy - r * .23f)
                    quadraticBezierTo(cx - r * .50f, cy - r * .52f, cx, cy)
                    quadraticBezierTo(cx + r * .43f, cy - r * .66f, cx + r, cy - r * .57f)
                    quadraticBezierTo(cx + r * .37f, cy - r * .30f, cx + r * .03f, cy + r * .26f)
                    quadraticBezierTo(cx - r * .43f, cy - r * .13f, cx - r, cy - r * .23f); close()
                }
            }
            bird(.34f, .31f, .12f); bird(.45f, .19f, .088f); bird(.54f, .30f, .065f)
            onDrawBehind {
                clipRect(left = left) {
                    drawRect(backdrop); drawPath(back, Color(0xFFC4D8CC)); drawPath(front, Color(0xFF94B2A5))
                    drawPath(foothill, Color(0xFF73998C)); drawPath(details, Color(0xFF476863))
                }
            }
        }
    })
}
