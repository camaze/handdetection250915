package com.example.handdetection.model

/**
 * 手部关键点数据类
 * @param x x坐标 (0-1之间，相对于图像宽度)
 * @param y y坐标 (0-1之间，相对于图像高度)
 * @param z z坐标 (相对深度)
 * @param index 关键点索引 (0-20)
 */
data class Keypoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val index: Int
)

/**
 * 检测结果数据类
 * @param keypoints 检测到的关键点列表
 * @param inferenceTime 推理耗时(ms)
 * @param deviceUsed 使用的设备(CPU/GPU)
 */
data class DetectionResult(
    val keypoints: List<Keypoint>,
    val inferenceTime: Long,
    val deviceUsed: String
)
