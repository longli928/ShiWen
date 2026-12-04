package app.zengpu.com.utilskit.widget.textView

import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.util.AttributeSet
import android.util.SparseBooleanArray
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.Transformation
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.ShiWen.R

/**
 * 可展开/收起的文本容器（jadx 全量翻译：
 * app/zengpu/com/utilskit/widget/textView/ExpandableTextView.java）。
 *
 * 子 View 必须为 expandable_text / expand_collapse；属性 animDuration、
 * animAlphaStart、maxCollapsedLines、expandText、collapseText 由布局直接指定。
 */
class ExpandableTextView : LinearLayout, View.OnClickListener {

    protected var expandableTextView: TextView? = null
    protected var expandCollapseView: TextView? = null

    /** 原 d：是否需要重新测量折叠行数。 */
    private var needCollapse = false

    /** 原 e：当前是否处于折叠态（true=仅显示 maxCollapsedLines 行）。 */
    private var collapsed = true
    private var collapsedHeight = 0
    private var expandedHeight = 0
    private var maxCollapsedLines = 3
    private var extraHeight = 0
    // v280：默认值与布局（item_activity_dictionary_hanzi）保持一致并改为中文。
    // 之前默认 "expand"/"collapse"，一旦 attrs 未取到就会在界面上露出英文。
    private var expandText = "详细"
    private var collapseText = "收起"
    private var animDuration = 200
    private var animAlphaStart = 0.7f
    private var animating = false
    private var expandStateChangeListener: OnExpandStateChangeListener? = null
    private var stateArray: SparseBooleanArray? = null
    private var stateIndex = 0

    interface OnExpandStateChangeListener {
        fun onExpandStateChange(textView: TextView?, expanded: Boolean)
    }

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        this.collapsed = true
        initAttrs(attrs)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
        super(context, attrs, defStyleAttr) {
        this.collapsed = true
        initAttrs(attrs)
    }

    private fun initAttrs(attrs: AttributeSet?) {
        val typedArray = context.obtainStyledAttributes(
            attrs,
            intArrayOf(
                R.attr.maxCollapsedLines,
                R.attr.animDuration,
                R.attr.animAlphaStart,
                R.attr.expandText,
                R.attr.collapseText
            )
        )
        maxCollapsedLines = typedArray.getInt(0, maxCollapsedLines)
        animDuration = typedArray.getInt(1, animDuration)
        animAlphaStart = typedArray.getFloat(2, animAlphaStart)
        expandText = typedArray.getString(3).orEmpty().ifEmpty { expandText }
        collapseText = typedArray.getString(4).orEmpty().ifEmpty { collapseText }
        typedArray.recycle()
        orientation = VERTICAL
        visibility = GONE
    }

    private fun bindChildren() {
        expandableTextView = findViewById(R.id.expandable_text)
        expandableTextView?.setOnClickListener(this)
        expandCollapseView = findViewById(R.id.expand_collapse)
        expandCollapseView?.text = if (collapsed) expandText else collapseText
        expandCollapseView?.setOnClickListener(this)
    }

    private fun textHeight(textView: TextView): Int {
        val layout = textView.layout ?: return 0
        return layout.getLineTop(textView.lineCount) +
            textView.compoundPaddingTop + textView.compoundPaddingBottom
    }

    fun getText(): CharSequence = expandableTextView?.text ?: ""

    override fun onClick(view: View) {
        val collapseView = expandCollapseView
        if (collapseView == null || collapseView.visibility == VISIBLE) {
            collapsed = !collapsed
            collapseView?.text = if (collapsed) expandText else collapseText
            stateArray?.put(stateIndex, collapsed)
            animating = true
            val expandable = expandableTextView
            val animation = if (collapsed) {
                ResizeAnimation(this, height, collapsedHeight)
            } else {
                ResizeAnimation(
                    this,
                    height,
                    height + expandedHeight - (expandable?.height ?: 0)
                )
            }
            animation.fillAfter = true
            animation.setAnimationListener(object : Animation.AnimationListener {
                override fun onAnimationEnd(animation: Animation) {
                    clearAnimation()
                    animating = false
                    expandStateChangeListener?.onExpandStateChange(expandable, !collapsed)
                }

                override fun onAnimationRepeat(animation: Animation) {}

                override fun onAnimationStart(animation: Animation) {
                    setViewAlpha(expandable, animAlphaStart)
                }
            })
            clearAnimation()
            startAnimation(animation)
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        bindChildren()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = animating

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (!needCollapse || visibility == GONE) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }
        needCollapse = false
        expandCollapseView?.visibility = GONE
        val textView = expandableTextView
        textView?.maxLines = Int.MAX_VALUE
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (textView == null || textView.lineCount <= maxCollapsedLines) {
            return
        }
        expandedHeight = textHeight(textView)
        if (collapsed) {
            textView.maxLines = maxCollapsedLines
        }
        expandCollapseView?.visibility = VISIBLE
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (collapsed) {
            textView.post {
                extraHeight = height - textView.height
            }
            collapsedHeight = measuredHeight
        }
    }

    fun setOnExpandStateChangeListener(listener: OnExpandStateChangeListener?) {
        expandStateChangeListener = listener
    }

    override fun setOrientation(orientation: Int) {
        require(orientation != HORIZONTAL) {
            "ExpandableTextView only supports Vertical Orientation."
        }
        super.setOrientation(orientation)
    }

    fun setText(resId: Int) {
        needCollapse = true
        expandableTextView?.setText(resId)
        visibility = if (resId > 0) VISIBLE else GONE
    }

    fun setText(text: CharSequence?) {
        needCollapse = true
        expandableTextView?.text = text
        visibility = if (TextUtils.isEmpty(text)) GONE else VISIBLE
    }

    fun setText(text: CharSequence?, states: SparseBooleanArray?, index: Int) {
        stateArray = states
        stateIndex = index
        val restored = states?.get(index, true) ?: true
        clearAnimation()
        collapsed = restored
        expandCollapseView?.text = if (collapsed) expandText else collapseText
        setText(text)
        layoutParams?.height = ViewGroup.LayoutParams.WRAP_CONTENT
        requestLayout()
    }

    fun setTextColor(colorRes: Int) {
        expandableTextView?.setTextColor(ContextCompat.getColor(context, colorRes))
    }

    private inner class ResizeAnimation(
        private val targetView: View,
        private val from: Int,
        private val to: Int
    ) : Animation() {

        init {
            duration = animDuration.toLong()
        }

        override fun applyTransformation(interpolatedTime: Float, transformation: Transformation?) {
            val target = ((to - from) * interpolatedTime + from).toInt()
            expandableTextView?.maxHeight = target - extraHeight
            if (java.lang.Float.compare(animAlphaStart, 1.0f) != 0) {
                ExpandableTextView.setViewAlpha(
                    expandableTextView,
                    animAlphaStart + interpolatedTime * (1.0f - animAlphaStart)
                )
            }
            targetView.layoutParams.height = target
            targetView.requestLayout()
        }

        override fun willChangeBounds(): Boolean = true
    }

    companion object {
        internal fun setViewAlpha(view: View?, alpha: Float) {
            if (view == null) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
                view.alpha = alpha
            } else {
                val animation = AlphaAnimation(alpha, alpha)
                animation.duration = 0L
                animation.fillAfter = true
                view.startAnimation(animation)
            }
        }
    }
}
