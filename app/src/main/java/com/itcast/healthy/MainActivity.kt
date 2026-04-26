package com.itcast.healthy

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.itcast.module_health.CallActivity
import com.itcast.module_health.DataActivity
import com.itcast.module_health.DoctorAdviceActivity
import com.itcast.module_health.RecordActivity
import com.itcast.module_medicine.MedicineActivity
import com.itcast.module_user.UserActivity

class MainActivity : Activity() {
    private lateinit var floatAiBtn: View
    private var lastX = 0f
    private var lastY = 0f
    private var screenWidth = 0
    private var screenHeight = 0

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 请求通知权限 (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        // 获取屏幕宽高
        val display = windowManager.defaultDisplay
        val size = android.graphics.Point()
        display.getSize(size)
        screenWidth = size.x
        screenHeight = size.y

        // ====================== 可拖动 AI 悬浮球（已修复报错） ======================
        val rootView = findViewById<FrameLayout>(android.R.id.content)
        floatAiBtn = Button(this).apply {
            text = "🤖"
            textSize = 22f
            setBackgroundColor(0xFF64B5F6.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            isClickable = true
            isEnabled = true

            layoutParams = FrameLayout.LayoutParams(120, 120).apply {
                marginStart = 30
                topMargin = 300
            }

            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, 60f)
                }
            }
        }
        rootView.addView(floatAiBtn)

        // 拖动逻辑
        // 替换你原来的 floatAiBtn.setOnTouchListener
        floatAiBtn.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    // 记录按下的时间和位置，用于判断是否是点击
                    v.tag = Pair(System.currentTimeMillis(), event.rawX to event.rawY)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    // 只有移动距离超过阈值才视为拖动
                    if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
                        val left = (v.left + dx).toInt()
                        val top = (v.top + dy).toInt()
                        val right = left + v.width
                        val bottom = top + v.height

                        if (left > 0 && right < screenWidth && top > 0 && bottom < screenHeight) {
                            v.layout(left, top, right, bottom)
                        }
                        lastX = event.rawX
                        lastY = event.rawY
                    }
                }
            }
            // 不消费事件，让系统继续传递给 onClick
            false
        }

        // 点击跳转 AI 页面
        floatAiBtn.setOnClickListener {
            startActivity(Intent(this, AIActivity::class.java))
        }
        // ========================================================================

        // 用药提醒
        findViewById<Button>(R.id.btn_medicine).setOnClickListener {
            startActivity(Intent(this, MedicineActivity::class.java))
        }
        // 血压血糖记录
        findViewById<Button>(R.id.btn_record).setOnClickListener {
            startActivity(Intent(this, RecordActivity::class.java))
        }
        // 一键呼叫子女
        findViewById<Button>(R.id.btn_call).setOnClickListener {
            startActivity(Intent(this, CallActivity::class.java))
        }
        // 健康数据
        findViewById<Button>(R.id.btn_data).setOnClickListener {
            startActivity(Intent(this, DataActivity::class.java))
        }
        // 计步运动
        findViewById<Button>(R.id.btn_step).setOnClickListener {
            startActivity(Intent(this, StepActivity::class.java))
        }
        // 睡眠监测
        findViewById<Button>(R.id.btn_sleep).setOnClickListener {
            startActivity(Intent(this, SleepActivity::class.java))
        }
        // 个人中心
        findViewById<Button>(R.id.btn_user).setOnClickListener {
            startActivity(Intent(this, UserActivity::class.java))
        }
        // 设置
        findViewById<Button>(R.id.btn_setting).setOnClickListener {
            startActivity(Intent(this, SettingActivity::class.java))
        }
        findViewById<Button>(R.id.btn_doctor_advice).setOnClickListener {
            startActivity(Intent(this, DoctorAdviceActivity::class.java))
        }
    }
}