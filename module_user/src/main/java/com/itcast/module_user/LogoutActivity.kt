package com.itcast.module_user

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.Toast

class LogoutActivity : Activity() {

    private lateinit var btnConfirm: Button
    private lateinit var btnCancel: Button
    private lateinit var sp: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_logout)

        btnConfirm = findViewById(R.id.btn_confirm)
        btnCancel = findViewById(R.id.btn_cancel)
        sp = getSharedPreferences("user_info", MODE_PRIVATE)

        // 取消 → 关闭页面
        btnCancel.setOnClickListener {
            finish()
        }

        // 5秒倒计时，结束后才能点击注销
        startCountDown()

        // 确认注销 → 清空所有数据
        btnConfirm.setOnClickListener {
            // 清空注册的账号密码
            sp.edit().clear().apply()

            Toast.makeText(this, "账号已成功注销", Toast.LENGTH_SHORT).show()

            // 退回登录页
            val intent = Intent(this, LoginActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    // 5秒倒计时
    private fun startCountDown() {
        object : CountDownTimer(5000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                btnConfirm.text = "请等待 ${millisUntilFinished / 1000} 秒"
            }

            override fun onFinish() {
                btnConfirm.text = "确认注销账号"
                btnConfirm.isEnabled = true
                btnConfirm.backgroundTintList = getColorStateList(R.color.red)
            }
        }.start()
    }
}