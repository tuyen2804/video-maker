package com.camerasideas.instashot.widget.menu

import android.content.Context
import android.util.AttributeSet
import androidx.recyclerview.widget.RecyclerView

open class VideoToolsMenuLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {
    fun setOnMenuShowListener(obj: Any) {}
}
