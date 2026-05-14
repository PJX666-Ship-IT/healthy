package com.itcast.module_user

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import java.util.regex.Pattern

class RegisterActivity : Activity() {
    private lateinit var sp: SharedPreferences
    // 严格国内11位手机号正则
    private val phoneRegex = "^1[3-9]\\d{9}$"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
    sp = getSharedPreferences(AppPrefs.USER_DB, MODE_PRIVATE)

        val etPhone = findViewById<EditText>(R.id.et_phone)
        val etCode = findViewById<EditText>(R.id.et_code)
        val etPwd = findViewById<EditText>(R.id.et_pwd)
        val btnGetCode = findViewById<Button>(R.id.btn_get_code)
        val btnRegister = findViewById<Button>(R.id.btn_register)
        val btnCancel = findViewById<Button>(R.id.btn_cancel)

        btnCancel.setOnClickListener { finish() }

        // 获取验证码
        btnGetCode.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            if (!Pattern.matches(phoneRegex, phone)) {
                Toast.makeText(this, "请输入正确的11位手机号", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnGetCode.isEnabled = false
            object : CountDownTimer(60000, 1000) {
                override fun onTick(m: Long) {
                    btnGetCode.text = "${m / 1000}秒后重发"
                }
                override fun onFinish() {
                    btnGetCode.isEnabled = true
                    btnGetCode.text = "获取验证码"
                }
            }.start()
            Toast.makeText(this, "验证码：123456", Toast.LENGTH_LONG).show()
        }

        // 注册
        btnRegister.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            val code = etCode.text.toString().trim()
            val pwd = etPwd.text.toString().trim()

            // 手机号格式校验
            if (!Pattern.matches(phoneRegex, phone)) {
                Toast.makeText(this, "请输入正确的11位手机号", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // 验证码
            if (code != "123456") {
                Toast.makeText(this, "验证码错误", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // 密码长度
            if (pwd.length < 6) {
                Toast.makeText(this, "密码至少6位", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // 判断是否已经注册过
            val savedPhone = sp.getString("user_phone", "")
            if (savedPhone == phone) {
                Toast.makeText(this, "该手机号已注册，请勿重复注册", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // ======================
            // 关键：永久保存手机号，后期打电话、亲情服务专用
            // ======================
            sp.edit()
                .putString("reg_phone", phone)   // 登录账号用
                .putString("user_phone", phone)  // 【独立保存】拨打电话、业务使用
                .putString("reg_pwd", pwd)
                .apply()

            Toast.makeText(this, "注册成功，手机号已本地保存", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}