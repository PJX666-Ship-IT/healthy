package com.itcast.module_health

import android.app.Activity
import android.app.DatePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class HealthWeekHistoryActivity : Activity() {

    private lateinit var tvWeekRange: TextView
    private lateinit var tvData: TextView
    private lateinit var sp: SharedPreferences          // HEALTH_HISTORY（血压血糖记录）
    private lateinit var spHealth: SharedPreferences    // HEALTH_DATA（步数、用药等）
    private lateinit var spSleep: SharedPreferences     // SLEEP_DB（睡眠时长）
    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private val healthSavedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadCurrentWeekData()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_health_week_history)

        tvWeekRange = findViewById(R.id.tv_week_range)
        tvData = findViewById(R.id.tv_data)
        sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
        spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
        spSleep = getSharedPreferences(AppPrefs.SLEEP_DB, MODE_PRIVATE)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_choose_week).setOnClickListener { showWeekPicker() }

        loadCurrentWeekData()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter("com.itcast.healthy.ACTION_HEALTH_SAVED")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(healthSavedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(healthSavedReceiver, filter)
        }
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

        // 汇总统计变量
        var totalSteps = 0
        var totalSleepMs = 0L
        var sleepDays = 0
        var abnormalDays = 0          // 血压/心率异常天数
        var stepLowDays = 0
        var sleepLowDays = 0
        var medicineMissDays = 0

        sb.append("📊 本周健康数据详情\n")
        sb.append("---------------------------\n\n")

        for (i in 0..6) {
            val date = dateFormat.format(cal.time)
            val record = sp.getString(date, "")   // 血压血糖原始记录

            val step = spHealth.getInt("step_$date", 0)
            val sleepMs = spSleep.getLong("sleep_$date", 0)
            val medicine = spHealth.getString("medicine_$date", "none")

            // 当天记录构建（展示用）
            val dayBuilder = StringBuilder()
            if (!record.isNullOrBlank()) {
                dayBuilder.append(record)
                hasData = true
            }
            if (step > 0) {
                if (dayBuilder.isNotEmpty()) dayBuilder.append("\n")
                dayBuilder.append("步数：$step")
                hasData = true
            }
            if (sleepMs > 0) {
                if (dayBuilder.isNotEmpty()) dayBuilder.append("\n")
                val sleepHour = String.format("%.1f", sleepMs / 1000.0 / 3600)
                dayBuilder.append("睡眠：${sleepHour}h")
                hasData = true
            }
            if (medicine != "none") {
                if (dayBuilder.isNotEmpty()) dayBuilder.append("\n")
                dayBuilder.append("💊 用药：")
                when (medicine) {
                    "normal" -> dayBuilder.append("按时服药 ✅")
                    "late"   -> dayBuilder.append("服药延迟 ⚠️")
                    "miss"   -> {
                        dayBuilder.append("漏服 ❌")
                        medicineMissDays++
                    }
                }
                hasData = true
            }

            sb.append("📅 $date\n")
            if (dayBuilder.isEmpty()) {
                sb.append("⚠️ 无记录\n")
            } else {
                sb.append(dayBuilder.toString())
                sb.append("\n")

                // 提取数值用于统计
                val lines = dayBuilder.toString().split("\n")
                val analysis = analyzeHealth(lines)
                sb.append(analysis)
            }
            sb.append("\n---------------------------\n")

            // ---------- 数据汇总 ----------
            totalSteps += step
            if (sleepMs > 0) {
                totalSleepMs += sleepMs
                sleepDays++
            }

            // 从当日记录中提取血压/心率异常（复用 analyzeHealth 中的判断逻辑）
            val heartRate = extractHeartRate(dayBuilder.toString())
            val systolic = extractSystolic(dayBuilder.toString())
            val diastolic = extractDiastolic(dayBuilder.toString())

            if (heartRate > 0 && (heartRate < 60 || heartRate > 100)) abnormalDays++
            if (systolic > 0 && (systolic < 90 || systolic > 140)) abnormalDays++
            if (diastolic > 0 && (diastolic < 60 || diastolic > 90)) abnormalDays++

            if (step > 0 && step < 5000) stepLowDays++
            if (sleepMs > 0 && sleepMs / 3600000.0 < 6.0) sleepLowDays++

            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        // ---------- 生成真实周统计 ----------
        if (hasData) {
            sb.append("\n📢 本周健康总结\n")
            sb.append("---------------------------\n")

            if (totalSteps > 0) {
                val avgSteps = totalSteps / 7
                sb.append("🚶 平均步数：$avgSteps 步/天\n")
                if (stepLowDays > 0) sb.append("    ⚠️ 步数不足天数：$stepLowDays 天\n")
            }

            if (sleepDays > 0) {
                val avgSleep = totalSleepMs / sleepDays / 3600000.0
                sb.append("😴 平均睡眠：${String.format("%.1f", avgSleep)} 小时/天\n")
                if (sleepLowDays > 0) sb.append("    ⚠️ 睡眠不足天数：$sleepLowDays 天\n")
            }

            if (abnormalDays > 0) {
                sb.append("❤️ 血压/心率异常天数：$abnormalDays 天\n")
            } else {
                sb.append("❤️ 血压/心率：本周正常\n")
            }

            if (medicineMissDays > 0) {
                sb.append("💊 漏服天数：$medicineMissDays 天\n")
            } else {
                sb.append("💊 用药情况：全部按时\n")
            }

            sb.append("\n💡 建议：\n")
            if (stepLowDays > 3) sb.append("• 本周运动偏少，建议增加散步\n")
            if (sleepLowDays > 2) sb.append("• 睡眠不足较多，尽量在23点前入睡\n")
            if (abnormalDays > 1) sb.append("• 血压/心率有波动，注意监测\n")
            if (medicineMissDays > 0) sb.append("• 按时服药很重要，建议设置提醒\n")
        } else {
            sb.append("\n📭 该周没有数据记录")
        }

        tvData.text = sb.toString()
    }

    // ---------- 辅助提取函数（避免重复解析） ----------
    private fun extractHeartRate(text: String): Int {
        return Regex("心率[:：]\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }
    private fun extractSystolic(text: String): Int {
        return Regex("收缩压[:：]\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }
    private fun extractDiastolic(text: String): Int {
        return Regex("舒张压[:：]\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    // 保留原有的单日健康分析（心率/血压/步数/睡眠可视化）
    private fun analyzeHealth(lines: List<String>): String {
        var heartRate = 0
        var systolic = 0
        var diastolic = 0
        var step = 0
        var sleep = 0.0

        for (line in lines) {
            try {
                when {
                    line.contains("心率") -> heartRate = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    line.contains("收缩压") -> systolic = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    line.contains("舒张压") -> diastolic = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    line.contains("步数") -> step = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    line.contains("睡眠") -> {
                        val parts = line.split(":")
                        if (parts.size >= 2) {
                            sleep = parts[1].trim().replace("h", "").toDoubleOrNull() ?: 0.0
                        }
                    }
                }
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
        if (step > 0) {
            val bar = getBar(step, 10000)
            tip.append("步数：$step ${if (step >= 5000) "✅ 正常" else "🔴 偏少"}\n$bar\n")
        }
        if (sleep > 0.1) {
            val bar = getBar((sleep * 10).toInt(), 100)
            tip.append("睡眠：${String.format("%.1f", sleep)}h ${if (sleep >= 6) "✅ 正常" else "🔴 不足"}\n$bar\n")
        }
        return tip.toString()
    }

    private fun getBar(value: Int, max: Int): String {
        val percent = value.coerceAtMost(max) * 100 / max
        val len = percent / 5
        return "█".repeat(len) + " $percent%"
    }
}