package com.getbase.floatingactionbutton

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.Shape
import android.util.AttributeSet
import com.ShiWen.R

/**
 * 加号展开按钮（jadx: com/getbase/floatingactionbutton/AddFloatingActionButton.java）。
 */
@Suppress("DEPRECATION")
open class AddFloatingActionButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FloatingActionButton(context, attrs, defStyleAttr) {

    /** 原字段 a：加号颜色（FloatingActionsMenu 匿名子类覆写时注入）。 */
    protected var plusIconColor: Int = 0

    override fun readAttrs(context: Context, attrs: AttributeSet?) {
        val typedArray: TypedArray =
            context.obtainStyledAttributes(attrs, R.styleable.GwAddFloatingActionButton, 0, 0)
        plusIconColor = typedArray.getColor(R.styleable.GwAddFloatingActionButton_fab_plusIconColor, color(android.R.color.white))
        typedArray.recycle()
        super.readAttrs(context, attrs)
    }

    /** 原 getIconDrawable()：绘制加号。 */
    override fun getIconDrawable(): Drawable {
        val iconSize = dimension(R.dimen.fab_icon_size)
        val halfIcon = iconSize / 2.0f
        val plusSize = dimension(R.dimen.fab_plus_icon_size)
        val halfStroke = dimension(R.dimen.fab_plus_icon_stroke) / 2.0f
        val inset = (iconSize - plusSize) / 2.0f
        val shape = ShapeDrawable(object : Shape() {
            override fun draw(canvas: Canvas, paint: Paint) {
                canvas.drawRect(inset, halfIcon - halfStroke, iconSize - inset, halfIcon + halfStroke, paint)
                canvas.drawRect(halfIcon - halfStroke, inset, halfIcon + halfStroke, iconSize - inset, paint)
            }
        })
        shape.paint.color = plusIconColor
        shape.paint.style = Paint.Style.FILL
        shape.paint.isAntiAlias = true
        return shape
    }

    fun getPlusColor(): Int = plusIconColor

    override fun setIcon(iconResId: Int) {
        throw UnsupportedOperationException("Use FloatingActionButton if you want to use custom icon")
    }

    fun setPlusColor(color: Int) {
        if (plusIconColor != color) {
            plusIconColor = color
            updateBackground()
        }
    }

    fun setPlusColorResId(colorResId: Int) {
        setPlusColor(color(colorResId))
    }
}
