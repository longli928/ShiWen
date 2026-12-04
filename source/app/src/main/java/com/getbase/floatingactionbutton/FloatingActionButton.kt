package com.getbase.floatingactionbutton

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.StateListDrawable
import android.graphics.drawable.shapes.OvalShape
import android.os.Build
import android.util.AttributeSet
import android.widget.ImageButton
import android.widget.TextView
import com.ShiWen.R

/**
 * getbase FloatingActionButtons 库 Kotlin 重写（jadx: com/getbase/floatingactionbutton/FloatingActionButton.java）。
 * 与原版差异：R 引用统一指向 com.ShiWen.R（资源树整树迁移，id/dimen/styleable 名不变）。
 */
@Suppress("DEPRECATION")
open class FloatingActionButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ImageButton(context, attrs, defStyleAttr) {

    /** 原字段 a：图标资源 id。 */
    private var iconResId: Int = 0

    /** 原字段 b/c/d：常态/按压/禁用配色。b、c 供 FloatingActionsMenu 换肤。 */
    protected var colorNormal: Int = 0
    protected var colorPressed: Int = 0
    protected var colorDisabled: Int = 0

    /** 原字段 e：标签文字。 */
    private var fabTitle: String? = null

    /** 原字段 f：描边可见。 */
    protected var strokeVisible: Boolean = false

    /** 原字段 g：自定义图标。 */
    private var customIcon: Drawable? = null

    /** 原字段 h：尺寸（0=normal 1=mini）。 */
    private var fabSize: Int = 0

    /** 原字段 i：按钮直径 px。 */
    private var sizeDimension: Float = 0f

    /** 原字段 j/k：阴影半径/偏移。 */
    private val shadowRadius: Float
    private val shadowOffset: Float

    /** 原字段 l：测量尺寸。 */
    private var measuredSize: Int = 0

