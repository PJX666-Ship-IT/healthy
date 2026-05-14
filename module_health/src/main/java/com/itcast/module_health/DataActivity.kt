package com.itcast.module_health

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_remind.WeeklyReportReceiver
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class DataActivity : Activity() {

    private lateinit var tvData: TextView
    private lateinit var sp: SharedPreferences
    private lateinit var spSetting: SharedPreferences
    private lateinit var spHealth: SharedPreferences
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private lateinit var toggleWeeklySend: ToggleButton

    private val healthSavedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadWeekData()
        }
    }

    private var snapshotReceiver: HealthSnapshotReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_data)

        tvData = findViewById(R.id.tv_data)
        sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
        spSetting = getSharedPreferences(AppPrefs.HEALTH_SETTING, MODE_PRIVATE)
        spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)

        toggleWeeklySend = findViewById(R.id.toggle_weekly_send)
        val enabled = spSetting.getBoolean("weekly_send_enabled", false)
        toggleWeeklySend.isChecked = enabled

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_history).setOnClickListener {
            startActivity(Intent(this, HealthWeekHistoryActivity::class.java))
        }

        toggleWeeklySend.setOnCheckedChangeListener { _, isChecked ->
            spSetting.edit().putBoolean("weekly_send_enabled", isChecked).apply()
            if (isChecked) {
                setWeeklyReportAlarm()
            } else {
                cancelWeeklyReportAlarm()
            }
        }

        // 注册快照和最终化广播（适配 API 33+）
        snapshotReceiver = HealthSnapshotReceiver()
        val snapshotFilter = IntentFilter(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
        val finalizeFilter = IntentFilter(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(snapshotReceiver, snapshotFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(snapshotReceiver, finalizeFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(snapshotReceiver, snapshotFilter)
            registerReceiver(snapshotReceiver, finalizeFilter)
        }

        // 请求精确闹钟权限（Android 12+），若已拒绝则引导设置
        requestExactAlarmPermissionIfNeeded()
        scheduleDailySnapshots()
        loadWeekData()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter("com.itcast.healthy.ACTION_HEALTH_SAVED")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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
            Log.w("DataActivity", "unregisterReceiver failed", e)
        }
        try {
            snapshotReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
            // ignore
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelDailySnapshots()
    }

    override fun onResume() {
        super.onResume()
        loadWeekData()
    }

    // ======================= 权限处理 =======================
    private fun requestExactAlarmPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "需要“闹钟和提醒”权限才能准时记录健康数据", Toast.LENGTH_LONG).show()
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (e: Exception) {
                    Log.e("DataActivity", "无法打开精确闹钟设置", e)
                }
            }
        }
    }

    // ======================= 闹钟安排 =======================
    private fun scheduleDailySnapshots() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Log.w("DataActivity", "无精确闹钟权限，快照任务可能不准时")
                // 降级为非精确闹钟
                scheduleSnapshotsWithWindow()
                return
            }
        }
        scheduleSnapshotsExact()
    }

    private fun scheduleSnapshotsExact() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val times = listOf("12:00", "18:00", "23:30")
        times.forEachIndexed { idx, tm ->
            val parts = tm.split(":")
            val hour = parts[0].toInt()
            val minute = parts[1].toInt()
            val intent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
            val pi = PendingIntent.getBroadcast(
                this, 2000 + idx, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, pi)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, pi)
            }
        }

        // 凌晨 1 点 finalize
        val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
        val finPi = PendingIntent.getBroadcast(
            this, 3001, finIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val finCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
        }
    }

    private fun scheduleSnapshotsWithWindow() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val times = listOf("12:00", "18:00", "23:30")
        times.forEachIndexed { idx, tm ->
            val parts = tm.split(":")
            val hour = parts[0].toInt()
            val minute = parts[1].toInt()
            val intent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
            val pi = PendingIntent.getBroadcast(
                this, 2000 + idx, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
            }
            // 允许 15 分钟窗口
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, 15 * 60 * 1000, pi)
        }
        val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
        val finPi = PendingIntent.getBroadcast(
            this, 3001, finIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val finCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }
        alarmManager.setWindow(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, 15 * 60 * 1000, finPi)
    }

    private fun cancelDailySnapshots() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (id in listOf(2000, 2001, 2002)) {
            val intent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
            val pi = PendingIntent.getBroadcast(
                this, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
        val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
        val finPi = PendingIntent.getBroadcast(
            this, 3001, finIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(finPi)
    }

    // ======================= 周报闹钟 =======================
    private fun setWeeklyReportAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, WeeklyReportReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            this, 1001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 7)
        }
        alarmManager.setRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY * 7,
            pi
        )
    }

    private fun cancelWeeklyReportAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, WeeklyReportReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            this, 1001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    // ======================= 数据展示 =======================
    private fun loadWeekData() {
        val cal = Calendar.getInstance()
        val weekSp = android.text.SpannableStringBuilder()
        var hasData = false

        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        for (i in 0..6) {
            val date = dateFormat.format(cal.time)
            val record = sp.getString(date, "")

            weekSp.append("📅 $date\n")
            if (record.isNullOrBlank()) {
                weekSp.append("⚠️ 当天无记录\n")
            } else {
                val parts = record.split("------------------------").map { it.trim() }.filter { it.isNotEmpty() }
                val lastRecord = if (parts.isNotEmpty()) parts.last() else record
                weekSp.append(lastRecord)
                weekSp.append("\n")
                hasData = true
                weekSp.append(analyzeHealth(lastRecord))

                val spKeys = spHealth.all.keys.filter { it.startsWith("snapshot_${date}_") }
                if (spKeys.isNotEmpty()) {
                    val lastKey = spKeys.sorted().last()
                    val timePart = lastKey.substringAfterLast('_')
                    val note = "（已于 $timePart 更新）\n"
                    val start = weekSp.length
                    weekSp.append(note)
                    val end = weekSp.length
                    weekSp.setSpan(android.text.style.RelativeSizeSpan(0.85f), start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                val finalKey = "final_${date}"
                if (spHealth.contains(finalKey)) {
                    val note2 = "（已最终化）\n"
                    val s2 = weekSp.length
                    weekSp.append(note2)
                    val e2 = weekSp.length
                    weekSp.setSpan(android.text.style.RelativeSizeSpan(0.85f), s2, e2, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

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

        if (sleep == 0.0) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val spSleep = getSharedPreferences(AppPrefs.SLEEP_DB, Context.MODE_PRIVATE)
            val sleepMs = spSleep.getLong("sleep_$today", 0)
            sleep = (sleepMs / 1000.0 / 3600)
        }

        val s = StringBuilder()
        if (hr != 0) s.append("心率：$hr ${if (hr in 60..100) "✅" else "🔴"}\n")
        if (sys != 0 || dia != 0) s.append("血压：$sys/$dia ${if ((sys in 90..140) && (dia in 60..90)) "✅" else "🔴"}\n")
        if (step != 0) s.append("步数：$step ${if (step >= 5000) "✅" else "🔴"}\n")
        if (sleep > 0.1) s.append("睡眠：${String.format("%.1f", sleep)}h ${if (sleep >= 6) "✅" else "🔴"}\n")
        return s.toString()
    }
}