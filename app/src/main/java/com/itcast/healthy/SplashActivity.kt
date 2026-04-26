package com.itcast.healthy

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module_user.LoginActivity

class SplashActivity : Activity() {

    private lateinit var tvTip: TextView
    private lateinit var sp: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private var countdown = 8 // 首次6秒

    @SuppressLint("SuspiciousIndentation")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        tvTip = findViewById(R.id.tv_tip)
    sp = getSharedPreferences(AppPrefs.APP_CONFIG, MODE_PRIVATE)

        // 🔥 自动申请：计步 + 睡眠 + 短信 + 后台 所有权限
        requestAllNecessaryPermissions()

        val isFirstRun = sp.getBoolean("is_first_run", true)
        if (isFirstRun) {
            startFirstRunCountdown()
        } else {
            handler.postDelayed({ goToLogin() }, 2000)
        }
    }

    // 🔥 核心：申请所有能让 计步 / 睡眠 / 短信 正常工作的权限
    private fun requestAllNecessaryPermissions() {
        val permissions = mutableListOf(
            android.Manifest.permission.SEND_SMS,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.WAKE_LOCK,
            android.Manifest.permission.RECEIVE_BOOT_COMPLETED,
            android.Manifest.permission.POST_NOTIFICATIONS,
            android.Manifest.permission.ACTIVITY_RECOGNITION, // 🔥 计步必须
            android.Manifest.permission.BODY_SENSORS,         // 🔥 睡眠必须
            android.Manifest.permission.ACCESS_BACKGROUND_LOCATION // 后台
        )

        val notGranted = permissions.filter {
            checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isNotEmpty()) {
            requestPermissions(notGranted.toTypedArray(), 1001)
        }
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
            val denied = permissions.zip(grantResults.toList()).filter { it.second != android.content.pm.PackageManager.PERMISSION_GRANTED }.map { it.first }
            if (denied.isNotEmpty()) {
                // 记录并提示用户关键权限被拒绝
                android.util.Log.w("SplashActivity", "以下权限被拒绝: ${denied.joinToString(",")}")
                // 对于关键权限（发送短信/计步）建议提示用户去设置页开启
                // 这里使用 Toast 简单告知
                android.widget.Toast.makeText(this, "重要权限被拒绝，部分功能可能受限，请在设置中打开。", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
}