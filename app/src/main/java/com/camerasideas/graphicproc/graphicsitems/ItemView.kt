package com.camerasideas.graphicproc.graphicsitems

import android.content.Context
import android.util.AttributeSet
import android.view.View

open class ItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    fun setLock(lock: Boolean) {}
    fun setShowEdit(show: Boolean) {}
    fun a(obj: Any) {}
}
