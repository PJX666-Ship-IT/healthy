package com.itcast.module_health

import android.app.Activity
import android.app.DatePickerDialog
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Intent
import android.content.Context

class HealthWeekHistoryActivity : Activity() {

    private lateinit var tvWeekRange: TextView
    private lateinit var tvData: TextView
    private lateinit var sp: SharedPreferences
    private lateinit var spHealth: SharedPreferences // ✅ 用药数据
    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val healthSavedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // 保存了某天的数据，重新加载本周数据
            loadCurrentWeekData()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_health_week_history)

        tvWeekRange = findViewById(R.id.tv_week_range)
        tvData = findViewById(R.id.tv_data)
    sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
    spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE) // ✅ 初始化

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_choose_week).setOnClickListener { showWeekPicker() }

        loadCurrentWeekData()
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(healthSavedReceiver, IntentFilter("com.itcast.healthy.ACTION_HEALTH_SAVED"))
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(healthSavedReceiver)
        } catch (e: Exception) {
            // ignore
        }
    }

    override fun onResume() {
        super.onResume()
        // 可能从记录页返回，需要刷新本周显示
        loadCurrentWeekData()
    }

    private fun showWeekPicker() {
        val dialog = DatePickerDialog(
            this,
            { _, year, month, day ->
                calendar.set(year, month, day)
                loadCurrentWeekData()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        dialog.show()
    }

    private fun loadCurrentWeekData() {
        val cal = calendar.clone() as Calendar
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        val startDate = dateFormat.format(cal.time)
        cal.add(Calendar.DAY_OF_WEEK, 6)
        val endDate = dateFormat.format(cal.time)

        tvWeekRange.text = "$startDate ~ $endDate"
        cal.time = dateFormat.parse(startDate)!!

        val sb = StringBuilder()
        var hasData = false

        sb.append("📊 本周健康数据总览\n")
        sb.append("---------------------------\n\n")

        for (i in 0..6) {
            val date = dateFormat.format(cal.time)
            val record = sp.getString(date, "")

            sb.append("📅 $date\n")

            if (record.isNullOrBlank()) {
                sb.append("⚠️ 无记录\n")
            } else {
                sb.append(record)
                hasData = true
                val lines = record.split("\n")
                val analysis = analyzeHealth(lines)
                sb.append(analysis)
            }

            // ======================
            // ✅ 在这里同步用药记录
            // ======================
            val medicine = spHealth.getString("medicine_$date", "none")
            if (medicine != "none") {
                sb.append("💊 用药：")
                when (medicine) {
                    "normal" -> sb.append("按时服药 ✅\n")
                    "late" -> sb.append("服药延迟 ⚠️\n")
                    "miss" -> sb.append("漏服 ❌\n")
                }
                hasData = true
            }

            sb.append("\n---------------------------\n")
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        if (hasData) {
            sb.append("\n📢 本周健康总结\n")
            sb.append("---------------------------\n")
            sb.append("✅ 正常\n")
            sb.append("🔴 异常\n")
            sb.append("💊 用药状态已同步\n")
        }

        tvData.text = if (hasData) sb.toString() else "📭 该周没有数据记录"
    }

    private fun analyzeHealth(lines: List<String>): String {
        var heartRate = 0
        var systolic = 0
        var diastolic = 0
        var step = 0
        var sleep = 0.0

            for (line in lines) {
            try {
                if (line.contains("心率")) heartRate = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("收缩压")) systolic = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("舒张压")) diastolic = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("步数")) step = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (line.contains("睡眠")) sleep = line.split(":").last().trim().toDoubleOrNull() ?: 0.0
            } catch (e: Exception) {
                Log.e("HealthWeekHistory", "解析行失败", e)
            }
        }

        val tip = StringBuilder()

        if (heartRate != 0) {
            val bar = getBar(heartRate, 150)
            val status = if (heartRate in 60..100) "✅ 正常" else "🔴 异常"
            tip.append("心率：$heartRate $status\n$bar\n")
        }

        if (systolic != 0 && diastolic != 0) {
            val sysBar = getBar(systolic, 180)
            val diaBar = getBar(diastolic, 120)
            val normal = (systolic in 90..140) && (diastolic in 60..90)
            tip.append("血压：$systolic/$diastolic ${if (normal) "✅ 正常" else "🔴 异常"}\n")
            tip.append("收缩压：$sysBar\n舒张压：$diaBar\n")
        }

        if (step != 0) {
            val bar = getBar(step, 10000)
            tip.append("步数：$step ${if (step >= 5000) "✅ 正常" else "🔴 偏少"}\n$bar\n")
        }

        if (sleep != 0.0) {
            val bar = getBar((sleep * 10).toInt(), 100)
            tip.append("睡眠：${sleep}h ${if (sleep >= 6) "✅ 正常" else "🔴 不足"}\n$bar\n")
        }

        tip.append("\n💡 健康建议：\n")
        if (heartRate > 100) tip.append("• 心率偏快，多休息\n")
        if (systolic > 140 || diastolic > 90) tip.append("• 血压偏高，清淡饮食\n")
        if (step < 5000) tip.append("• 步数不足，多走动\n")
        if (sleep < 6) tip.append("• 睡眠不足，早睡\n")

        if (tip.isEmpty()) tip.append("✅ 今日指标正常！")
        return tip.toString()
    }

    private fun getBar(value: Int, max: Int): String {
        val percent = value.coerceAtMost(max) * 100 / max
        val len = percent / 5
        return "█".repeat(len) + " $percent%"
    }
}