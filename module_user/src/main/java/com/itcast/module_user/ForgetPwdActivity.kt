package com.itcast.module_user

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs

class ForgetPwdActivity : Activity() {
    private lateinit var sp: SharedPreferences
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forget_pwd)
    sp = getSharedPreferences(AppPrefs.USER_DB, MODE_PRIVATE)

        val btnBack = findViewById<Button>(R.id.btn_back)
        val etPhone = findViewById<EditText>(R.id.et_phone)
        val etCode = findViewById<EditText>(R.id.et_code)
        val etNewPwd = findViewById<EditText>(R.id.et_new_pwd)
        val etConfirmPwd = findViewById<EditText>(R.id.et_confirm_pwd)
        val btnReset = findViewById<Button>(R.id.btn_reset_pwd)

        btnBack.setOnClickListener { finish() }

        findViewById<Button>(R.id.btn_get_code).setOnClickListener {
            val phone = etPhone.text.toString().trim()
            if (phone.isEmpty()) {
                Toast.makeText(this, "请输入手机号", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Toast.makeText(this, "验证码：123456", Toast.LENGTH_SHORT).show()
        }

        btnReset.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            val code = etCode.text.toString().trim()
            val pwd = etNewPwd.text.toString().trim()
            val confirmPwd = etConfirmPwd.text.toString().trim()

            // 1. 不能为空
            if (phone.isEmpty() || code.isEmpty() || pwd.isEmpty() || confirmPwd.isEmpty()) {
                Toast.makeText(this, "请填写完整信息", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 2. 判断是否注册
            if (phone != sp.getString("reg_phone", "")) {
                Toast.makeText(this, "该手机号未注册", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 3. 验证码
            if (code != "123456") {
                Toast.makeText(this, "验证码错误", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 4. 密码格式
            if (pwd != confirmPwd || pwd.length < 6) {
                Toast.makeText(this, "两次密码不一致或长度小于6位", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // ✅ 重置新密码
            sp.edit().putString("reg_pwd", pwd).apply()
            Toast.makeText(this, "重置成功，请使用新密码登录", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}