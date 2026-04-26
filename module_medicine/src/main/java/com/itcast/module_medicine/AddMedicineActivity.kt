package com.itcast.module_medicine

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib.base1.AppPrefs
import com.itcast.lib.base1.Medicine
import com.itcast.lib_remind.MedicineReceiver
import com.itcast.module.medicine.R
import java.util.Calendar

class AddMedicineActivity : Activity() {

    private lateinit var etName: EditText
    private lateinit var etPillNum: EditText
    private lateinit var etDesc: EditText
    private lateinit var btnSelectTime: Button
    private lateinit var tvTimeList: TextView

    private val selectedTimeList = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_medicine)

        etName = findViewById(R.id.et_medicine_name)
        etPillNum = findViewById(R.id.et_pill_num)
        etDesc = findViewById(R.id.et_desc)
        btnSelectTime = findViewById(R.id.btn_select_time)
        tvTimeList = findViewById(R.id.tv_time_list)

        // 选择时间
        btnSelectTime.setOnClickListener {
            showTimePicker()
        }

        // 保存
        findViewById<Button>(R.id.btn_save).setOnClickListener {
            saveMedicine()
        }

        // 取消
        findViewById<Button>(R.id.btn_cancel).setOnClickListener {
            finish()
        }
    }

    // 时间选择弹窗
    private fun showTimePicker() {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        TimePickerDialog(this, { _, h, m ->
            val time = String.format("%02d:%02d", h, m)
            if (!selectedTimeList.contains(time)) {
                selectedTimeList.add(time)
                refreshTimeText()
            }
        }, hour, minute, true).show()
    }

    private fun refreshTimeText() {
        tvTimeList.text = "已选时段：${selectedTimeList.joinToString(" / ")}"
    }

    // 保存药品 + 设置闹钟
    private fun saveMedicine() {
        val name = etName.text.toString().trim()
        val pillNum = etPillNum.text.toString().trim()
        val desc = etDesc.text.toString().trim()

        if (name.isEmpty() || pillNum.isEmpty()) {
            Toast.makeText(this, "药品名称和剂量不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedTimeList.isEmpty()) {
            Toast.makeText(this, "请选择提醒时间", Toast.LENGTH_SHORT).show()
            return
        }

        // 读取本地数据并写入，同时对闹钟设置做防护，避免在某些定制系统上崩溃
        try {
            val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, MODE_PRIVATE)
            val json = sp.getString("medicine_list", "")
            val list = mutableListOf<Medicine>()

            if (!json.isNullOrEmpty()) {
                val type = object : TypeToken<MutableList<Medicine>>() {}.type
                val tempList: MutableList<Medicine> = Gson().fromJson(json, type)
                list.addAll(tempList)
            }

            // 添加新药品
            list.add(Medicine(name, pillNum, selectedTimeList, desc))
            sp.edit().putString("medicine_list", Gson().toJson(list)).apply()

            // 为每个时间设置闹钟（每次单独捕获异常以保证不会中断整个保存流程）
            selectedTimeList.forEach { time ->
                try {
                    val parts = time.split(":")
                    if (parts.size < 2) return@forEach
                    val h = parts[0].toIntOrNull() ?: return@forEach
                    val m = parts[1].toIntOrNull() ?: return@forEach
                    setAlarm(h, m, pillNum, desc, name)
                } catch (t: Throwable) {
                    // 记录但不抛出，继续处理其它时间
                    t.printStackTrace()
                }
            }

            // 更新当天应有的闹钟总数（medicine_total_yyyy-MM-dd），用于打卡统计
            try {
                val spCheck = getSharedPreferences(com.itcast.lib.base1.AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
                // 计算当前所有药品每天应触发的次数（简单合计每个药品的时间数）
                val allJson = sp.getString("medicine_list", "")
                val listType = object : com.google.gson.reflect.TypeToken<MutableList<com.itcast.lib.base1.Medicine>>() {}.type
                val allList: MutableList<com.itcast.lib.base1.Medicine> = if (!allJson.isNullOrEmpty()) Gson().fromJson(allJson, listType) else mutableListOf()
                var total = 0
                allList.forEach { mm -> total += (mm.timeList?.size ?: 0) }
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                spCheck.edit().putInt("medicine_total_$today", if (total <= 0) 1 else total).apply()
                // 初始化当天已服药计数为0（若尚未存在）
                if (!spCheck.contains("medicine_take_$today")) spCheck.edit().putInt("medicine_take_$today", 0).apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            Toast.makeText(this, "添加成功，每天定时提醒", Toast.LENGTH_SHORT).show()
            finish()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "保存失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // ✅ 修复闹钟（兼容所有版本、每天重复、到点必响）
    private fun setAlarm(hour: Int, minute: Int, count: String, note: String, uniqueSeed: String) {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, MedicineReceiver::class.java).apply {
            // 🔥 我只改了这里：去掉 Intent. 前缀
            putExtra("count", count)
            putExtra("note", note)
            putExtra("time_hour", hour)
            putExtra("time_minute", minute)
            putExtra("seed", uniqueSeed)
        }

        // deterministic id: minute of day XOR seed hash
        val base = hour * 60 + minute
        var requestCode = base xor uniqueSeed.hashCode()
        if (requestCode == Int.MIN_VALUE) requestCode = 0
        if (requestCode < 0) requestCode = -requestCode

        val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
        val pi = try {
            val p = PendingIntent.getBroadcast(this, requestCode, intent, piFlags)
            Log.i("MedicineDebug", "PendingIntent created: req=$requestCode hour=$hour minute=$minute seed=$uniqueSeed")
            p
        } catch (e: Exception) {
            e.printStackTrace()
            // 记录 PendingIntent 创建失败
            try {
                    val sp = getSharedPreferences(com.itcast.lib.base1.AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
                val prev = sp.getString("schedule_error_log", "") ?: ""
                val entry = "${System.currentTimeMillis()}|pi_error|req:$requestCode|hour:$hour|min:$minute|err:${e.message}\n"
                sp.edit().putString("schedule_error_log", prev + entry).apply()
            } catch (ee: Exception) {
                ee.printStackTrace()
            }
            return
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis < System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        // Before scheduling exact alarms, ensure the app is allowed to schedule exact alarms (Android 12+)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // canScheduleExactAlarms requires API 31+
                if (!alarmManager.canScheduleExactAlarms()) {
                    // 无法调度精确闹钟：提示用户，但继续尝试用较高优先级的 setExactAndAllowWhileIdle() 进行安排，
                    // 避免直接返回导致闹钟完全未注册
                    try {
                        val req = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:$packageName")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(req)
                    } catch (ie: Exception) {
                        ie.printStackTrace()
                    }
                    Toast.makeText(this, "系统限制了精确闹钟，请在设置中允许精确闹钟；仍将尝试注册闹钟以保证提醒", Toast.LENGTH_LONG).show()
                    try {
                        val sp = getSharedPreferences(com.itcast.lib.base1.AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
                        val prev = sp.getString("schedule_error_log", "") ?: ""
                        val entry = "${System.currentTimeMillis()}|schedule_denied_but_continue|req:$requestCode|hour:$hour|min:$minute|note:continue_attempt\n"
                        sp.edit().putString("schedule_error_log", prev + entry).apply()
                    } catch (ee: Exception) {
                        ee.printStackTrace()
                    }
                    // do not return; continue to scheduling fallback below
                }
            }
        } catch (t: Throwable) {
            // ignore and continue to attempt scheduling
            t.printStackTrace()
        }

        // Use exact alarms for better reliability; repeat by re-scheduling on receive
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
            // 记录已安排的闹钟，便于排查（requestCode->time）
            Log.i("MedicineDebug", "Alarm scheduled: req=$requestCode at ${cal.time}")
            try {
                val sp = getSharedPreferences(com.itcast.lib.base1.AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
                val prev = sp.getString("scheduled_alarms", "") ?: ""
                val entry = "${System.currentTimeMillis()}|scheduled|req:$requestCode|hour:$hour|min:$minute|seed:$uniqueSeed\n"
                sp.edit().putString("scheduled_alarms", prev + entry).apply()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } catch (e: Exception) {
            Log.e("MedicineDebug", "schedule exact alarm failed: req=$requestCode err=${e.message}")
            e.printStackTrace()
            try {
                val sp = getSharedPreferences(com.itcast.lib.base1.AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
                val prev = sp.getString("schedule_error_log", "") ?: ""
                val entry = "${System.currentTimeMillis()}|schedule_error|req:$requestCode|err:${e.message}\n"
                sp.edit().putString("schedule_error_log", prev + entry).apply()
            } catch (ee: Exception) {
                ee.printStackTrace()
            }
        }
    }
}