package com.example.handdetection

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.handdetection.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private var useGpu = false
    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // GPU/CPU切换
        binding.gpuSwitch.setOnCheckedChangeListener { _, isChecked ->
            useGpu = isChecked
            val device = if (isChecked) "GPU" else "CPU"
            Toast.makeText(this, "将使用 $device 进行推理", Toast.LENGTH_SHORT).show()
            Log.i(TAG, "推理设备切换为: $device")
        }

        // 相机识别按钮
        binding.btnCamera.setOnClickListener {
            val intent = Intent(this, CameraActivity::class.java)
            intent.putExtra("use_gpu", useGpu)
            startActivity(intent)
        }

        // 相册识别按钮
        binding.btnGallery.setOnClickListener {
            val intent = Intent(this, GalleryActivity::class.java)
            intent.putExtra("use_gpu", useGpu)
            startActivity(intent)
        }
    }
}
