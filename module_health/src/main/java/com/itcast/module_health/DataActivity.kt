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
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Context
import com.itcast.lib.base1.AppPrefs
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
    private val healthSavedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // 收到保存广播后刷新本周数据
            loadWeekData()
        }
    }

    // 动态接收快照和最终化事件
    private var snapshotReceiver: HealthSnapshotReceiver? = null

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

        // 注册并安排每日快照与最终化任务（12:00, 18:00, 24:00 -> snapshot；01:00 -> finalize）
        snapshotReceiver = HealthSnapshotReceiver()
        registerReceiver(snapshotReceiver, android.content.IntentFilter(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT))
        registerReceiver(snapshotReceiver, android.content.IntentFilter(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE))
        scheduleDailySnapshots()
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
            Log.w("DataActivity", "unregisterReceiver failed", e)
        }
        // 不在前台时取消 snapshot receiver 的注册（避免泄露），但保持 alarm 不变
        try {
            snapshotReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
            // ignore
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 取消日间快照任务
        cancelDailySnapshots()
    }

    // 安排每天固定时间点的闹钟
    private fun scheduleDailySnapshots() {
        try {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            val times = listOf("12:00", "18:00", "23:30")
            times.forEachIndexed { idx, tm ->
                val parts = tm.split(":")
                val hour = parts[0].toInt()
                val minute = parts[1].toInt()
                val intent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
                val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(this, 2000 + idx, intent, piFlags)

                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, if (hour == 24) 0 else hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                }
            }

            // 安排凌晨 1 点的 finalize
            val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
            val finPi = PendingIntent.getBroadcast(this, 3001, finIntent, PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            val finCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
            }
        } catch (e: Exception) {
            Log.e("DataActivity", "scheduleDailySnapshots failed", e)
        }
    }

    private fun cancelDailySnapshots() {
        try {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            val times = listOf(2000, 2001, 2002)
            times.forEach { id ->
                val intent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
                val pi = PendingIntent.getBroadcast(this, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
                alarmManager.cancel(pi)
            }
            val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
            val finPi = PendingIntent.getBroadcast(this, 3001, finIntent, PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            alarmManager.cancel(finPi)
        } catch (e: Exception) {
            Log.w("DataActivity", "cancelDailySnapshots failed", e)
        }
    }

    override fun onResume() {
        super.onResume()
        // 确保在从记录页返回后刷新本周数据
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
        val weekSp = android.text.SpannableStringBuilder()
        var hasData = false

        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        for (i in 0..6) {
            val date = dateFormat.format(cal.time)
            val record = sp.getString(date, "")

            // 标题行
            weekSp.append("📅 $date\n")
            if (record.isNullOrBlank()) {
                weekSp.append("⚠️ 当天无记录\n")
            } else {
                // 记录可能包含多条，取最后一条作为当天最终记录进行分析
                val parts = record.split("------------------------").map { it.trim() }.filter { it.isNotEmpty() }
                val lastRecord = if (parts.isNotEmpty()) parts.last() else record
                weekSp.append(lastRecord)
                weekSp.append("\n")
                hasData = true
                weekSp.append(analyzeHealth(lastRecord))

                // 若存在 snapshot (snapshot_yyyy-MM-dd_HH:mm), 则在记录表底部显示更新时间（小字号）
                val spKeys = spHealth.all.keys.filter { it.startsWith("snapshot_${date}_") }
                if (spKeys.isNotEmpty()) {
                    val lastKey = spKeys.sorted().last()
                    // key 格式 snapshot_yyyy-MM-dd_HH:mm -> 提取时间部分
                    val timePart = lastKey.substringAfterLast('_')
                    val note = "（已于 $timePart 更新）\n"
                    val start = weekSp.length
                    weekSp.append(note)
                    val end = weekSp.length
                    weekSp.setSpan(android.text.style.RelativeSizeSpan(0.85f), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                // 若存在 finalize 标记，则显示已最终化（小字号）
                val finalKey = "final_${date}"
                if (spHealth.contains(finalKey)) {
                    val note2 = "（已最终化）\n"
                    val s2 = weekSp.length
                    weekSp.append(note2)
                    val e2 = weekSp.length
                    weekSp.setSpan(android.text.style.RelativeSizeSpan(0.85f), s2, e2, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

            // 加入用药状态
            val medicineStatus = spHealth.getString("medicine_$date", "none")
            if (medicineStatus != "none") {
                weekSp.append("💊 用药：")
                when (medicineStatus) {
                    "normal" -> weekSp.append("按时 ✅\n")
                    "late" -> weekSp.append("延迟 ⚠️\n")
                    "miss" -> weekSp.append("漏服 ❌\n")
                }
            }

            weekSp.append("\n------------------------\n")
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        if (hasData) {
            weekSp.append("\n📢 指标：✅正常  🔴异常")
            tvData.setText(weekSp, android.widget.TextView.BufferType.SPANNABLE)
        } else {
            tvData.text = "📭 还没有数据记录\n\n请先去记录血压血糖~"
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