    /** 按压半透明层（原内部类 a）。 */
    private class AlphaLayerDrawable(private val alpha: Int, layers: Array<Drawable>) : LayerDrawable(layers) {
        override fun draw(canvas: Canvas) {
            val bounds = bounds
            canvas.saveLayerAlpha(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), alpha, Canvas.ALL_SAVE_FLAG)
            super.draw(canvas)
            canvas.restore()
        }
    }

    init {
        shadowRadius = dimension(R.dimen.fab_shadow_radius)
        shadowOffset = dimension(R.dimen.fab_shadow_offset)
        readAttrs(context, attrs)
    }

    /** 原 a(Context,AttributeSet)：读取自定义属性。 */
    open fun readAttrs(context: Context, attrs: AttributeSet?) {
        val typedArray = context.obtainStyledAttributes(attrs, R.styleable.GwFloatingActionButton, 0, 0)
        colorNormal = typedArray.getColor(R.styleable.GwFloatingActionButton_fab_colorNormal, color(android.R.color.holo_blue_dark))
        colorPressed = typedArray.getColor(R.styleable.GwFloatingActionButton_fab_colorPressed, color(android.R.color.holo_blue_light))
        colorDisabled = typedArray.getColor(R.styleable.GwFloatingActionButton_fab_colorDisabled, color(android.R.color.darker_gray))
        fabSize = typedArray.getInt(R.styleable.GwFloatingActionButton_fab_size, 0)
        iconResId = typedArray.getResourceId(R.styleable.GwFloatingActionButton_fab_icon, 0)
        fabTitle = typedArray.getString(R.styleable.GwFloatingActionButton_fab_title)
        strokeVisible = typedArray.getBoolean(R.styleable.GwFloatingActionButton_fab_stroke_visible, true)
        typedArray.recycle()
        applySize()
        updateMeasuredSize()
        updateBackground()
    }

    /** 原 c()：按 fabSize 取直径 dimen。 */
    private fun applySize() {
        sizeDimension = dimension(if (fabSize == SIZE_NORMAL) R.dimen.fab_size_normal else R.dimen.fab_size_mini)
    }

    /** 原 b()：更新测量尺寸。 */
    private fun updateMeasuredSize() {
        measuredSize = (sizeDimension + shadowRadius * 2.0f).toInt()
    }

    /** 原 a(int,float)：圆底+描边组合。 */
    private fun createCircleDrawable(color: Int, strokeHalf: Float): Drawable {
        val alpha = Color.alpha(color)
        val stripped = stripAlpha(color)
        val circle = ShapeDrawable(OvalShape())
        circle.paint.isAntiAlias = true
        circle.paint.color = stripped
        val layers = arrayOf<Drawable>(circle, createStrokeDrawable(stripped, strokeHalf))
        val layerDrawable =
            if (alpha == 255 || !strokeVisible) LayerDrawable(layers)
            else AlphaLayerDrawable(alpha, layers)
        val inset = (strokeHalf / 2.0f).toInt()
        layerDrawable.setLayerInset(1, inset, inset, inset, inset)
        return layerDrawable
    }

    /** 原 a(float)：按压态背景。 */
    private fun createBackgroundStateList(strokeHalf: Float): StateListDrawable {
        val stateList = StateListDrawable()
        stateList.addState(intArrayOf(-android.R.attr.state_pressed), createCircleDrawable(colorDisabled, strokeHalf))
        stateList.addState(intArrayOf(android.R.attr.state_pressed), createCircleDrawable(colorPressed, strokeHalf))
        stateList.addState(intArrayOf(), createCircleDrawable(colorNormal, strokeHalf))
        return stateList
    }

    /** 原 b(int,float)：HSV 明度调整。 */
    private fun adjustBrightness(color: Int, factor: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] = Math.min(hsv[2] * factor, 1.0f)
        return Color.HSVToColor(Color.alpha(color), hsv)
    }

    /** 原 b(float)：外描边环。 */
    private fun createOuterStrokeDrawable(strokeWidth: Float): Drawable {
        val stroke = ShapeDrawable(OvalShape())
        stroke.paint.isAntiAlias = true
        stroke.paint.strokeWidth = strokeWidth
        stroke.paint.style = Paint.Style.STROKE
        stroke.paint.color = -0x1000000
        stroke.paint.alpha = floatAlphaToInt(0.02f)
        return stroke
    }

    /** 原 c(float)：透明度 0~1 转 0~255。 */
    private fun floatAlphaToInt(alpha: Float): Int = (alpha * 255.0f).toInt()

    /** 原 c(int)：暗 0.9。 */
    private fun darker(color: Int): Int = adjustBrightness(color, 0.9f)

    /** 原 c(int,float)：渐变描边。 */
    private fun createStrokeDrawable(color: Int, strokeWidth: Float): Drawable {
        if (!strokeVisible) return ColorDrawable(0)
        val stroke = ShapeDrawable(OvalShape())
        val outer = darker(color)
        val outerTransparent = halfAlpha(outer)
        val transparent = halfAlpha(color)
        val darkerTransparent = halfAlpha(transparent)
        stroke.paint.isAntiAlias = true
        stroke.paint.strokeWidth = strokeWidth
        stroke.paint.style = Paint.Style.STROKE
        stroke.shaderFactory = object : ShapeDrawable.ShaderFactory() {
            override fun resize(width: Int, height: Int): Shader {
                return LinearGradient(
                    width / 2.0f, 0.0f, width / 2.0f, height.toFloat(),
                    intArrayOf(color, darkerTransparent, transparent, outerTransparent, outer),
                    floatArrayOf(0.0f, 0.2f, 0.5f, 0.8f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        return stroke
    }

    /** 原 d(int)：亮 1.1。 */
    private fun brighter(color: Int): Int = adjustBrightness(color, 1.1f)

    /** 原 e(int)：半透明。 */
    private fun halfAlpha(color: Int): Int =
        Color.argb(Color.alpha(color) / 2, Color.red(color), Color.green(color), Color.blue(color))

    /** 原 f(int)：去透明通道。 */
    private fun stripAlpha(color: Int): Int = Color.rgb(Color.red(color), Color.green(color), Color.blue(color))

    @SuppressLint("NewApi")
    private fun setBackgroundCompat(drawable: Drawable) {
        if (Build.VERSION.SDK_INT >= 16) {
            background = drawable
        } else {
            setBackgroundDrawable(drawable)
        }
    }

    /** 原 a(int)：取色。 */
    internal fun color(colorResId: Int): Int = resources.getColor(colorResId)

    /** 原 a()：重建背景（子类覆写注入旋转图标等）。 */
    open fun updateBackground() {
        val strokeWidth = dimension(R.dimen.fab_stroke_width)
        val halfStroke = strokeWidth / 2.0f
        val layers = arrayOfNulls<Drawable>(4)
        layers[0] = resources.getDrawable(if (fabSize == SIZE_NORMAL) R.drawable.fab_bg_normal else R.drawable.fab_bg_mini)
        layers[1] = createBackgroundStateList(strokeWidth)
        layers[2] = createOuterStrokeDrawable(strokeWidth)
        layers[3] = getIconDrawable()
        val layerDrawable = LayerDrawable(layers)
        val iconInset = ((sizeDimension - dimension(R.dimen.fab_icon_size)) / 2).toInt()
        val shadowInset = shadowRadius.toInt()
        val top = (shadowRadius - shadowOffset).toInt()
        val bottom = (shadowRadius + shadowOffset).toInt()
        layerDrawable.setLayerInset(1, shadowInset, top, shadowInset, bottom)
        val outer = (shadowInset - halfStroke).toInt()
        layerDrawable.setLayerInset(2, outer, (top - halfStroke).toInt(), outer, (bottom + halfStroke).toInt())
        val icon = shadowInset + iconInset
        layerDrawable.setLayerInset(3, icon, top + iconInset, icon, bottom + iconInset)
        setBackgroundCompat(layerDrawable)
    }

    /** 原 b(int)：取 dimen。 */
    internal fun dimension(dimenResId: Int): Float = resources.getDimension(dimenResId)

    /** 原 getIconDrawable()。 */
    open fun getIconDrawable(): Drawable = when {
        customIcon != null -> customIcon!!
        iconResId != 0 -> resources.getDrawable(iconResId)
        else -> ColorDrawable(0)
    }

    /** 原 getLabelView()。 */
    fun getLabelView(): TextView? = getTag(R.id.fab_label) as? TextView

    fun getSize(): Int = fabSize

    fun getTitle(): String? = fabTitle

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(measuredSize, measuredSize)
    }

    open fun setIcon(iconResId: Int) {
        if (this.iconResId != iconResId) {
            this.iconResId = iconResId
            customIcon = null
            updateBackground()
        }
    }

    fun setIconDrawable(icon: Drawable?) {
        if (customIcon !== icon) {
            iconResId = 0
            customIcon = icon
            updateBackground()
        }
    }

    fun setSize(size: Int) {
        require(size == SIZE_MINI || size == SIZE_NORMAL) { "Use @FAB_SIZE constants only!" }
        if (fabSize != size) {
            fabSize = size
            applySize()
            updateMeasuredSize()
            updateBackground()
        }
    }

    fun setTitle(title: String?) {
        fabTitle = title
        getLabelView()?.text = title
    }

    override fun setVisibility(visibility: Int) {
        getLabelView()?.visibility = visibility
        super.setVisibility(visibility)
    }

    companion object {
        const val SIZE_NORMAL = 0
        const val SIZE_MINI = 1
    }
}
