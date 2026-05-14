package com.itcast.healthy

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.itcast.lib_remind.NightRestReceiver
import com.itcast.module_health.CallActivity
import com.itcast.module_health.DataActivity
import com.itcast.module_health.DoctorAdviceActivity
import com.itcast.module_health.RecordActivity
import com.itcast.module_medicine.MedicineActivity
import com.itcast.module_user.UserActivity
import java.util.*

class MainActivity : Activity() {
    private var touchX = 0f
    private var touchY = 0f
    private var screenWidth = 0
    private var screenHeight = 0
    private var statusBarHeight = 0

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 启动后台保活服务
        val serviceIntent = Intent(this, KeepLiveService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        // 通知权限 (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        // 获取屏幕尺寸
        val display = windowManager.defaultDisplay
        val size = android.graphics.Point()
        display.getSize(size)
        screenWidth = size.x
        screenHeight = size.y

        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        statusBarHeight = if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 0

        // 悬浮机器人
        val decorView = window.decorView as FrameLayout
        val floatRobot = TextView(this).apply {
            text = "🤖"
            textSize = 28f
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF64B5F6.toInt())
            setPadding(0, 0, 0, 0)
        }
        val lp = FrameLayout.LayoutParams(110, 110).apply {
            leftMargin = 15
            topMargin = statusBarHeight + 100
        }
        floatRobot.layoutParams = lp
        floatRobot.clipToOutline = true
        floatRobot.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        floatRobot.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchX = event.rawX
                    touchY = event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    var newX = v.x + dx
                    var newY = v.y + dy
                    newX = newX.coerceIn(0f, (screenWidth - v.width).toFloat())
                    newY = newY.coerceIn(statusBarHeight.toFloat(), (screenHeight - v.height - 100).toFloat())
                    v.x = newX
                    v.y = newY
                    touchX = event.rawX
                    touchY = event.rawY
                }
            }
            false
        }
        floatRobot.setOnClickListener {
            startActivity(Intent(this, AIActivity::class.java))
        }
        decorView.addView(floatRobot)

        // 设置夜间休息闹钟（内部已做权限检查）
        setNightRestAlarm()

        // 功能入口
        findViewById<android.widget.Button>(R.id.btn_medicine).setOnClickListener {
            startActivity(Intent(this, MedicineActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_record).setOnClickListener {
            startActivity(Intent(this, RecordActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_call).setOnClickListener {
            startActivity(Intent(this, CallActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_data).setOnClickListener {
            startActivity(Intent(this, DataActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_step).setOnClickListener {
            startActivity(Intent(this, StepActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_sleep).setOnClickListener {
            startActivity(Intent(this, SleepActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_user).setOnClickListener {
            startActivity(Intent(this, UserActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_setting).setOnClickListener {
            startActivity(Intent(this, SettingActivity::class.java))
        }
        findViewById<android.widget.Button>(R.id.btn_doctor_advice).setOnClickListener {
            startActivity(Intent(this, DoctorAdviceActivity::class.java))
        }
    }

    private fun setNightRestAlarm() {
        // 精确闹钟权限检查
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "需要“闹钟和提醒”权限才能准时休息提醒", Toast.LENGTH_LONG).show()
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                return
            }
        }

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, NightRestReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerTime = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerTime.timeInMillis, null),
                pendingIntent
            )
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, pendingIntent)
        }
    }
}