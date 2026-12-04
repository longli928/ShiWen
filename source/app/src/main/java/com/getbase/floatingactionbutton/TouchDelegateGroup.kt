package com.getbase.floatingactionbutton

import android.graphics.Rect
import android.view.MotionEvent
import android.view.TouchDelegate
import android.view.View
import java.util.ArrayList

/**
 * 触控代理组（jadx: com/getbase/floatingactionbutton/b.java）。
 * FloatingActionsMenu 展开时把各子按钮的触控区域放大转接。
 */
class TouchDelegateGroup(view: View) : TouchDelegate(EMPTY_RECT, view) {

    private val delegates = ArrayList<TouchDelegate>()
    private var currentDelegate: TouchDelegate? = null
    private var enabled: Boolean = false

    /** 原 a()：清空代理列表。 */
    fun clearDelegates() {
        delegates.clear()
        currentDelegate = null
    }

    /** 原 a(TouchDelegate)：追加代理。 */
    fun addDelegate(delegate: TouchDelegate) {
        delegates.add(delegate)
    }

    /** 原 a(boolean)：开关触控转接。 */
    fun setDelegateEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!enabled) return false
        var delegate: TouchDelegate? = null
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                for (d in delegates) {
                    if (d.onTouchEvent(event)) {
                        currentDelegate = d
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                delegate = currentDelegate
                currentDelegate = null
            }
            MotionEvent.ACTION_MOVE -> {
                delegate = currentDelegate
            }
        }
        return delegate != null && delegate.onTouchEvent(event)
    }

    companion object {
        private val EMPTY_RECT = Rect()
    }
}
