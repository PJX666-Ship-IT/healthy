package com.itcast.module_health

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Button
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import org.json.JSONArray
import java.util.Random

class CallActivity : Activity() {

    private lateinit var spContact: SharedPreferences
    private lateinit var spUser: SharedPreferences

    private val handler = Handler(Looper.getMainLooper())
    private var phoneList = mutableListOf<String>()
    private var currentCallIndex = 0
    private val CALL_DELAY = 15000 // 15秒

    private lateinit var container: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)

    spContact = getSharedPreferences(AppPrefs.CONTACT_DB, MODE_PRIVATE)
    spUser = getSharedPreferences(AppPrefs.USER_DB, MODE_PRIVATE)

        container = findViewById(R.id.phone_list_container)

        val etPhone = findViewById<EditText>(R.id.et_phone)
        val btnAdd = findViewById<Button>(R.id.btn_add)
        val btnCallAll = findViewById<Button>(R.id.btn_call_all)
        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        loadPhoneList() // 加载联系人

        btnAdd.setOnClickListener {
            val inputPhone = etPhone.text.toString().trim()
            // 🔥 取出你注册时保存的本机号码（用于判断不能加自己）
            val registerPhone = spUser.getString("reg_phone", "") ?: ""

            if (phoneList.size >= 5) {
                Toast.makeText(this, "最多只能添加5个紧急联系人", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isValidPhone(inputPhone)) {
                Toast.makeText(this, "请输入有效的11位手机号", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // 🔥 不能添加自己的注册手机号
            if (inputPhone == registerPhone) {
                Toast.makeText(this, "不能添加自己的注册手机号", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (phoneList.contains(inputPhone)) {
                Toast.makeText(this, "该号码已添加", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            phoneList.add(inputPhone)
            savePhoneList()
            refreshPhoneList()
            etPhone.setText("")
            Toast.makeText(this, "添加成功", Toast.LENGTH_SHORT).show()
        }

        btnCallAll.setOnClickListener {
            if (phoneList.isEmpty()) {
                Toast.makeText(this, "请先添加联系人", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            currentCallIndex = 0
            startCallLoop()
        }
    }

    // 依次循环拨号
    private fun startCallLoop() {
        if (currentCallIndex >= phoneList.size) {
            call120()
            return
        }
        val number = phoneList[currentCallIndex]
        callNumber(number)
        Toast.makeText(this, "正在呼叫：$number", Toast.LENGTH_SHORT).show()

        handler.postDelayed({
            currentCallIndex++
            startCallLoop()
        }, CALL_DELAY.toLong())
    }

    // 单号码拨号
    private fun callSingle(number: String) {
        callNumber(number)
    }

    // 自动拨打120
    private fun call120() {
        callNumber("120")
        Toast.makeText(this, "无人接听，已自动拨打 120", Toast.LENGTH_LONG).show()
    }

    // 拨号核心方法
    private fun callNumber(phone: String) {
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone"))
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startActivity(intent)
        } else {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), 200)
        }
    }

    // 11位手机号校验
    private fun isValidPhone(phone: String): Boolean {
        return phone.length == 11 && phone.startsWith("1") && phone.matches(Regex("^1[3-9]\\d{9}$"))
    }

    // ==============================================
    // 🔥 修复：用 JSON 保存列表，不乱序、不丢数据
    // ==============================================
    private fun savePhoneList() {
        val json = JSONArray(phoneList).toString()
        spContact.edit().putString("phone_list_json", json).apply()
    }

    private fun loadPhoneList() {
        val json = spContact.getString("phone_list_json", "[]")
        val array = JSONArray(json)
        phoneList.clear()
        for (i in 0 until array.length()) {
            phoneList.add(array.getString(i))
        }
        refreshPhoneList()
    }

    // 刷新列表UI
    private fun refreshPhoneList() {
        container.removeAllViews()
        for (index in phoneList.indices) {
            val phone = phoneList[index]

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                110
            ).apply { setMargins(0, 8, 0, 8) }
            row.layoutParams = params

            // 拨号按钮
            val btnCall = Button(this)
            btnCall.text = phone
            btnCall.textSize = 19f
            btnCall.layoutParams = LinearLayout.LayoutParams(0, 110, 0.75f)
            btnCall.setOnClickListener { callSingle(phone) }

            // 删除按钮
            val btnDelete = Button(this)
            btnDelete.text = "删除"
            btnDelete.textSize = 17f
            btnDelete.setBackgroundColor(0xFFFF4444.toInt())
            btnDelete.setTextColor(0xFFFFFFFF.toInt())
            btnDelete.layoutParams = LinearLayout.LayoutParams(0, 110, 0.25f)
            btnDelete.setOnClickListener {
                showDeleteVerifyDialog(index, phone)
            }

            row.addView(btnCall)
            row.addView(btnDelete)
            container.addView(row)
        }
    }

    // 4位验证码生成
    private fun generateCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = StringBuilder()
        repeat(4) {
            code.append(chars[Random().nextInt(chars.length)])
        }
        return code.toString()
    }

    // 删除验证码确认
    private fun showDeleteVerifyDialog(index: Int, phone: String) {
        val code = generateCode()
        val input = EditText(this)
        input.hint = "请输入验证码：$code"

        AlertDialog.Builder(this)
            .setTitle("删除验证")
            .setMessage("请输入验证码以确认删除：\n$code")
            .setView(input)
            .setPositiveButton("确认删除") { _, _ ->
                val userInput = input.text.toString().trim()
                if (userInput == code) {
                    phoneList.removeAt(index)
                    savePhoneList()
                    refreshPhoneList()
                    Toast.makeText(this, "已删除：$phone", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "验证码错误", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}