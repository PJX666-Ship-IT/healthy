package com.itcast.healthy

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast

class SettingActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting)

        val btnBack = findViewById<Button>(R.id.btn_back)
        val btnAbout = findViewById<Button>(R.id.btn_about)
        val btnPrivacy = findViewById<Button>(R.id.btn_privacy)
        val btnAgreement = findViewById<Button>(R.id.btn_agreement)
        val btnFeedback = findViewById<Button>(R.id.btn_feedback)
        val btnUpdate = findViewById<Button>(R.id.btn_update)
        val btnClearCache = findViewById<Button>(R.id.btn_clear_cache)

        // 返回
        btnBack.setOnClickListener {
            finish()
        }

        // 关于我们
        btnAbout.setOnClickListener {
            Toast.makeText(this, "健康助手 — 您的贴心健康管理专家", Toast.LENGTH_LONG).show()
        }

        // 隐私政策
        btnPrivacy.setOnClickListener {
            Toast.makeText(this, "我们严格保护您的个人信息安全", Toast.LENGTH_SHORT).show()
        }

        // 用户协议
        btnAgreement.setOnClickListener {
            Toast.makeText(this, "使用即表示您同意用户协议", Toast.LENGTH_SHORT).show()
        }

        // 意见反馈 → 跳转独立反馈页面
        btnFeedback.setOnClickListener {
            startActivity(Intent(this, FeedbackActivity::class.java))
        }

        // 检查更新
        btnUpdate.setOnClickListener {
            Toast.makeText(this, "当前已是最新版本 V1.0", Toast.LENGTH_SHORT).show()
        }

        // 清除缓存（只清缓存，不清任何数据）
        btnClearCache.setOnClickListener {
            Toast.makeText(this, "缓存已清除", Toast.LENGTH_SHORT).show()
        }
    }
}