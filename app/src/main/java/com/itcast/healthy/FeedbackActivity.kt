package com.itcast.healthy

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class FeedbackActivity : Activity() {

    private lateinit var etContent: EditText
    private lateinit var etEmail: EditText

    // 🔥 已改成你要的开发者邮箱
    private val receiveEmail = "2723368719@qq.com"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feedback)

        etContent = findViewById(R.id.et_content)
        etEmail = findViewById(R.id.et_email)
        val btnBack = findViewById<Button>(R.id.btn_back)
        val btnSubmit = findViewById<Button>(R.id.btn_submit)

        btnBack.setOnClickListener { finish() }

        // 提交：调用系统邮箱发送
        btnSubmit.setOnClickListener {
            val content = etContent.text.toString().trim()
            val userEmail = etEmail.text.toString().trim()

            if (content.isEmpty()) {
                Toast.makeText(this, "请输入反馈内容", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (userEmail.isEmpty() || !userEmail.contains("@")) {
                Toast.makeText(this, "请输入正确邮箱", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 调用系统邮箱发送
            sendEmailBySystem(
                userEmail = userEmail,
                content = content
            )
        }
    }

    // 调用手机自带邮箱发送
    private fun sendEmailBySystem(userEmail: String, content: String) {
        val emailIntent = Intent(Intent.ACTION_SEND)

        // 收件人 = 你的开发者邮箱
        emailIntent.putExtra(Intent.EXTRA_EMAIL, arrayOf(receiveEmail))
        // 标题
        emailIntent.putExtra(Intent.EXTRA_SUBJECT, "健康APP用户反馈")
        // 内容
        val body = """
            用户联系邮箱：$userEmail
            反馈内容：
            $content
        """.trimIndent()
        emailIntent.putExtra(Intent.EXTRA_TEXT, body)

        emailIntent.type = "message/rfc822"

        try {
            startActivity(Intent.createChooser(emailIntent, "选择邮箱发送"))
            Toast.makeText(this, "请选择邮箱完成发送", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            android.util.Log.e("FeedbackActivity", "启动邮箱失败", e)
            Toast.makeText(this, "您未安装邮箱APP", Toast.LENGTH_SHORT).show()
        }
    }
}