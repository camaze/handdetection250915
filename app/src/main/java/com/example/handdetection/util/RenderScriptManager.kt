package com.example.handdetection.util

import android.content.Context
import android.renderscript.RenderScript

/**
 * RenderScript管理器，用于创建和管理RenderScript实例
 */
class RenderScriptManager(context: Context) {
    val renderScript: RenderScript = RenderScript.create(context)

    /**
     * 销毁RenderScript资源
     */
    fun destroy() {
        renderScript.destroy()
    }
}
