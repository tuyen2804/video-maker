package com.yuvcraft.baseutils.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import android.view.View

open class DragFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    fun setDragView(view: View) {}
    fun setLock(lock: Boolean) {}
}
