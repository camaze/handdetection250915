package com.example.handdetection

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.example.handdetection.databinding.ActivityGalleryBinding
import com.example.handdetection.model.HandDetector
import java.io.IOException

class GalleryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityGalleryBinding
    private lateinit var handDetector: HandDetector
    private var useGpu: Boolean = false
    private val PICK_IMAGE_REQUEST = 1
    private val REQUEST_STORAGE_PERMISSION = 1002
    private val TAG = "GalleryActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 获取是否使用GPU的参数
        useGpu = intent.getBooleanExtra("use_gpu", false)

        // 初始化手部检测器
        handDetector = HandDetector(this, useGpu)
        val deviceUsed = handDetector.deviceUsed
        binding.tvDevice.text = getString(R.string.device) + deviceUsed
        Log.i(TAG, "初始化完成，使用设备: $deviceUsed")

        // 返回按钮
        binding.btnBack.setOnClickListener {
            finish()
        }

        // 选择图片按钮
        binding.btnSelectImage.setOnClickListener {
            if (checkStoragePermission()) {
                openGallery()
            } else {
                requestStoragePermission()
            }
        }
    }

    /**
     * 检查存储权限
     */
    private fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * 请求存储权限
     */
    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES),
                REQUEST_STORAGE_PERMISSION
            )
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE),
                REQUEST_STORAGE_PERMISSION
            )
        }
    }

    /**
     * 打开相册选择图片
     */
    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        startActivityForResult(intent, PICK_IMAGE_REQUEST)
    }

    /**
     * 处理从相册返回的图片
     */
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            val imageUri = data.data
            try {
                // 加载并显示图片
                Glide.with(this)
                    .load(imageUri)
                    .into(binding.ivSelectedImage)

                // 获取Bitmap进行处理
                val bitmap = MediaStore.Images.Media.getBitmap(contentResolver, imageUri)
                processImage(bitmap)

            } catch (e: IOException) {
                Log.e(TAG, "图片加载失败", e)
                Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 处理选中的图片
     */
    private fun processImage(bitmap: Bitmap) {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvProcessing.visibility = View.VISIBLE

        // 在后台线程处理图片
        Thread {
            val result = handDetector.detect(bitmap)

            // 打印识别结果日志
            Log.i(TAG, "识别完成，耗时: ${result.inferenceTime}ms, 关键点数量: ${result.keypoints.size}")
            result.keypoints.forEachIndexed { index, keypoint ->
                Log.d(TAG, "关键点 $index: (${keypoint.x}, ${keypoint.y}, ${keypoint.z})")
            }

            // 在UI线程更新结果
            runOnUiThread {
                binding.progressBar.visibility = View.GONE
                binding.tvProcessing.visibility = View.GONE

                binding.tvInferenceTime.text = getString(R.string.inference_time).replace("0", result.inferenceTime.toString())
                binding.tvKeypointCount.text = getString(R.string.keypoint_count).replace("0", result.keypoints.size.toString())

                // 绘制关键点
                binding.overlay.setKeypoints(result.keypoints, bitmap.width, bitmap.height)
                binding.overlay.invalidate()
            }
        }.start()
    }

    /**
     * 权限请求结果处理
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openGallery()
            } else {
                Toast.makeText(
                    this,
                    "需要存储权限才能访问相册",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handDetector.close()
    }
}
