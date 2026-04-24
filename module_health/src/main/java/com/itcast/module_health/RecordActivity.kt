package com.itcast.module_health

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class RecordActivity : Activity() {

    private lateinit var sp: SharedPreferences
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_record)

    sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)

        val btnBack = findViewById<Button>(R.id.btn_back)
        val btnHistory = findViewById<Button>(R.id.btn_history)
        val etHigh = findViewById<EditText>(R.id.et_high_pressure)
        val etLow = findViewById<EditText>(R.id.et_low_pressure)
        val etSugar = findViewById<EditText>(R.id.et_blood_sugar)
        val btnSave = findViewById<Button>(R.id.btn_save)
        val tvResult = findViewById<TextView>(R.id.tv_result)

        btnBack.setOnClickListener { finish() }

        // 进入历史记录
        btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        btnSave.setOnClickListener {
            val highStr = etHigh.text.toString().trim()
            val lowStr = etLow.text.toString().trim()
            val sugarStr = etSugar.text.toString().trim()

            if (highStr.isBlank() || lowStr.isBlank() || sugarStr.isBlank()) {
                Toast.makeText(this, "请填写完整数据！", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val high = highStr.toIntOrNull() ?: 0
            val low = lowStr.toIntOrNull() ?: 0
            val sugar = sugarStr.toFloatOrNull() ?: 0f

            val date = dateFormat.format(Date())
            val time = timeFormat.format(Date())

            // 异常判断
            val highErr = (high > 140 || high < 90)
            val lowErr = (low > 90 || low < 60)
            val sugarErr = (sugar > 7.0 || sugar < 3.9)

            val highTip = if (highErr) "【异常】" else ""
            val lowTip = if (lowErr) "【异常】" else ""
            val sugarTip = if (sugarErr) "【异常】" else ""

            val record = """
                日期：$date
                时间：$time
                收缩压：$high $highTip
                舒张压：$low $lowTip
                血糖：$sugar $sugarTip
                ------------------------
            """.trimIndent()

            val old = sp.getString(date, "")
            val all = "$old\n$record".trim()

            sp.edit().putString(date, all).apply()

            tvResult.text = "✅ 保存成功！"
            etHigh.text.clear()
            etLow.text.clear()
            etSugar.text.clear()
            Toast.makeText(this, "已保存到历史记录", Toast.LENGTH_SHORT).show()
        }
    }
}