package app.zengpu.com.utilskit.widget.imageview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.AttributeSet
import com.ShiWen.R

/**
 * 圆形头像（jadx 蓝本：app/zengpu/com/utilskit/widget/imageview/CircleImageView.java）。
 */
class CircleImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerImageView(context, attrs, defStyleAttr) {

    private val bounds = RectF()
    private val drawableBounds = RectF()
    private val shaderMatrix = Matrix()
    private val bitmapPaint = Paint()
    private val borderPaint = Paint()
    private val fillPaint = Paint()

    private var borderColor = -16777216
    private var borderWidth = 0
    private var fillColor = 0
    private var bitmap: Bitmap? = null
    private var shader: BitmapShader? = null
    private var bitmapWidth = 0
    private var bitmapHeight = 0
    private var borderRadius = 0f
    private var circleRadius = 0f
    private var colorFilterRef: ColorFilter? = null
    private var ready = false
    private var pendingUpdate = false
    private var borderOverlay = false

    init {
        if (attrs != null) {
            val styled = context.obtainStyledAttributes(
                attrs,
                intArrayOf(
                    R.attr.civ_border_width,
                    R.attr.civ_border_color,
                    R.attr.civ_border_overlay,
                    R.attr.civ_fill_color
                )
            )
            borderWidth = styled.getDimensionPixelSize(0, 0)
            borderColor = styled.getColor(1, -16777216)
            borderOverlay = styled.getBoolean(2, false)
            fillColor = styled.getColor(3, 0)
            styled.recycle()
        }
        setup()
    }

    private fun setup() {
        super.setScaleType(ScaleType.CENTER_CROP)
        ready = true
        if (pendingUpdate) {
            updateShader()
            pendingUpdate = false
        }
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable) return drawable.bitmap
        return try {
            val bmp = if (drawable is ColorDrawable) {
                Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            } else {
                Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
            }
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun updateShader() {
        if (!ready) {
            pendingUpdate = true
            return
        }
        if (width == 0 && height == 0) return
        val bmp = bitmap
        if (bmp == null) {
            invalidate()
            return
        }
        shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        bitmapPaint.isAntiAlias = true
        bitmapPaint.shader = shader
        borderPaint.style = Paint.Style.STROKE
        borderPaint.isAntiAlias = true
        borderPaint.color = borderColor
        borderPaint.strokeWidth = borderWidth.toFloat()
        fillPaint.style = Paint.Style.FILL
        fillPaint.isAntiAlias = true
        fillPaint.color = fillColor
        bitmapHeight = bmp.height
        bitmapWidth = bmp.width
        drawableBounds.set(0f, 0f, width.toFloat(), height.toFloat())
        borderRadius = Math.min(
            (drawableBounds.height() - borderWidth) / 2.0f,
            (drawableBounds.width() - borderWidth) / 2.0f
        )
        bounds.set(drawableBounds)
        if (!borderOverlay) bounds.inset(borderWidth.toFloat(), borderWidth.toFloat())
        circleRadius = Math.min(bounds.height() / 2.0f, bounds.width() / 2.0f)
        updateShaderMatrix()
        invalidate()
    }

    private fun updateShaderMatrix() {
        shaderMatrix.set(null)
        var scale: Float
        var dx = 0f
        var dy = 0f
        if (bitmapWidth * bounds.height() > bounds.width() * bitmapHeight) {
            scale = bounds.height() / bitmapHeight
            dx = (bounds.width() - bitmapWidth * scale) * 0.5f
        } else {
            scale = bounds.width() / bitmapWidth
            dy = (bounds.height() - bitmapHeight * scale) * 0.5f
        }
        shaderMatrix.setScale(scale, scale)
        shaderMatrix.postTranslate(
            (dx + 0.5f).toInt() + bounds.left,
            (dy + 0.5f).toInt() + bounds.top
        )
        shader?.setLocalMatrix(shaderMatrix)
    }

    fun getBorderColor(): Int = borderColor

    fun getBorderWidth(): Int = borderWidth

    fun getFillColor(): Int = fillColor

    override fun getScaleType(): ScaleType = ScaleType.CENTER_CROP

    override fun onDraw(canvas: Canvas) {
        if (bitmap == null) return
        if (fillColor != 0) {
            canvas.drawCircle(width / 2.0f, height / 2.0f, circleRadius, fillPaint)
        }
        canvas.drawCircle(width / 2.0f, height / 2.0f, circleRadius, bitmapPaint)
        if (borderWidth != 0) {
            canvas.drawCircle(width / 2.0f, height / 2.0f, borderRadius, borderPaint)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateShader()
    }

    override fun setAdjustViewBounds(adjustViewBounds: Boolean) {
        if (adjustViewBounds) throw IllegalArgumentException("adjustViewBounds not supported.")
    }

    fun setBorderColor(color: Int) {
        if (color == borderColor) return
        borderColor = color
        borderPaint.color = borderColor
        invalidate()
    }

    fun setBorderColorResource(resId: Int) {
        setBorderColor(context.resources.getColor(resId))
    }

    fun setBorderOverlay(overlay: Boolean) {
        if (overlay == borderOverlay) return
        borderOverlay = overlay
        updateShader()
    }

    fun setBorderWidth(width: Int) {
        if (width == borderWidth) return
        borderWidth = width
        updateShader()
    }

    override fun setColorFilter(cf: ColorFilter?) {
        if (cf == colorFilterRef) return
        colorFilterRef = cf
        bitmapPaint.colorFilter = cf
        invalidate()
    }

    fun setFillColor(color: Int) {
        if (color == fillColor) return
        fillColor = color
        fillPaint.color = color
        invalidate()
    }

    fun setFillColorResource(resId: Int) {
        setFillColor(context.resources.getColor(resId))
    }

    override fun setImageBitmap(bm: Bitmap?) {
        super.setImageBitmap(bm)
        bitmap = bm
        updateShader()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        bitmap = drawableToBitmap(drawable)
        updateShader()
    }

    override fun setImageResource(resId: Int) {
        super.setImageResource(resId)
        bitmap = drawableToBitmap(drawable)
        updateShader()
    }

    override fun setImageURI(uri: Uri?) {
        super.setImageURI(uri)
        bitmap = if (uri != null) drawableToBitmap(drawable) else null
        updateShader()
    }

    override fun setScaleType(scaleType: ScaleType?) {
        if (scaleType != ScaleType.CENTER_CROP) {
            throw IllegalArgumentException("ScaleType $scaleType not supported.")
        }
    }
}
