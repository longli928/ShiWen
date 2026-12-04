package app.errang.com.poems.screenlocker.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.util.AttributeSet
import android.view.ViewTreeObserver
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView

/**
 * 传感器视差图（jadx 蓝本：screenlocker/widget/SensorImageView.java）。
 * 摇方向传感器（orientation|accelerometer）偏移图片；a()/b()/c()→start/stop/release。
 */
class SensorImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr), SensorEventListener,
    ViewTreeObserver.OnGlobalLayoutListener {

    /** 原接口 a：加速度回调（手机晃动时触发锁屏刷新授时）。 */
    fun interface OnAccListener {
        fun onAcc(x: Float, y: Float, z: Float)
    }

    private var matrix: Matrix? = null
    private var sensorManager: SensorManager? = null
    private var orientationSensor: Sensor? = null
    private var accelerometerSensor: Sensor? = null
    private var scaleFactor: Float = 1.2f
    private var transPerPixel: Float = 2.0f
    private var accListener: OnAccListener? = null

    init {
        setScaleType(ImageView.ScaleType.MATRIX)
        matrix = Matrix()
        observeLayout()
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager != null) {
            orientationSensor = sensorManager!!.getDefaultSensor(Sensor.TYPE_ORIENTATION)
            accelerometerSensor = sensorManager!!.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        }
    }

    private fun observeLayout() {
        matrix?.reset()
        viewTreeObserver.addOnGlobalLayoutListener(this)
    }

    private fun layoutImage() {
        val drawable = drawable ?: return
        if (width == 0 || height == 0) return
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val intrinsicWidth = drawable.intrinsicWidth.toFloat()
        val intrinsicHeight = drawable.intrinsicHeight.toFloat()
        val scale = (if (viewWidth / viewHeight >= intrinsicWidth / intrinsicHeight) {
            viewWidth / intrinsicWidth
        } else {
            viewHeight / intrinsicHeight
        }) * scaleFactor
        val dx = (measuredWidth / 2 - drawable.intrinsicWidth / 2).toFloat()
        val dy = (measuredHeight / 2 - drawable.intrinsicHeight / 2).toFloat()
        val m = matrix!!
        m.reset()
        m.postTranslate(dx, dy)
        m.postScale(scale, scale, width / 2f, height / 2f)
        m.postTranslate(0f, -(scale * viewHeight) / 2f)
        setScaleType(ImageView.ScaleType.MATRIX)
        setImageMatrix(m)
    }

    private fun clampShift() {
        val rect = currentBoundRect()
        var dx: Float
        if (rect.width() >= width) {
            dx = if (rect.left > 0f) -rect.left else 0f
            if (rect.right < width) dx = width - rect.right
        } else {
            dx = 0f
        }
        if (rect.width() < width) {
            dx = rect.width() * 0.5f + width * 0.5f - rect.right
        }
        var dy: Float
        if (rect.height() >= height) {
            dy = if (rect.top > 0f) -rect.top else 0f
            if (rect.bottom < height) dy = height - rect.bottom
        } else {
            dy = 0f
        }
        if (rect.height() < height) {
            dy = rect.height() * 0.5f + height * 0.5f - rect.bottom
        }
        matrix?.postTranslate(dx, dy)
        setImageMatrix(matrix)
    }

    private fun currentBoundRect(): RectF {
        val rect = RectF()
        if (drawable != null) {
            rect.set(0f, 0f, drawable.intrinsicWidth.toFloat(), drawable.intrinsicHeight.toFloat())
            matrix?.mapRect(rect)
        }
        return rect
    }

    /** 原 a()：注册传感器监听。 */
    fun startSensors() {
        sensorManager?.let { manager ->
            orientationSensor?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
            accelerometerSensor?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        }
    }

    /** 原 b()：取消监听。 */
    fun stopSensors() {
        sensorManager?.unregisterListener(this)
    }

    /** 原 c()：释放传感器引用。 */
    fun releaseSensors() {
        sensorManager = null
        orientationSensor = null
        accelerometerSensor = null
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onGlobalLayout() {
        if (drawable == null || width == 0 || height == 0) return
        if (Build.VERSION.SDK_INT >= 16) {
            viewTreeObserver.removeOnGlobalLayoutListener(this)
        } else {
            @Suppress("DEPRECATION")
            viewTreeObserver.removeGlobalOnLayoutListener(this)
        }
        layoutImage()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        if (event.sensor.type == Sensor.TYPE_ORIENTATION) {
            val y = event.values[1]
            val z = event.values[2]
            matrix?.postTranslate(
                -transPerPixel * kotlin.math.sin(Math.toRadians(z.toDouble())).toFloat(),
                -transPerPixel * kotlin.math.sin(Math.toRadians(y.toDouble())).toFloat()
            )
            setImageMatrix(matrix)
            clampShift()
        }
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            accListener?.onAcc(event.values[0], event.values[1], event.values[2])
        }
    }

    override fun setImageBitmap(bmp: Bitmap?) {
        observeLayout()
        super.setImageBitmap(bmp)
        layoutImage()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        observeLayout()
        super.setImageDrawable(drawable)
        layoutImage()
    }

    override fun setImageResource(resId: Int) {
        observeLayout()
        super.setImageResource(resId)
        layoutImage()
    }

    fun setOnAccListener(listener: OnAccListener?) {
        accListener = listener
    }

    fun setScaleFactor(factor: Float) {
        setScaleFactorInternal(if (factor < 1.0f && factor >= 5.0f) 1.2f else factor)
    }

    private fun setScaleFactorInternal(factor: Float) {
        scaleFactor = factor
        observeLayout()
    }

    fun setTransPerPixel(value: Float) {
        transPerPixel = if (kotlin.math.abs(value) > 8.0f) 2.0f else value
    }
}
