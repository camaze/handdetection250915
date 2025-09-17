package com.example.handdetection.model

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.qualcomm.qti.QnnDelegate
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer

class HandDetector(context: Context, useGpu: Boolean = false) {
    private val TAG = "HandDetector"

    // 模型输入尺寸 (根据实际模型调整)
//    private val INPUT_IMAGE_WIDTH = 256
//    private val INPUT_IMAGE_HEIGHT = 256
//    private val inputBuffer: TensorImage

    private val INPUT_IMAGE_WIDTH = 224
    private val INPUT_IMAGE_HEIGHT = 224
    private val INPUT_DATA_TYPE = DataType.UINT8 // 输入类型改为 UINT8
    private lateinit var inputTensorImage: TensorImage // TensorImage 用于 UINT8 输入

    // 为模型的四个输出声明 TensorBuffer
    private lateinit var outputScore1Buffer: TensorBuffer    // float32[1,1]
    private lateinit var outputKeypoints1Buffer: TensorBuffer // float32[1,63]
    private lateinit var outputScore2Buffer: TensorBuffer    // float32[1,1]
    private lateinit var outputKeypoints2Buffer: TensorBuffer // float32[1,63]

    private val INPUT_CHANNELS = 3

    // 模型输出关键点数量和维度 (MediaPipe手部模型通常有21个关键点)
    private val KEYPOINT_COUNT = 21
    private val KEYPOINT_DIMS = 3 // x, y, z坐标

    private lateinit var interpreter: Interpreter
    private val imageProcessor: ImageProcessor
//    private val outputBuffer: TensorBuffer

    // 为模型的三个输出声明 TensorBuffer
    private lateinit var landmarksOutputBuffer: TensorBuffer // For landmarks: float32[1,21,3]
    private lateinit var scoresOutputBuffer: TensorBuffer    // For scores: float32[1]
    private lateinit var lrOutputBuffer: TensorBuffer      // For lr (left/right): float32[1]


    // 记录使用的计算设备
    val deviceUsed: String

    init {


        // 加载模型
        val modelFile =
//            FileUtil.loadMappedFile(context, "mediapipe_hand-handlandmarkdetector.tflite")
            FileUtil.loadMappedFile(context, "hand_landmarks_full_224_int8_pc.tflite")

        // 配置解释器选项
        val tfLiteOptions = Interpreter.Options()


        // 根据选择配置GPU或CPU
        deviceUsed = if (useGpu) {

            val hasHTP_FP16 = QnnDelegate.checkCapability(QnnDelegate.Capability.HTP_RUNTIME_FP16)
            val hasHTP_QUANT = QnnDelegate.checkCapability(QnnDelegate.Capability.HTP_RUNTIME_QUANTIZED)

            if (hasHTP_FP16 && hasHTP_QUANT ) {


                // Created a default Options
                val options = QnnDelegate.Options()

                // Set the backend and library path
                options.setBackendType(QnnDelegate.Options.BackendType.HTP_BACKEND)
                val path = context.getApplicationInfo().nativeLibraryDir
                options.setSkelLibraryDir(path)
//                options.setBackendType(QnnDelegate.Options.BackendType.HTP_BACKEND)
                options.setHtpPrecision(QnnDelegate.Options.HtpPrecision.HTP_PRECISION_QUANTIZED)
                val qnnDelegate = QnnDelegate(options)


//                tfLiteOptions.setAllowBufferHandleOutput(true)
//                tfLiteOptions.setUseNNAPI(false)
//                tfLiteOptions.setNumThreads(4)
//                tfLiteOptions.setUseXNNPACK(true) // Fall back to XNNPack (fast CPU implementation) if a layer cannot run on NPU.
                tfLiteOptions.addDelegate(qnnDelegate)
            }

            Log.i(TAG, "使用GPU进行推理")
            "GPU"

        } else {
            Log.i(TAG, "使用CPU进行推理")
            "CPU"
        }

        interpreter = Interpreter(modelFile, tfLiteOptions)

        // 初始化图像处理器
        // 对于 UINT8 输入，通常不需要 NormalizeOp(0f, 255f)
        // 如果你的模型在训练时有特定的预处理（例如减去均值），需要在这里实现
        imageProcessor = ImageProcessor.Builder()
            .add(ResizeOp(INPUT_IMAGE_HEIGHT, INPUT_IMAGE_WIDTH, ResizeOp.ResizeMethod.BILINEAR))
            // 如果输入已经是 UINT8，并且模型直接接收 UINT8，则不需要 CastOp
            // 如果 TensorImage 内部处理了从 Bitmap (通常 ARGB_8888)到 UINT8 RGB 的转换则更好
            // .add(CastOp(INPUT_DATA_TYPE)) // TensorImage 会处理类型
            .build()

        // 初始化输入 TensorImage，指定 UINT8 类型
        inputTensorImage = TensorImage(INPUT_DATA_TYPE)

        // 初始化输出缓冲区
        // output_1: float32[1,1]
        outputScore1Buffer = TensorBuffer.createFixedSize(intArrayOf(1, 1), DataType.FLOAT32)
        // output_2: float32[1,63] (21 keypoints * 3 dims)
        outputKeypoints1Buffer = TensorBuffer.createFixedSize(
            intArrayOf(1, KEYPOINT_COUNT * KEYPOINT_DIMS),
            DataType.FLOAT32
        )
        // output_3: float32[1,1]
        outputScore2Buffer = TensorBuffer.createFixedSize(intArrayOf(1, 1), DataType.FLOAT32)
        // output_4: float32[1,63]
        outputKeypoints2Buffer = TensorBuffer.createFixedSize(
            intArrayOf(1, KEYPOINT_COUNT * KEYPOINT_DIMS),
            DataType.FLOAT32
        )

        Log.d(
            TAG,
            "HandDetector initialized. Input: ${INPUT_IMAGE_WIDTH}x${INPUT_IMAGE_HEIGHT} ${INPUT_DATA_TYPE}. Device: $deviceUsed"
        )

//        // 初始化解释器
//        interpreter = Interpreter(modelFile, options)
//
//        // 初始化图像处理器
//        imageProcessor = ImageProcessor.Builder()
//            .add(ResizeOp(INPUT_IMAGE_HEIGHT, INPUT_IMAGE_WIDTH, ResizeOp.ResizeMethod.BILINEAR))
//            .add(NormalizeOp(0f, 255f)) // 归一化到[0,1]
//            .build()
//
//        // 初始化输入输出缓冲区
//        inputBuffer = TensorImage(DataType.FLOAT32)
//
//        // 初始化输出缓冲区 - **根据你提供的模型输出格式**
//        // landmarks: float32[1,21,3]
//        val landmarksShape = intArrayOf(1, KEYPOINT_COUNT, KEYPOINT_DIMS)
//        landmarksOutputBuffer = TensorBuffer.createFixedSize(landmarksShape, DataType.FLOAT32)
//
//        // scores: float32[1]
//        val scoresShape = intArrayOf(1)
//        scoresOutputBuffer = TensorBuffer.createFixedSize(scoresShape, DataType.FLOAT32)
//
//        // lr: float32[1]
//        val lrShape = intArrayOf(1)
//        lrOutputBuffer = TensorBuffer.createFixedSize(lrShape, DataType.FLOAT32)

    }

