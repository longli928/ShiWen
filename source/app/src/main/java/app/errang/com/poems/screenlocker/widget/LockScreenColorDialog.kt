package app.errang.com.poems.screenlocker.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import com.ShiWen.R
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** v167 ColorPickerView.CIRCLE + 密度10；设置页只显示亮度，壁纸页同时显示透明度。 */
object LockScreenColorDialog {
    fun show(context: Context, title: String, initial: String, alphaSlider: Boolean, onPick: (String) -> Unit) {
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val margin = resources.getDimensionPixelSize(R.dimen.default_slider_margin)
            setPadding(margin, resources.getDimensionPixelSize(R.dimen.default_slider_margin_btw_title), margin, margin)
        }
        val wheel = ColorWheel(context, Color.parseColor(initial))
        content.addView(wheel, LinearLayout.LayoutParams(-1, 0, 1f))
        val lightness = ColorSlider(context, wheel, false)
        content.addView(lightness, LinearLayout.LayoutParams(-1, context.resources.getDimensionPixelSize(R.dimen.default_slider_height)))
        val transparency = if (alphaSlider) ColorSlider(context, wheel, true).also {
            content.addView(it, LinearLayout.LayoutParams(-1, context.resources.getDimensionPixelSize(R.dimen.default_slider_height)))
        } else null
        wheel.onChange = { lightness.invalidate(); transparency?.invalidate() }
        AlertDialog.Builder(context).setTitle(title).setView(content)
            .setPositiveButton("确定") { _, _ ->
                val color = wheel.selectedColor()
                onPick(if (color == 0) "#00000000" else "#${Integer.toHexString(color)}")
            }.show()
    }

    private class Dot(val x: Float, val y: Float, val hue: Float, val saturation: Float)

    private class ColorWheel(context: Context, initial: Int) : View(context) {
        private val hsv = FloatArray(3).also { Color.colorToHSV(initial, it) }
        var lightness = hsv[2]
        var transparency = Color.alpha(initial) / 255f
        var onChange: (() -> Unit)? = null
        private val dots = ArrayList<Dot>()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val checker = Paint().apply { shader = checkerShader(8) }
        private var selected: Dot? = null
        private var dotRadius = 0f

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = MeasureSpec.getSize(widthMeasureSpec)
            val height = MeasureSpec.getSize(heightMeasureSpec)
            val size = when {
                MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED -> height
                MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED -> width
                else -> min(width, height)
            }
            setMeasuredDimension(size, size)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            val center = min(w, h) / 2f
            val maximumRadius = center - 1.5f - center / 10f
            dotRadius = maximumRadius / 9f / 2f
            dots.clear()
            for (ring in 0 until 10) {
                val radius = ring / 9f * maximumRadius
                val angle = asin((dotRadius / radius).toDouble())
                val count = max(1, (PI / angle).toInt())
                for (index in 0 until count) {
                    val theta = index * 2 * PI / count + PI / count * ((ring + 1) % 2)
                    dots.add(Dot(center + (cos(theta) * radius).toFloat(), center + (sin(theta) * radius).toFloat(),
                        (theta * 180 / PI).toFloat(), radius / maximumRadius))
                }
            }
            val targetX = hsv[1] * cos(hsv[0] * PI / 180)
            val targetY = hsv[1] * sin(hsv[0] * PI / 180)
            selected = dots.minByOrNull {
                val dx = targetX - it.saturation * cos(it.hue * PI / 180)
                val dy = targetY - it.saturation * sin(it.hue * PI / 180)
                dx * dx + dy * dy
            }
        }

        fun selectedColor(): Int {
            val dot = selected
            return Color.HSVToColor((transparency * 255).roundToInt(),
                floatArrayOf(dot?.hue ?: hsv[0], dot?.saturation ?: hsv[1], lightness))
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.style = Paint.Style.FILL
            dots.forEach {
                paint.color = Color.HSVToColor((transparency * 255).roundToInt(), floatArrayOf(it.hue, it.saturation, lightness))
                canvas.drawCircle(it.x, it.y, max(0f, dotRadius - 1.5f), paint)
            }
            selected?.let {
                canvas.drawCircle(it.x, it.y, dotRadius + 4, checker)
                paint.color = selectedColor()
                canvas.drawCircle(it.x, it.y, dotRadius + 4, paint)
                paint.color = Color.WHITE
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f
                canvas.drawCircle(it.x, it.y, dotRadius + 4, paint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE || event.action == MotionEvent.ACTION_UP) {
                parent?.requestDisallowInterceptTouchEvent(true)
                selected = dots.minByOrNull { (it.x - event.x) * (it.x - event.x) + (it.y - event.y) * (it.y - event.y) }
                invalidate()
                onChange?.invoke()
                if (event.action == MotionEvent.ACTION_UP) performClick()
            }
            return true
        }

        override fun performClick(): Boolean { super.performClick(); return true }
    }

    private class ColorSlider(context: Context, val wheel: ColorWheel, val alpha: Boolean) : View(context) {
        private val radius = resources.getDimension(R.dimen.default_slider_handler_radius)
        private val barHeight = resources.getDimension(R.dimen.default_slider_bar_height)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val checker = Paint().apply { shader = checkerShader(max(2, (barHeight / 2).toInt())) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val barWidth = width - radius * 2
            val y = height / 2f
            if (alpha) canvas.drawRect(radius, y - barHeight / 2, radius + barWidth, y + barHeight / 2, checker)
            val hsv = FloatArray(3).also { Color.colorToHSV(wheel.selectedColor(), it) }
            val step = max(2, (barWidth / 256).toInt())
            for (x in 0..max(0, barWidth.toInt()) step step) {
                val value = (x / max(1f, barWidth - 1)).coerceIn(0f, 1f)
                paint.color = if (alpha) Color.HSVToColor((value * 255).roundToInt(), hsv) else {
                    hsv[2] = value
                    Color.HSVToColor(hsv)
                }
                canvas.drawRect(radius + x, y - barHeight / 2, min(width - radius, radius + x + step), y + barHeight / 2, paint)
            }
            val value = if (alpha) wheel.transparency else wheel.lightness
            val x = radius + value * barWidth
            paint.color = Color.WHITE
            canvas.drawCircle(x, y, radius, paint)
            if (alpha && value < 1f) canvas.drawCircle(x, y, radius * 0.75f, checker)
            paint.color = wheel.selectedColor()
            canvas.drawCircle(x, y, radius * 0.75f, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                val value = ((event.x - radius) / max(1f, width - 2 * radius)).coerceIn(0f, 1f)
                if (alpha) wheel.transparency = value else wheel.lightness = value
                wheel.invalidate()
                wheel.onChange?.invoke()
            }
            if (event.action == MotionEvent.ACTION_UP) performClick()
            return true
        }

        override fun performClick(): Boolean { super.performClick(); return true }
    }

    private fun checkerShader(size: Int): BitmapShader {
        val bitmap = Bitmap.createBitmap(size * 2, size * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { color = Color.WHITE }
        canvas.drawPaint(paint)
        paint.color = 0xffcccccc.toInt()
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        canvas.drawRect(size.toFloat(), size.toFloat(), size * 2f, size * 2f, paint)
        return BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
}
