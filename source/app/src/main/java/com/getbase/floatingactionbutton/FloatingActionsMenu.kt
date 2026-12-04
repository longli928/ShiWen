package com.getbase.floatingactionbutton

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Parcel
import android.os.Parcelable
import android.util.AttributeSet
import android.view.AbsSavedState
import android.view.ContextThemeWrapper
import android.view.TouchDelegate
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import com.ShiWen.R

/**
 * FAB 展开菜单（jadx: com/getbase/floatingactionbutton/FloatingActionsMenu.java 全量）。
 * 原混淆成员全部语义化；动画、布局、标签、触控代理、状态保存逐行保行为。
 */
@Suppress("DEPRECATION")
open class FloatingActionsMenu @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    /** 原字段 a/b/c：加号颜色/常态色/按压色。 */
    private var plusIconColor: Int = 0
    private var addButtonColorNormal: Int = 0
    private var addButtonColorPressed: Int = 0

    /** 原字段 d/e：加号按钮尺寸/描边可见。 */
    private var addButtonSize: Int = 0
    private var addButtonStrokeVisible: Boolean = false

    /** 原字段 f：展开方向。 */
    private var expandDirection: Int = 0

    /** 原字段 j：是否展开。 */
    private var expanded: Boolean = false

    /** 原字段 k/l：展开/收起动画集。 */
    private val expandAnimation: AnimatorSet = AnimatorSet().apply { duration = 300 }
    private val collapseAnimation: AnimatorSet = AnimatorSet().apply { duration = 300 }

    /** 原字段 m/n：加号按钮/旋转图标层。 */
    private lateinit var addButton: AddFloatingActionButton
    private var rotatingDrawable: RotatingDrawable? = null

    /** 原字段 g/h/i：按钮间距/标签边距/阴影偏移。 */
    private val actionsSpacing: Int
    private val labelsMargin: Int
    private val shadowOffset: Int

    /** 原字段 o/p：竖排最大宽/横排最大高。 */
    private var maxButtonWidth: Int = 0
    private var maxButtonHeight: Int = 0

    /** 原字段 q/r/s/t/u：标签样式/标签位置/按钮数/触控代理组/监听器。 */
    private var labelStyle: Int = 0
    private var labelsPosition: Int = 0
    private var buttonsCount: Int = 0
    private lateinit var touchDelegateGroup: TouchDelegateGroup
    private var menuListener: OnFloatingActionsMenuUpdateListener? = null

    init {
        actionsSpacing = (resources.getDimension(R.dimen.fab_actions_spacing)
            - resources.getDimension(R.dimen.fab_shadow_radius)
            - resources.getDimension(R.dimen.fab_shadow_offset)).toInt()
        labelsMargin = resources.getDimensionPixelSize(R.dimen.fab_labels_margin)
        shadowOffset = resources.getDimensionPixelSize(R.dimen.fab_shadow_offset)
        readAttrs(context, attrs)
    }

    /** 原 a(Context,AttributeSet)。 */
    private fun readAttrs(context: Context, attrs: AttributeSet?) {
        touchDelegateGroup = TouchDelegateGroup(this)
        touchDelegate = touchDelegateGroup
        val typedArray: TypedArray = context.obtainStyledAttributes(attrs, R.styleable.GwFloatingActionsMenu, 0, 0)
        plusIconColor = typedArray.getColor(R.styleable.GwFloatingActionsMenu_fab_addButtonPlusIconColor, resources.getColor(android.R.color.white))
        addButtonColorNormal = typedArray.getColor(R.styleable.GwFloatingActionsMenu_fab_addButtonColorNormal, resources.getColor(android.R.color.holo_blue_dark))
        addButtonColorPressed = typedArray.getColor(R.styleable.GwFloatingActionsMenu_fab_addButtonColorPressed, resources.getColor(android.R.color.holo_blue_light))
        addButtonSize = typedArray.getInt(R.styleable.GwFloatingActionsMenu_fab_addButtonSize, 0)
        addButtonStrokeVisible = typedArray.getBoolean(R.styleable.GwFloatingActionsMenu_fab_addButtonStrokeVisible, true)
        expandDirection = typedArray.getInt(R.styleable.GwFloatingActionsMenu_fab_expandDirection, 0)
        labelStyle = typedArray.getResourceId(R.styleable.GwFloatingActionsMenu_fab_labelStyle, 0)
        labelsPosition = typedArray.getInt(R.styleable.GwFloatingActionsMenu_fab_labelsPosition, 0)
        typedArray.recycle()
        if (labelStyle != 0 && isHorizontalExpand()) {
            throw IllegalStateException("Action labels in horizontal expand orientation is not supported.")
        }
        createAddButton(context)
    }

    /** 原 a(Context)：创建中央加号按钮。 */
    private fun createAddButton(context: Context) {
        addButton = object : AddFloatingActionButton(context) {
            override fun updateBackground() {
                plusIconColor = this@FloatingActionsMenu.plusIconColor
                colorNormal = this@FloatingActionsMenu.addButtonColorNormal
                colorPressed = this@FloatingActionsMenu.addButtonColorPressed
                strokeVisible = this@FloatingActionsMenu.addButtonStrokeVisible
                super.updateBackground()
            }

            override fun getIconDrawable(): Drawable {
                val rotating = RotatingDrawable(super.getIconDrawable())
                rotatingDrawable = rotating
                val overshoot = OvershootInterpolator()
                val collapseAnimator = ObjectAnimator.ofFloat(rotating, "rotation", 135f, 0f)
                val expandAnimator = ObjectAnimator.ofFloat(rotating, "rotation", 0f, 135f)
                collapseAnimator.interpolator = overshoot
                expandAnimator.interpolator = overshoot
                expandAnimation.play(expandAnimator)
                collapseAnimation.play(collapseAnimator)
                return rotating
            }
        }
        addButton.id = R.id.fab_expand_menu_button
        addButton.setSize(addButtonSize)
        addButton.setOnClickListener { toggle() }
        addView(addButton, super.generateDefaultLayoutParams())
        buttonsCount++
    }

    /** 原 a(boolean)：收起。 */
    private fun collapseInternal(animated: Boolean) {
        if (expanded) {
            expanded = false
            touchDelegateGroup.setDelegateEnabled(false)
            collapseAnimation.duration = if (animated) 300L else 0L
            collapseAnimation.start()
            expandAnimation.cancel()
            menuListener?.onCollapsed()
        }
    }

    /** 原 b()：切换。 */
    fun toggle() {
        if (expanded) collapse() else expand()
    }

    /** 原 a()：收起（带动画）。 */
    fun collapse() {
        collapseInternal(false)
    }

    /** 原 c()：展开。 */
    fun expand() {
        if (!expanded) {
            expanded = true
            touchDelegateGroup.setDelegateEnabled(true)
            collapseAnimation.cancel()
            expandAnimation.start()
            menuListener?.onExpanded()
        }
    }

    /** 原 d()：是否展开。 */
    fun isExpanded(): Boolean = expanded

    /** 原 h()：横向展开。 */
    private fun isHorizontalExpand(): Boolean =
        expandDirection == EXPAND_LEFT || expandDirection == EXPAND_RIGHT

    /** 原 b(int)：膨胀系数 12/10。 */
    private fun expandDimension(dimension: Int): Int = (dimension * 12) / 10

    /** 原 i()：为各小按钮生成标签。 */
    private fun addLabelViews() {
        val themedContext = ContextThemeWrapper(context, labelStyle)
        for (i in 0 until buttonsCount) {
            val button = getChildAt(i) as FloatingActionButton
            val title = button.getTitle()
            if (button !== addButton && title != null && button.getTag(R.id.fab_label) == null) {
                val label = TextView(themedContext)
                label.setTextAppearance(context, labelStyle)
                label.text = title
                addView(label)
                button.setTag(R.id.fab_label, label)
            }
        }
    }

    override fun checkLayoutParams(layoutParams: ViewGroup.LayoutParams): Boolean =
        super.checkLayoutParams(layoutParams)

    override fun generateDefaultLayoutParams(): ViewGroup.LayoutParams =
        MenuLayoutParams(super.generateDefaultLayoutParams())

    override fun generateLayoutParams(attrs: AttributeSet): ViewGroup.LayoutParams =
        MenuLayoutParams(super.generateLayoutParams(attrs))

    override fun generateLayoutParams(layoutParams: ViewGroup.LayoutParams): ViewGroup.LayoutParams =
        MenuLayoutParams(super.generateLayoutParams(layoutParams))

    override fun onFinishInflate() {
        super.onFinishInflate()
        bringChildToFront(addButton)
        buttonsCount = childCount
        if (labelStyle != 0) {
            addLabelViews()
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        when (expandDirection) {
            EXPAND_UP, EXPAND_DOWN -> layoutVertical(changed, left, top, right, bottom)
            EXPAND_LEFT, EXPAND_RIGHT -> layoutHorizontal(left, top, right, bottom)
        }
    }

    /** 原 onLayout 竖排分支（上/下展开，含标签布局与触控代理）。 */
    private fun layoutVertical(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val expandUp = expandDirection == EXPAND_UP
        if (changed) {
            touchDelegateGroup.clearDelegates()
        }
        val addButtonTop = if (expandUp) (bottom - top) - addButton.measuredHeight else 0
        val addButtonCenterX = if (labelsPosition == LABELS_ON_LEFT) (right - left) - (maxButtonWidth / 2) else maxButtonWidth / 2
        val addButtonLeft = addButtonCenterX - (addButton.measuredWidth / 2)
        addButton.layout(
            addButtonLeft, addButtonTop,
            addButton.measuredWidth + addButtonLeft, addButton.measuredHeight + addButtonTop
        )
        val labelsOffset = (maxButtonWidth / 2) + labelsMargin
        val labelsAnchorX = if (labelsPosition == LABELS_ON_LEFT) addButtonCenterX - labelsOffset else labelsOffset + addButtonCenterX
        var nextButtonTop = if (expandUp) addButtonTop - actionsSpacing else addButton.measuredHeight + addButtonTop + actionsSpacing
        var i = buttonsCount - 1
        while (i >= 0) {
            val child = getChildAt(i)
            if (child !== addButton && child.visibility != GONE) {
                val childLeft = addButtonCenterX - (child.measuredWidth / 2)
                if (expandUp) {
                    nextButtonTop -= child.measuredHeight
                }
                child.layout(childLeft, nextButtonTop, child.measuredWidth + childLeft, child.measuredHeight + nextButtonTop)
                val collapsedOffset = (addButtonTop - nextButtonTop).toFloat()
                child.translationY = if (expanded) 0f else collapsedOffset
                child.alpha = if (expanded) 1f else 0f
                val layoutParams = child.layoutParams as MenuLayoutParams
                layoutParams.collapseTranslation.setFloatValues(0f, collapsedOffset)
                layoutParams.expandTranslation.setFloatValues(collapsedOffset, 0f)
                layoutParams.bindView(child)
                val label = child.getTag(R.id.fab_label) as? View
                if (label != null) {
                    val labelLeft = if (labelsPosition == LABELS_ON_LEFT) labelsAnchorX - label.measuredWidth else labelsAnchorX
                    val labelRight = if (labelsPosition == LABELS_ON_LEFT) labelsAnchorX else label.measuredWidth + labelsAnchorX
                    val labelTop = (nextButtonTop - shadowOffset) + ((child.measuredHeight - label.measuredHeight) / 2)
                    label.layout(labelLeft, labelTop, labelRight, labelTop + label.measuredHeight)
                    touchDelegateGroup.addDelegate(
                        TouchDelegate(
                            Rect(
                                Math.min(childLeft, labelLeft),
                                nextButtonTop - (actionsSpacing / 2),
                                Math.max(childLeft + child.measuredWidth, labelRight),
                                child.measuredHeight + nextButtonTop + (actionsSpacing / 2)
                            ),
                            child
                        )
                    )
                    label.translationY = if (expanded) 0f else collapsedOffset
                    label.alpha = if (expanded) 1f else 0f
                    val labelParams = label.layoutParams as MenuLayoutParams
                    labelParams.collapseTranslation.setFloatValues(0f, collapsedOffset)
                    labelParams.expandTranslation.setFloatValues(collapsedOffset, 0f)
                    labelParams.bindView(label)
                }
                nextButtonTop = if (expandUp) nextButtonTop - actionsSpacing else nextButtonTop + child.measuredHeight + actionsSpacing
            }
            i--
        }
    }

    /** 原 onLayout 横排分支（左/右展开）。 */
    private fun layoutHorizontal(left: Int, top: Int, right: Int, bottom: Int) {
        val expandLeft = expandDirection == EXPAND_LEFT
        val addButtonLeft = if (expandLeft) (right - left) - addButton.measuredWidth else 0
        val addButtonTop = ((bottom - top) - maxButtonHeight) + ((maxButtonHeight - addButton.measuredHeight) / 2)
        addButton.layout(
            addButtonLeft, addButtonTop,
            addButton.measuredWidth + addButtonLeft, addButton.measuredHeight + addButtonTop
        )
        var nextButtonLeft = if (expandLeft) addButtonLeft - actionsSpacing else addButton.measuredWidth + addButtonLeft + actionsSpacing
        for (i in buttonsCount - 1 downTo 0) {
            val child = getChildAt(i)
            if (child !== addButton && child.visibility != GONE) {
                if (expandLeft) {
                    nextButtonLeft -= child.measuredWidth
                }
                val childTop = ((addButton.measuredHeight - child.measuredHeight) / 2) + addButtonTop
                child.layout(nextButtonLeft, childTop, child.measuredWidth + nextButtonLeft, child.measuredHeight + childTop)
                val collapsedOffset = (addButtonLeft - nextButtonLeft).toFloat()
                child.translationX = if (expanded) 0f else collapsedOffset
                child.alpha = if (expanded) 1f else 0f
                val layoutParams = child.layoutParams as MenuLayoutParams
                layoutParams.collapseTranslation.setFloatValues(0f, collapsedOffset)
                layoutParams.expandTranslation.setFloatValues(collapsedOffset, 0f)
                layoutParams.bindView(child)
                nextButtonLeft = if (expandLeft) nextButtonLeft - actionsSpacing else nextButtonLeft + child.measuredWidth + actionsSpacing
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        measureChildren(widthMeasureSpec, heightMeasureSpec)
        maxButtonWidth = 0
        maxButtonHeight = 0
        var maxLabelWidth = 0
        var totalHeight = 0
        var totalWidth = 0
        for (i in 0 until buttonsCount) {
            val child = getChildAt(i)
            if (child.visibility != GONE) {
                when (expandDirection) {
                    EXPAND_UP, EXPAND_DOWN -> {
                        maxButtonWidth = Math.max(maxButtonWidth, child.measuredWidth)
                        totalHeight += child.measuredHeight
                    }
                    EXPAND_LEFT, EXPAND_RIGHT -> {
                        totalWidth += child.measuredWidth
                        maxButtonHeight = Math.max(maxButtonHeight, child.measuredHeight)
                    }
                }
                if (!isHorizontalExpand()) {
                    val label = child.getTag(R.id.fab_label) as? TextView
                    if (label != null) {
                        maxLabelWidth = Math.max(maxLabelWidth, label.measuredWidth)
                    }
                }
            }
        }
        if (isHorizontalExpand()) {
            totalHeight = maxButtonHeight
        } else {
            totalWidth = maxButtonWidth + (if (maxLabelWidth > 0) labelsMargin + maxLabelWidth else 0)
        }
        when (expandDirection) {
            EXPAND_UP, EXPAND_DOWN -> totalHeight = expandDimension(totalHeight + (actionsSpacing * (buttonsCount - 1)))
            EXPAND_LEFT, EXPAND_RIGHT -> totalWidth = expandDimension(totalWidth + (actionsSpacing * (buttonsCount - 1)))
        }
        setMeasuredDimension(totalWidth, totalHeight)
    }

    override fun onRestoreInstanceState(state: Parcelable) {
        var superState: Parcelable? = state
        if (state is SavedState) {
            expanded = state.expanded
            touchDelegateGroup.setDelegateEnabled(expanded)
            rotatingDrawable?.setRotation(if (expanded) 135f else 0f)
            // v211：Android 16 的 AbsSavedState.getSuperState() 被标注为非空，Kotlin 取值会插空检查；
            // 夜间模式重建时父状态可能为 null，直接 `state.superState` 必崩，必须捕获后再判空。
            superState = try {
                state.superState
            } catch (_: NullPointerException) {
                null
            }
        }
        // v287：super 必须调用——Android 16 的 View.dispatchRestoreInstanceState 会校验
        // PFLAG_SAVE_STATE_CALLED，未调用 super 会抛 "Derived class did not call super.onRestoreInstanceState()"；
        // 而父状态缺失时 View 只接受空状态（传 null 会崩），故用 EMPTY_STATE 顶替。
        super.onRestoreInstanceState(superState ?: AbsSavedState.EMPTY_STATE)
    }

    override fun onSaveInstanceState(): Parcelable =
        SavedState(super.onSaveInstanceState()!!).apply { expanded = this@FloatingActionsMenu.expanded }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        addButton.isEnabled = enabled
    }

    fun setOnFloatingActionsMenuUpdateListener(listener: OnFloatingActionsMenuUpdateListener?) {
        menuListener = listener
    }

    /** 原 b 接口：展开/收起监听。 */
    interface OnFloatingActionsMenuUpdateListener {
        fun onExpanded()
        fun onCollapsed()
    }

    /** 原内部类 a：携带展开/收起动画的 LayoutParams。 */
    private inner class MenuLayoutParams(source: ViewGroup.LayoutParams) : ViewGroup.LayoutParams(source) {

        internal val expandTranslation = ObjectAnimator()
        internal val expandAlpha = ObjectAnimator()
        internal val collapseTranslation = ObjectAnimator()
        internal val collapseAlpha = ObjectAnimator()
        private var bound = false

        init {
            expandTranslation.interpolator = EXPAND_INTERPOLATOR
            expandAlpha.interpolator = ALPHA_INTERPOLATOR
            collapseTranslation.interpolator = COLLAPSE_INTERPOLATOR
            collapseAlpha.interpolator = COLLAPSE_INTERPOLATOR
            collapseAlpha.setProperty(View.ALPHA)
            collapseAlpha.setFloatValues(1.0f, 0.0f)
            expandAlpha.setProperty(View.ALPHA)
            expandAlpha.setFloatValues(0.0f, 1.0f)
            when (expandDirection) {
                EXPAND_UP, EXPAND_DOWN -> {
                    collapseTranslation.setProperty(View.TRANSLATION_Y)
                    expandTranslation.setProperty(View.TRANSLATION_Y)
                }
                EXPAND_LEFT, EXPAND_RIGHT -> {
                    collapseTranslation.setProperty(View.TRANSLATION_X)
                    expandTranslation.setProperty(View.TRANSLATION_X)
                }
            }
        }

        /** 原 a(View)：绑定动画目标并注册进动画集。 */
        fun bindView(view: View) {
            collapseAlpha.setTarget(view)
            collapseTranslation.setTarget(view)
            expandAlpha.setTarget(view)
            expandTranslation.setTarget(view)
            if (bound) return
            addLayerListener(expandTranslation, view)
            addLayerListener(collapseTranslation, view)
            collapseAnimation.play(collapseAlpha)
            collapseAnimation.play(collapseTranslation)
            expandAnimation.play(expandAlpha)
            expandAnimation.play(expandTranslation)
            bound = true
        }

        private fun addLayerListener(animator: Animator, view: View) {
            animator.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    view.setLayerType(LAYER_TYPE_HARDWARE, null)
                }

                override fun onAnimationEnd(animation: Animator) {
                    view.setLayerType(LAYER_TYPE_NONE, null)
                }
            })
        }
    }

    /** 原内部类 c：可旋转图标层。 */
    private class RotatingDrawable(drawable: Drawable) : LayerDrawable(arrayOf(drawable)) {

        /** 原字段 a + a(float)：旋转角度。ObjectAnimator 按 "rotation" 属性反射读写。 */
        var rotationDeg: Float = 0f

        fun setRotation(degrees: Float) {
            rotationDeg = degrees
            invalidateSelf()
        }

        fun getRotation(): Float = rotationDeg

        override fun draw(canvas: Canvas) {
            canvas.save()
            canvas.rotate(rotationDeg, bounds.centerX().toFloat(), bounds.centerY().toFloat())
            super.draw(canvas)
            canvas.restore()
        }
    }

    /** 原内部类 d：状态保存。 */
    private class SavedState : View.BaseSavedState {

        internal var expanded: Boolean = false

        constructor(superState: Parcelable) : super(superState)

        private constructor(source: Parcel) : super(source) {
            expanded = source.readInt() == 1
        }

        override fun writeToParcel(out: Parcel, flags: Int) {
            super.writeToParcel(out, flags)
            out.writeInt(if (expanded) 1 else 0)
        }

        companion object {
            @JvmField
            val CREATOR: Parcelable.Creator<SavedState> = object : Parcelable.Creator<SavedState> {
                override fun createFromParcel(source: Parcel): SavedState = SavedState(source)

                override fun newArray(size: Int): Array<SavedState?> = arrayOfNulls(size)
            }
        }
    }

    companion object {
        const val EXPAND_UP = 0
        const val EXPAND_DOWN = 1
        const val EXPAND_LEFT = 2
        const val EXPAND_RIGHT = 3

        const val LABELS_ON_LEFT = 0
        const val LABELS_ON_RIGHT = 1

        private val EXPAND_INTERPOLATOR: Interpolator = OvershootInterpolator()
        private val COLLAPSE_INTERPOLATOR: Interpolator = DecelerateInterpolator(3.0f)
        private val ALPHA_INTERPOLATOR: Interpolator = DecelerateInterpolator()
    }
}
