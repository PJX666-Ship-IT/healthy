package com.itcast.module_user

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs

class LoginActivity : Activity() {
    private lateinit var sp: SharedPreferences
    private lateinit var cbAgreement: CheckBox
    private lateinit var tvAgreementText: TextView
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        sp = getSharedPreferences(AppPrefs.USER_DB, MODE_PRIVATE)

        val etUser = findViewById<EditText>(R.id.et_user)
        val etPwd = findViewById<EditText>(R.id.et_pwd)
        val cbRemember = findViewById<CheckBox>(R.id.cb_remember)
        cbAgreement = findViewById<CheckBox>(R.id.cb_agreement)
        tvAgreementText = findViewById<TextView>(R.id.tv_agreement_text)

        val btnLogin = findViewById<Button>(R.id.btn_login)
        val btnReg = findViewById<Button>(R.id.btn_reg)
        val tvForget = findViewById<TextView>(R.id.tv_forget)

        val firstSp = getSharedPreferences(AppPrefs.APP_CONFIG, MODE_PRIVATE)
        if (firstSp.getBoolean("is_first_open", true)) {
            showAgreementDialog()
        }

        tvAgreementText.setOnClickListener {
            showAgreementDialog()
        }

        // 🔥 修复：不直接引用 MainActivity
        if (sp.getBoolean("is_login", false)) {
            jumpToMain()
            return
        }

        if (sp.getBoolean("remember", false)) {
            etUser.setText(sp.getString("phone", ""))
            cbRemember.isChecked = true
        }

        btnLogin.setOnClickListener {
            val phone = etUser.text.toString().trim()
            val pwd = etPwd.text.toString().trim()
            val regPhone = sp.getString("reg_phone", "")
            val regPwd = sp.getString("reg_pwd", "")

            if (!cbAgreement.isChecked) {
                Toast.makeText(this, "请勾选同意服务协议", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (phone.isEmpty()) {
                Toast.makeText(this, "请输入账号", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (pwd.isEmpty()) {
                Toast.makeText(this, "请输入密码", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (regPhone.isNullOrEmpty()) {
                Toast.makeText(this, "该账号未注册", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (phone == regPhone && pwd == regPwd) {
                sp.edit().putBoolean("is_login", true).apply()
                if (cbRemember.isChecked) {
                    sp.edit().putString("phone", phone).putBoolean("remember", true).apply()
                }
                Toast.makeText(this, "登录成功", Toast.LENGTH_SHORT).show()

                // 🔥 修复跳转
                jumpToMain()
            } else {
                Toast.makeText(this, "账号或密码错误", Toast.LENGTH_SHORT).show()
            }
        }

        btnReg.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        tvForget.setOnClickListener {
            startActivity(Intent(this, ForgetPwdActivity::class.java))
        }
    }

    // ==============================================
    // 🔥 核心修复：不依赖 app 模块，安全跳转
    // ==============================================
    private fun jumpToMain() {
        val intent = Intent()
        intent.setClassName(
            "com.itcast.healthy",  // 你的包名
            "com.itcast.healthy.MainActivity"
        )
        startActivity(intent)
        finish()
    }

    private fun showAgreementDialog() {
        val dialog = AlertDialog.Builder(this)
            .setView(R.layout.dialog_agreement)
            .setCancelable(false)
            .create()

        dialog.show()
        val btnConfirm = dialog.findViewById<Button>(R.id.btn_confirm)
        var countTime = 3

        val countRunnable = object : Runnable {
            override fun run() {
                countTime--
                if (countTime > 0) {
                    btnConfirm.text = "我知道了（$countTime）"
                    handler.postDelayed(this, 1000)
                } else {
                    btnConfirm.text = "我知道了"
                    btnConfirm.isEnabled = true
                }
            }
        }
        handler.post(countRunnable)

        btnConfirm.setOnClickListener {
            dialog.dismiss()
            getSharedPreferences(AppPrefs.APP_CONFIG, MODE_PRIVATE)
                .edit()
                .putBoolean("is_first_open", false)
                .apply()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}