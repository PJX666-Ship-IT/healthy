package com.itcast.healthy

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import com.itcast.module_user.LoginActivity

class SplashActivity : Activity() {

    private lateinit var sp: SharedPreferences
    private var isWaitingForSystemSetting = false      // 正在等待从系统设置返回
    private var isFinishing = false                     // 防止重复跳转登录

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        sp = getSharedPreferences(AppPrefs.APP_CONFIG, MODE_PRIVATE)

        // 开始权限流程，最终会在合适的时机调用 goToLogin()
        processPermissionsAndProceed()
    }

    override fun onResume() {
        super.onResume()
        // 从系统设置页返回（例如精确闹钟设置或应用详情设置）
        if (isWaitingForSystemSetting) {
            isWaitingForSystemSetting = false
            // 继续权限流程（可能会显示对话框）
            processPermissionsAndProceed()
        }
    }

    /**
     * 核心流程：检查并处理所有权限引导，完成后跳转登录
     */
    private fun processPermissionsAndProceed() {
        // 1. 先请求普通运行时权限（非阻塞，直接请求）
        requestCommonPermissions()

        // 2. 处理精确闹钟权限（需要跳转系统设置，会中断流程）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "为保证准时提醒，请授予“闹钟和提醒”权限", Toast.LENGTH_LONG).show()
                isWaitingForSystemSetting = true
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (e: Exception) {
                    Log.e("SplashActivity", "无法打开精确闹钟设置", e)
                    Toast.makeText(this, "请手动前往系统设置 -> 应用 -> 健康助手 -> 权限 -> 闹钟和提醒 中开启", Toast.LENGTH_LONG).show()
                    isWaitingForSystemSetting = false
                    // 打开失败，直接继续下一步
                    showDeviceGuideThenProceed()
                }
                return
            }
        }

        // 3. 精确闹钟权限已授权（或无需求），显示国产手机权限引导对话框
        showDeviceGuideThenProceed()
    }

    /**
     * 申请普通运行时权限（直接通过系统对话框，不阻塞流程）
     */
    private fun requestCommonPermissions() {
        val commonPermissions = mutableListOf(
            android.Manifest.permission.SEND_SMS,
            android.Manifest.permission.READ_PHONE_STATE,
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
    }

    /**
     * 显示国产手机权限引导对话框，对话框关闭后进入登录页
     * 如果用户点击“去设置”，会跳转应用详情设置，并在返回后重新显示该对话框
     */
    private fun showDeviceGuideThenProceed() {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("重要权限设置")
            .setMessage(
                "为确保用药提醒能准时全屏弹出，请根据您的手机品牌完成以下设置：\n\n" +
                        "• 小米：设置 → 应用管理 → 健康助手 → 开启“悬浮通知”和“锁屏通知”\n" +
                        "• 华为：设置 → 应用 → 应用启动管理 → 健康助手 → 允许关联启动；同时开启“锁屏通知”\n" +
                        "• 其他品牌：设置 → 应用 → 健康助手 → 通知 → 打开所有通知选项\n\n" +
                        "是否现在去设置？"
            )
            .setPositiveButton("去设置") { _, _ ->
                // 跳转应用详情设置，并等待返回后重新显示对话框
                isWaitingForSystemSetting = true
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
                // 注意：对话框在点击按钮后会自动 dismiss，但我们需要它不要自动关闭？
                // 系统对话框点击按钮后会关闭，所以我们需要在 onResume 中再次显示该对话框
            }
            .setNegativeButton("稍后") { _, _ ->
                // 用户选择稍后，直接进入登录页
                goToLogin()
            }
            .setCancelable(false)   // 禁止通过返回键关闭，用户必须选择
            .show()

        // 如果对话框因为“去设置”以外的原因消失（如系统杀死），不做处理
        // 主要依靠“稍后”按钮触发跳转，或者在从设置返回后重新显示
    }

    private fun goToLogin() {
        if (isFinishing) return
        isFinishing = true
        sp.edit().putBoolean("is_first_run", false).apply()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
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