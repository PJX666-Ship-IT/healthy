package com.itcast.healthy

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_remind.StepCheckReceiver
import java.text.SimpleDateFormat
import java.util.*

class StepActivity : Activity() {

    private lateinit var tvStep: TextView
    private lateinit var tvTip: TextView
    private var todayStep = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_step)

        tvStep = findViewById(R.id.tv_step)
        tvTip = findViewById(R.id.tv_tip) // 对应你的布局ID

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        // 1️⃣ 动态请求身体活动权限（Android 10+ 必须，否则传感器无数据）
        requestActivityRecognitionPermission()

        // 启动后台计步服务（退出APP也能计步）
        startService(Intent(this, StepBackgroundService::class.java))

        setDailyCheckAlarm()
    }

    override fun onResume() {
        super.onResume()
        loadTodayStep() // 每次打开页面都刷新最新步数
    }

    // 读取后台服务写入的当日步数
    private fun loadTodayStep() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val sp = getSharedPreferences("health_data", Context.MODE_PRIVATE)
        todayStep = sp.getInt("step_$today", 0)
        tvStep.text = todayStep.toString()
        updateTip()
    }

    private fun updateTip() {
        tvTip.text = if (todayStep < 5000) {
            "步数较少，建议多走动"
        } else {
            "运动量良好！"
        }
        tvTip.setTextColor(if (todayStep < 5000) 0xFFFF4444.toInt() else 0xFF4CAF50.toInt())
    }

    // 18:00 定时检查步数（触发 StepCheckReceiver）
    private fun setDailyCheckAlarm() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1) // 若今天18点已过，设为明天
            }
        }
        val intent = Intent(this, StepCheckReceiver::class.java)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pending = PendingIntent.getBroadcast(this, 1003, intent, pendingFlags)
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        alarm.setRepeating(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, AlarmManager.INTERVAL_DAY, pending)
    }

    // ---------- 权限请求逻辑 ----------
    private fun requestActivityRecognitionPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                != PackageManager.PERMISSION_GRANTED
            ) {
                // 如果没有权限，则向用户申请（请求码 100）
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.ACTIVITY_RECOGNITION),
                    100
                )
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            100 -> {
                if (grantResults.isNotEmpty() &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED
                ) {
                    // 权限已允许，传感器可以工作（服务已在运行，无需额外操作）
                } else {
                    // 用户拒绝，可给出提示（例如 Toast）
                    // Toast.makeText(this, "需要身体活动权限才能记录步数", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}