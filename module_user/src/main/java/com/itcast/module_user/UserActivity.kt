package com.itcast.module_user

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs

class UserActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user)
    val sp = getSharedPreferences(AppPrefs.USER_DB, MODE_PRIVATE)

        val tvUser = findViewById<TextView>(R.id.tv_username)
        val btnLogout = findViewById<Button>(R.id.btn_logout)
        val btnDelete = findViewById<Button>(R.id.btn_delete_account)

        tvUser.text = "当前账号：${sp.getString("reg_phone", "未登录")}"

        // 退出登录
        btnLogout.setOnClickListener {
            sp.edit().putBoolean("is_login", false).apply()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        // 注销账号（5秒倒计时）
        btnDelete.setOnClickListener {
            btnDelete.isEnabled = false
            object : CountDownTimer(5000, 1000) {
                override fun onTick(m:Long) { btnDelete.text = "请等待 ${m/1000} 秒" }
                override fun onFinish() {
                    btnDelete.isEnabled = true
                    btnDelete.text = "确认注销"
                    btnDelete.setOnClickListener {
                        sp.edit().clear().apply() // ✅ 清空所有数据
                        Toast.makeText(this@UserActivity, "已注销", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this@UserActivity, LoginActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK
                        startActivity(intent)
                        finish()
                    }
                }
            }.start()
        }

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
    }
}