package com.itcast.module_medicine

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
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

        // 读取本地数据（安全版）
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

        // 为每个时间设置闹钟，传入药名作为唯一 seed
        selectedTimeList.forEach { time ->
            val (h, m) = time.split(":").map { it.toInt() }
            setAlarm(h, m, pillNum, desc, name)
        }

        Toast.makeText(this, "添加成功，每天定时提醒", Toast.LENGTH_SHORT).show()
        finish()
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
        val requestCode = base xor uniqueSeed.hashCode()

        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pi = PendingIntent.getBroadcast(this, requestCode, intent, piFlags)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis < System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        // Use exact alarms for better reliability; repeat by re-scheduling on receive
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }
}