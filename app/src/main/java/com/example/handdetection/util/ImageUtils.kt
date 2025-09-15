package com.example.handdetection.util

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.Image
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicYuvToRGB

/**
 * 将YUV格式的Image转换为Bitmap
 */
object ImageUtils {
    fun imageToBitmap(image: Image, rs: RenderScript): Bitmap? {
        // 仅处理YUV_420_888格式
        if (image.format != ImageFormat.YUV_420_888) {
            return null
        }

        val yBuffer = image.planes[0].buffer // Y分量
        val uBuffer = image.planes[1].buffer // U分量
        val vBuffer = image.planes[2].buffer // V分量

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        // 合并YUV数据为NV21格式
        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        // 创建YUV到RGB的转换脚本
        val yuvToRgbScript = ScriptIntrinsicYuvToRGB.create(rs, Element.U8_4(rs))

        // 创建输入分配
        val element = Element.U8(rs)
        val inputAllocation = Allocation.createSized(rs, element, nv21.size)
        inputAllocation.copyFrom(nv21)

        // 设置输入
        yuvToRgbScript.setInput(inputAllocation)

        // 创建输出Bitmap和分配
        val bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
        val outputAllocation = Allocation.createFromBitmap(rs, bitmap)

        // 执行转换
        yuvToRgbScript.forEach(outputAllocation)
        outputAllocation.copyTo(bitmap)

        // 释放资源
        inputAllocation.destroy()
        outputAllocation.destroy()

        return bitmap
    }

    /**
     * 水平镜像翻转Bitmap
     */
    fun mirrorBitmap(bitmap: Bitmap): Bitmap {
        val matrix = Matrix()
        matrix.preScale(-1f, 1f) // 水平翻转
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * 旋转Bitmap
     */
    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix()
        matrix.postRotate(degrees)
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
