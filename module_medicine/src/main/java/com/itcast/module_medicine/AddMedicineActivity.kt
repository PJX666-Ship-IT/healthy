package com.itcast.module_medicine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
import com.itcast.lib_remind.MedicineReceiver
import com.itcast.module.medicine.R
import java.util.*

class AddMedicineActivity : Activity() {

    private lateinit var etName: EditText
    private lateinit var etPillNum: EditText
    private lateinit var etDesc: EditText
    private lateinit var btnSelectTime: Button
    private lateinit var tvTimeList: TextView

    private val selectedTimeList = mutableListOf<String>()
    private var editMedicineId: String? = null // 非空时编辑模式

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_medicine)

        etName = findViewById(R.id.et_medicine_name)
        etPillNum = findViewById(R.id.et_pill_num)
        etDesc = findViewById(R.id.et_desc)
        btnSelectTime = findViewById(R.id.btn_select_time)
        tvTimeList = findViewById(R.id.tv_time_list)

        btnSelectTime.setOnClickListener { showTimePicker() }
        findViewById<Button>(R.id.btn_save).setOnClickListener { saveMedicine() }
        findViewById<Button>(R.id.btn_cancel).setOnClickListener { finish() }

        // 权限请求
        requestExactAlarmPermission()
        requestIgnoreBatteryOptimization()
        requestNotificationPermission()

        // 检查是否为编辑模式
        editMedicineId = intent.getStringExtra("edit_medicine_id")
        if (editMedicineId != null) {
            loadMedicineData(editMedicineId!!)
        }
    }

    private fun loadMedicineData(medicineId: String) {
        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, MODE_PRIVATE)
        val json = sp.getString("medicine_list", "") ?: return
        val type = object : TypeToken<List<Medicine>>() {}.type
        val list: List<Medicine> = Gson().fromJson(json, type)
        val med = list.find { it.id == medicineId } ?: return

        etName.setText(med.name)
        etPillNum.setText(med.pillNum)
        etDesc.setText(med.desc)
        selectedTimeList.clear()
        selectedTimeList.addAll(med.timeList)
        refreshTimeText()
    }

    private fun showTimePicker() {
        val cal = Calendar.getInstance()
        TimePickerDialog(this, { _, h, m ->
            val time = String.format("%02d:%02d", h, m)
            if (!selectedTimeList.contains(time)) {
                selectedTimeList.add(time)
                refreshTimeText()
            }
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
    }

    private fun refreshTimeText() {
        tvTimeList.text = "已选时段：${selectedTimeList.joinToString(" / ")}"
    }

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

        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, MODE_PRIVATE)
        val json = sp.getString("medicine_list", "")
        val type = object : TypeToken<MutableList<Medicine>>() {}.type
        val list: MutableList<Medicine> = if (json.isNullOrEmpty()) mutableListOf()
        else Gson().fromJson(json, type)

        // 编辑模式：取消旧闹钟并移除旧数据
        if (editMedicineId != null) {
            val oldMed = list.find { it.id == editMedicineId } ?: return
            oldMed.timeList.forEach { time ->
                val parts = time.split(":")
                if (parts.size == 2) {
                    val hour = parts[0].toIntOrNull() ?: return@forEach
                    val minute = parts[1].toIntOrNull() ?: return@forEach
                    MedicineReceiver.cancelReminderAlarm(this, oldMed.id, hour, minute)
                }
            }
            list.remove(oldMed)
        }

        // 创建新药品（编辑时使用原ID，新增则生成新ID）
        val newMed = Medicine(
            id = editMedicineId ?: UUID.randomUUID().toString(),
            name = name,
            pillNum = pillNum,
            timeList = selectedTimeList.toList(),
            desc = desc
        )
        list.add(newMed)
        sp.edit().putString("medicine_list", Gson().toJson(list)).apply()

        // 注册新闹钟
        selectedTimeList.forEach { time ->
            val parts = time.split(":")
            if (parts.size == 2) {
                val hour = parts[0].toIntOrNull() ?: return@forEach
                val minute = parts[1].toIntOrNull() ?: return@forEach
                MedicineReceiver.setReminderAlarm(
                    this, newMed.id, hour, minute, pillNum, name, desc, false
                )
            }
        }

        Toast.makeText(this, if (editMedicineId != null) "修改成功" else "添加成功", Toast.LENGTH_SHORT).show()
        finish()
    }

    // ========== 权限处理 ==========
    private fun requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    @SuppressLint("ServiceCast")
    private fun requestIgnoreBatteryOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    })
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001
                )
            }
        }
    }
}