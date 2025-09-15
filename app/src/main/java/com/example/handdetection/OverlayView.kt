package com.example.handdetection

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.example.handdetection.model.Keypoint

class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint().apply {
        color = Color.GREEN
        strokeWidth = 8f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val pointPaint = Paint().apply {
        color = Color.RED
        strokeWidth = 12f
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private var keypoints: List<Keypoint> = emptyList()
    private var imageWidth: Int = 0
    private var imageHeight: Int = 0

    fun setKeypoints(keypoints: List<Keypoint>, imageWidth: Int, imageHeight: Int) {
        this.keypoints = keypoints
        this.imageWidth = imageWidth
        this.imageHeight = imageHeight
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (keypoints.isEmpty() || imageWidth == 0 || imageHeight == 0) {
            return
        }

        // 计算缩放比例
        val scaleX = width.toFloat() / imageWidth
        val scaleY = height.toFloat() / imageHeight

        // 绘制关键点
        keypoints.forEach { keypoint ->
            // 转换关键点坐标到视图坐标
            val x = keypoint.x * imageWidth * scaleX
            val y = keypoint.y * imageHeight * scaleY

            // 绘制点
            canvas.drawCircle(x, y, 10f, pointPaint)

            // 绘制点索引
            val textPaint = Paint().apply {
                color = Color.WHITE
                textSize = 30f
                isAntiAlias = true
            }
            canvas.drawText(keypoint.index.toString(), x, y, textPaint)
        }

        // 绘制手部连接（根据MediaPipe手部关键点连接关系）
        val connections = listOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 4,  // 拇指
            0 to 5, 5 to 6, 6 to 7, 7 to 8,  // 食指
            0 to 9, 9 to 10, 10 to 11, 11 to 12,  // 中指
            0 to 13, 13 to 14, 14 to 15, 15 to 16,  // 无名指
            0 to 17, 17 to 18, 18 to 19, 19 to 20   // 小指
        )

        connections.forEach { (startIdx, endIdx) ->
            if (startIdx < keypoints.size && endIdx < keypoints.size) {
                val start = keypoints[startIdx]
                val end = keypoints[endIdx]

                val startX = start.x * imageWidth * scaleX
                val startY = start.y * imageHeight * scaleY
                val endX = end.x * imageWidth * scaleX
                val endY = end.y * imageHeight * scaleY

                canvas.drawLine(startX, startY, endX, endY, paint)
            }
        }
    }
}