    /**
     * 检测图像中的手部关键点
     * @param bitmap 输入图像
     * @return 检测结果，包含关键点和处理时间
     */
    fun detect(bitmap: Bitmap): DetectionResult {

//        val startTime = System.currentTimeMillis()
//
//        Log.i(
//            "[TFLiteInput_001]",
//            "Bitmap width: ${bitmap.width}, height: ${bitmap.height}, config: ${bitmap.config}"
//        )
//
//        // 处理输入图像
//        inputBuffer.load(bitmap)
//        val processedImage = imageProcessor.process(inputBuffer)
//        Log.d(TAG, "Processed image buffer size: ${processedImage.buffer.capacity()}")
//
//        // 为多输出准备一个 Map
//        // 键是输出张量的索引 (通常从0开始，你需要用Netron确认它们的顺序)
//        // 假设顺序是: 0 -> landmarks, 1 -> scores, 2 -> lr (或者根据Netron显示的顺序调整)
//        val outputs = mutableMapOf<Int, Any>()
//        scoresOutputBuffer
//        landmarksOutputBuffer
//        lrOutputBuffer
//        outputs[0] = scoresOutputBuffer.buffer.rewind() // 假设 scores 是输出索引 0
//        outputs[1] = lrOutputBuffer.buffer.rewind()   // 假设 lr 是输出索引 1
//        outputs[2] = landmarksOutputBuffer.buffer.rewind()       // 假设 landmarks 是输出索引 2
//
//        // 解析输出
//        val landmarksArray = landmarksOutputBuffer.floatArray
//        val score = scoresOutputBuffer.floatArray[0]
//        val leftRightScore = lrOutputBuffer.floatArray[0]
//
//        Log.d(TAG, "Hand score: $score, Left/Right score: $leftRightScore")
//
//        // 输入也需要是一个数组 (如果只有一个输入)
//        val inputs = arrayOf<Any>(processedImage.buffer)
//        // 执行推理
//        interpreter.runForMultipleInputsOutputs(inputs, outputs)
//
//        // 计算耗时
//        val inferenceTime = System.currentTimeMillis() - startTime
//
//
//        Log.d(TAG, "Hand score: $score, Left/Right score: $leftRightScore")
//
//        val keypoints = mutableListOf<Keypoint>()
//        // landmarksArray 现在是一个扁平化的数组，长度为 1*21*3 = 63
//        // 解析方式与之前类似，因为 TensorBuffer.floatArray 会返回扁平化的数据
//        for (i in 0 until KEYPOINT_COUNT) {
//            val baseIndex = i * KEYPOINT_DIMS
//            if ((baseIndex + 2) < landmarksArray.size) {
//                val x = landmarksArray[baseIndex]
//                val y = landmarksArray[baseIndex + 1]
//                val z = landmarksArray[baseIndex + 2]
//                keypoints.add(Keypoint(x, y, z, i))
//            } else {
//                Log.w(TAG, "Landmarks array size is smaller than expected. Index: $i")
//                break
//            }
//        }
//
//        // 打印日志
//        Log.d(TAG, "检测完成，耗时: $inferenceTime ms, 关键点数量: ${keypoints.size}")
//        keypoints.forEachIndexed { index, keypoint ->
//            Log.v(TAG, "关键点 $index: (${keypoint.x}, ${keypoint.y}, ${keypoint.z})")
//        }
//
//        return DetectionResult(keypoints, inferenceTime, deviceUsed)

        val startTime = System.currentTimeMillis()

        // 加载 Bitmap 到 TensorImage (它会处理从 ARGB_8888 到模型所需格式的转换，例如 RGB UINT8)
        inputTensorImage.load(bitmap)

        // 应用预处理 (如 Resize)
        val processedTensorImage = imageProcessor.process(inputTensorImage)

        Log.d(
            TAG, "Input tensor buffer size: ${processedTensorImage.buffer.capacity()}, " +
                    "width: ${processedTensorImage.width}, height: ${processedTensorImage.height}, " +
                    "colorSpaceType: ${processedTensorImage.colorSpaceType}, " + // 检查颜色空间是否正确 (通常是 RGB)
                    "dataType: ${processedTensorImage.dataType}"
        )


        // 准备输入 (只有一个输入)
        val inputs = arrayOf<Any>(processedTensorImage.buffer)

        // 准备输出 Map
        // **重要**: 这里的索引 (0, 1, 2, 3) 必须与你的模型在 Netron 中显示的输出张量的实际顺序一致！
        val outputs = mutableMapOf<Int, Any>()
        outputs[0] = outputScore1Buffer.buffer.rewind()    // 假设 output_1 是索引 0
        outputs[1] = outputKeypoints1Buffer.buffer.rewind() // 假设 output_2 是索引 1
        outputs[2] = outputScore2Buffer.buffer.rewind()    // 假设 output_3 是索引 2
        outputs[3] = outputKeypoints2Buffer.buffer.rewind() // 假设 output_4 是索引 3

        // 执行推理
        interpreter.runForMultipleInputsOutputs(inputs, outputs)

        val inferenceTime = System.currentTimeMillis() - startTime

        // 解析输出
        val score1 = outputScore1Buffer.floatArray[0]
        val keypoints1Array = outputKeypoints1Buffer.floatArray
        val score2 = outputScore2Buffer.floatArray[0]
        val keypoints2Array = outputKeypoints2Buffer.floatArray

        Log.d(TAG, "Score1: $score1, Score2: $score2")

        val keypointsList1 = mutableListOf<Keypoint>()
        for (i in 0 until KEYPOINT_COUNT) {
            val baseIndex = i * KEYPOINT_DIMS
            if ((baseIndex + 2) < keypoints1Array.size) {
                keypointsList1.add(
                    Keypoint(
                        keypoints1Array[baseIndex],
                        keypoints1Array[baseIndex + 1],
                        keypoints1Array[baseIndex + 2],
                        i
                    )
                )
            } else {
                Log.w(TAG, "Keypoints1 array size smaller than expected for index $i.")
                break
            }
        }

        val keypointsList2 = mutableListOf<Keypoint>()
        for (i in 0 until KEYPOINT_COUNT) {
            val baseIndex = i * KEYPOINT_DIMS
            if ((baseIndex + 2) < keypoints2Array.size) {
                keypointsList2.add(
                    Keypoint(
                        keypoints2Array[baseIndex]/224,
                        keypoints2Array[baseIndex + 1]/224,
                        keypoints2Array[baseIndex + 2]/224,
                        i
                    )
                )
            } else {
                Log.w(TAG, "Keypoints2 array size smaller than expected for index $i.")
                break
            }
        }

        Log.d(
            TAG, "检测完成，耗时: $inferenceTime ms, " +
                    "Keypoints1: ${keypointsList1.size}, Keypoints2: ${keypointsList2.size}"
        )

        return DetectionResult(
            keypointsList2,
            inferenceTime,
            deviceUsed
        )
    }

    /**
     * 释放资源
     */
    fun close() {
        interpreter.close()
    }
}
