package com.itcast.module_health

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.ToggleButton
import java.text.SimpleDateFormat
import android.util.Log
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_remind.WeeklyReportReceiver
import com.itcast.module.health.R
import java.util.*

class DataActivity : Activity() {

    private lateinit var tvData: TextView
    private lateinit var sp: SharedPreferences          // 历史记录
    private lateinit var spSetting: SharedPreferences    // 设置
    private lateinit var spHealth: SharedPreferences     // ✅ 新增：健康数据（含用药）
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private lateinit var toggleWeeklySend: ToggleButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_data)

        tvData = findViewById(R.id.tv_data)
    sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
    spSetting = getSharedPreferences(AppPrefs.HEALTH_SETTING, MODE_PRIVATE)
    spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE) // ✅ 初始化

        toggleWeeklySend = findViewById(R.id.toggle_weekly_send)

        // 加载开关状态
        val enabled = spSetting.getBoolean("weekly_send_enabled", false)
        toggleWeeklySend.isChecked = enabled

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_history).setOnClickListener {
            startActivity(Intent(this, HealthWeekHistoryActivity::class.java))
        }

        // 开关切换
        toggleWeeklySend.setOnCheckedChangeListener { _, isChecked ->
            spSetting.edit().putBoolean("weekly_send_enabled", isChecked).apply()
            if (isChecked) {
                setWeeklyReportAlarm()
            } else {
                cancelWeeklyReportAlarm()
            }
        }

        loadWeekData()
    }

    // =============== 核心：每周一定时发送周报 ===============
    private fun setWeeklyReportAlarm() {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, WeeklyReportReceiver::class.java)
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pi = PendingIntent.getBroadcast(this, 1001, intent, piFlags)

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis < System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 7)
            }
        }

        alarmManager.setRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            7 * 24 * 60 * 60 * 1000L,
            pi
        )
    }

    private fun cancelWeeklyReportAlarm() {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, WeeklyReportReceiver::class.java)
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pi = PendingIntent.getBroadcast(this, 1001, intent, piFlags)
        alarmManager.cancel(pi)
    }

    // =============== 加载本周数据 ===============
    private fun loadWeekData() {
        val cal = Calendar.getInstance()
        val weekData = StringBuilder()
        var hasData = false

        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        for (i in 0..6) {
            val date = dateFormat.format(cal.time)
            val record = sp.getString(date, "")

            weekData.append("📅 $date\n")
            if (record.isNullOrBlank()) {
                weekData.append("⚠️ 当天无记录\n")
            } else {
                weekData.append(record)
                hasData = true
                weekData.append(analyzeHealth(record))
            }

            // ✅ 加入用药状态（这里 spHealth 现在已经定义好了）
            val medicineStatus = spHealth.getString("medicine_$date", "none")
            if (medicineStatus != "none") {
                weekData.append("💊 用药：")
                when (medicineStatus) {
                    "normal" -> weekData.append("按时 ✅\n")
                    "late" -> weekData.append("延迟 ⚠️\n")
                    "miss" -> weekData.append("漏服 ❌\n")
                }
            }

            weekData.append("\n------------------------\n")
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        tvData.text = if (hasData) {
            weekData.append("\n📢 指标：✅正常  🔴异常").toString()
        } else {
            "📭 还没有数据记录\n\n请先去记录血压血糖~"
        }
    }

    private fun analyzeHealth(record: String): String {
        var hr = 0
        var sys = 0
        var dia = 0
        var step = 0
        var sleep = 0.0

        record.split("\n").forEach { line ->
            try {
                if (line.contains("心率")) hr = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("收缩压")) sys = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("舒张压")) dia = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("步数")) step = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("睡眠")) sleep = line.split(":").last().trim().toDoubleOrNull() ?: 0.0
            } catch (e: Exception) {
                Log.e("DataActivity", "解析健康记录出错", e)
            }
        }

        val s = StringBuilder()
        if (hr != 0) s.append("心率：$hr ${if (hr in 60..100) "✅" else "🔴"}\n")
        if (sys != 0 || dia != 0) s.append("血压：$sys/$dia ${if ((sys in 90..140) && (dia in 60..90)) "✅" else "🔴"}\n")
        if (step != 0) s.append("步数：$step ${if (step >= 5000) "✅" else "🔴"}\n")
        if (sleep != 0.0) s.append("睡眠：${sleep}h ${if (sleep >= 6) "✅" else "🔴"}\n")
        return s.toString()
    }
}