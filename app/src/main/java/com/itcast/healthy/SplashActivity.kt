package com.itcast.healthy

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.itcast.lib_base1.AppPrefs
import com.itcast.module_user.LoginActivity

class SplashActivity : Activity() {

    private lateinit var tvTip: TextView
    private lateinit var sp: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var countdown = 6

    @SuppressLint("SuspiciousIndentation")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        tvTip = findViewById(R.id.tv_tip)
        sp = getSharedPreferences(AppPrefs.APP_CONFIG, MODE_PRIVATE)

        // 集中申请所有关键权限（包括精确闹钟），并显示国产ROM设置引导
        requestAllNecessaryPermissions()

        val isFirstRun = sp.getBoolean("is_first_run", true)
        if (isFirstRun) {
            startFirstRunCountdown()
        } else {
            handler.postDelayed({ goToLogin() }, 2000)
        }
    }

    private fun requestAllNecessaryPermissions() {
        // 普通运行时权限
        val commonPermissions = mutableListOf(
            android.Manifest.permission.SEND_SMS,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.WAKE_LOCK,
            android.Manifest.permission.RECEIVE_BOOT_COMPLETED,
            android.Manifest.permission.POST_NOTIFICATIONS,
            android.Manifest.permission.ACTIVITY_RECOGNITION,
            android.Manifest.permission.BODY_SENSORS
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val notGranted = commonPermissions.filter {
                checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            if (notGranted.isNotEmpty()) {
                requestPermissions(notGranted.toTypedArray(), 1001)
            }
        }

        // 精确闹钟权限 (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "为保证准时提醒，请授予“闹钟和提醒”权限", Toast.LENGTH_LONG).show()
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (e: Exception) {
                    Log.e("SplashActivity", "无法打开精确闹钟设置", e)
                    Toast.makeText(this, "请手动前往系统设置 -> 应用 -> 健康助手 -> 权限 -> 闹钟和提醒 中开启", Toast.LENGTH_LONG).show()
                }
            }
        }

        // 电池优化白名单（可选，仅引导）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    // 不自动弹出，可以在主界面再引导
                } catch (e: Exception) {
                    Log.e("SplashActivity", "无法打开电池优化设置", e)
                }
            }
        }

        // 国产手机权限引导对话框
        showDeviceSpecificPermissionGuide()
    }

    /**
     * 显示针对小米、华为等机型的权限设置引导
     * 用户拒绝也不会阻止进入登录页面
     */
    private fun showDeviceSpecificPermissionGuide() {
        AlertDialog.Builder(this)
            .setTitle("重要权限设置")
            .setMessage(
                "为确保用药提醒能准时全屏弹出，请根据您的手机品牌完成以下设置：\n\n" +
                        "• 小米：设置 → 应用管理 → 健康助手 → 开启“悬浮通知”和“锁屏通知”\n" +
                        "• 华为：设置 → 应用 → 应用启动管理 → 健康助手 → 允许关联启动；同时开启“锁屏通知”\n" +
                        "• 其他品牌：设置 → 应用 → 健康助手 → 通知 → 打开所有通知选项\n\n" +
                        "是否现在去设置？"
            )
            .setPositiveButton("去设置") { _, _ ->
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    // 打开设置主页作为降级
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .setNegativeButton("稍后", null)
            .show()
    }

    private fun startFirstRunCountdown() {
        sp.edit().putBoolean("is_first_run", false).apply()
        val runnable = object : Runnable {
            override fun run() {
                tvTip.text = "首次启动，$countdown 秒后进入登录页面"
                countdown--
                if (countdown >= 0) {
                    handler.postDelayed(this, 1000)
                } else {
                    goToLogin()
                }
            }
        }
        handler.post(runnable)
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val denied = permissions.zip(grantResults.toList())
                .filter { it.second != android.content.pm.PackageManager.PERMISSION_GRANTED }
                .map { it.first }
            if (denied.isNotEmpty()) {
                Log.w("SplashActivity", "以下权限被拒绝: ${denied.joinToString(",")}")
                Toast.makeText(this, "关键权限被拒绝，部分功能可能受限", Toast.LENGTH_LONG).show()
            }
        }
    }
}