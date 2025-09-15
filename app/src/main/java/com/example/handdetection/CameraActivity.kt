package com.example.handdetection

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.handdetection.databinding.ActivityCameraBinding
import com.example.handdetection.model.HandDetector
import com.example.handdetection.util.ImageUtils
import com.example.handdetection.util.RenderScriptManager
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCameraBinding
    private lateinit var cameraExecutor: ExecutorService
    private var handDetector: HandDetector? = null
    private var useGpu: Boolean = false
    private var deviceUsed: String? = null
    private lateinit var renderScriptManager: RenderScriptManager

    // 权限请求码
    private val REQUEST_CAMERA_PERMISSION = 1001
    private val TAG = "CameraActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCameraBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 获取是否使用GPU的参数
        useGpu = intent.getBooleanExtra("use_gpu", false)

        // 初始化RenderScript
        renderScriptManager = RenderScriptManager(this)

        // 初始化相机执行器
        cameraExecutor = Executors.newSingleThreadExecutor()

        // 返回按钮
        binding.btnBack.setOnClickListener {
            finish()
        }

        // 检查相机权限
        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.CAMERA),
                REQUEST_CAMERA_PERMISSION
            )
        }

        // 初始化手部检测器
        handDetector = HandDetector(this, useGpu)
        deviceUsed = handDetector?.deviceUsed
        binding.tvDevice.text = getString(R.string.device) + deviceUsed
        Log.i(TAG, "初始化完成，使用设备: $deviceUsed")
    }

    /**
     * 启动相机预览和分析
     */
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()

            // 预览设置
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
                }

            // 图像分析器
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor) { imageProxy ->
                        processImageProxy(imageProxy)
                    }
                }

            // 选择后置摄像头
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                // 解绑所有先前的用例
                cameraProvider.unbindAll()

                // 绑定相机和用例
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageAnalyzer
                )

            } catch (exc: Exception) {
                Log.e(TAG, "相机绑定失败", exc)
                Toast.makeText(this, "相机启动失败", Toast.LENGTH_SHORT).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * 处理相机图像
     */
    private fun processImageProxy(imageProxy: ImageProxy) {
        // 将ImageProxy转换为Bitmap
        var bitmap = ImageUtils.imageToBitmap(imageProxy.image!!, renderScriptManager.renderScript) ?: run {
            imageProxy.close()
            return
        }

//        val modelInputWidth = 256  // 替换为步骤1中获取的宽度
//        val modelInputHeight = 256 // 替换为步骤1中获取的高度
//        val resizedBitmap = Bitmap.createScaledBitmap(
//            bitmap,
//            modelInputWidth,
//            modelInputHeight,
//            true // 保持缩放质量
//        )

        // 镜像处理（前置摄像头需要，后置摄像头可根据需要调整）
        val mirroredBitmap = ImageUtils.mirrorBitmap(bitmap)
        Log.i("TFLiteInput", "Bitmap width: ${mirroredBitmap.width}, height: ${mirroredBitmap.height}, config: ${mirroredBitmap.config}")
        // 检测手部关键点
        val result = handDetector?.detect(mirroredBitmap)

        // 在UI线程更新结果
        runOnUiThread {
            result?.let {
                binding.tvInferenceTime.text = getString(R.string.inference_time).replace("0", it.inferenceTime.toString())
                binding.tvKeypointCount.text = getString(R.string.keypoint_count).replace("0", it.keypoints.size.toString())

                // 绘制关键点
                binding.overlay.setKeypoints(it.keypoints, bitmap.width, bitmap.height)
                binding.overlay.invalidate()
            }
        }

        // 关闭图像代理
        imageProxy.close()
    }

    /**
     * 检查权限是否已授予
     */
    private fun allPermissionsGranted() = ContextCompat.checkSelfPermission(
        baseContext,
        android.Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    /**
     * 权限请求结果处理
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (allPermissionsGranted()) {
                startCamera()
            } else {
                Toast.makeText(
                    this,
                    "需要相机权限才能使用此功能",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        handDetector?.close()
        renderScriptManager.destroy()
    }
}
