package com.itcast.module_medicine

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
import com.itcast.lib_remind.MedicineReceiver
import com.itcast.module.medicine.R
import java.text.SimpleDateFormat
import java.util.*

class MedicineActivity : Activity() {

    private lateinit var tvTodayState: TextView
    private lateinit var todayGrayView: View
    private lateinit var todayGreenView: View
    private lateinit var tvEmptyTip: TextView
    private lateinit var llMedicineList: LinearLayout

    private var medicineList = mutableListOf<Medicine>()

    private val checkUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.itcast.healthy.action.CHECK_UPDATED") {
                refreshTodayCheck()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medicine)

        tvTodayState = findViewById(R.id.tv_today_state)
        todayGrayView = findViewById(R.id.today_gray_view)
        todayGreenView = findViewById(R.id.today_green_view)
        tvEmptyTip = findViewById(R.id.tv_empty_tip)
        llMedicineList = findViewById(R.id.ll_medicine_list)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_add_medicine).setOnClickListener {
            startActivity(Intent(this, AddMedicineActivity::class.java))
        }
        findViewById<Button>(R.id.btn_medicine_history).setOnClickListener {
            startActivity(Intent(this, MedicineCheckHistoryActivity::class.java))
        }

        val filter = IntentFilter("com.itcast.healthy.action.CHECK_UPDATED")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            registerReceiver(checkUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(checkUpdateReceiver, filter)
        }

        refreshTodayCheck()
    }

    override fun onResume() {
        super.onResume()
        refreshTodayCheck()
        loadMedicineList()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(checkUpdateReceiver)
        } catch (_: IllegalArgumentException) {}
    }

    private fun refreshTodayCheck() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val sp = getSharedPreferences(AppPrefs.MEDICINE_CHECK, Context.MODE_PRIVATE)
        val checked = sp.getBoolean(today, false)
        if (checked) {
            tvTodayState.text = "今日已打卡 ✅"
            tvTodayState.setTextColor(0xFF2ECC71.toInt())
            todayGrayView.layoutParams = LinearLayout.LayoutParams(0, -1, 0f)
            todayGreenView.layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
        } else {
            tvTodayState.text = "今日未打卡"
            tvTodayState.setTextColor(0xFF888888.toInt())
            todayGrayView.layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            todayGreenView.layoutParams = LinearLayout.LayoutParams(0, -1, 0f)
        }
    }

    private fun loadMedicineList() {
        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, Context.MODE_PRIVATE)
        val json = sp.getString("medicine_list", "")
        val type = object : TypeToken<MutableList<Medicine>>() {}.type
        medicineList = if (json.isNullOrEmpty()) mutableListOf()
        else Gson().fromJson(json, type)

        llMedicineList.removeAllViews()
        if (medicineList.isEmpty()) {
            tvEmptyTip.visibility = TextView.VISIBLE
            llMedicineList.visibility = LinearLayout.GONE
            return
        }

        tvEmptyTip.visibility = TextView.GONE
        llMedicineList.visibility = LinearLayout.VISIBLE

        medicineList.forEachIndexed { index, med ->
            val item = layoutInflater.inflate(R.layout.item_medicine, llMedicineList, false)
            item.findViewById<TextView>(R.id.tv_medicine_name).text = med.name
            item.findViewById<TextView>(R.id.tv_pill_num).text = "每次服用：${med.pillNum} 粒"
            item.findViewById<TextView>(R.id.tv_time_list).text = "提醒时间：${med.timeList.joinToString(" / ")}"
            item.findViewById<TextView>(R.id.tv_desc).text = if (med.desc.isBlank()) "备注：无" else "备注：${med.desc}"
            item.findViewById<ImageView>(R.id.iv_delete).setOnClickListener {
                deleteMedicine(index)
            }
            llMedicineList.addView(item)
        }
    }

    private fun deleteMedicine(position: Int) {
        val med = medicineList[position]
        // 取消该药品的所有闹钟
        med.timeList.forEach { time ->
            val parts = time.split(":")
            if (parts.size == 2) {
                val hour = parts[0].toIntOrNull() ?: return@forEach
                val minute = parts[1].toIntOrNull() ?: return@forEach
                MedicineReceiver.cancelReminderAlarm(this, med.id, hour, minute)
            }
        }

        medicineList.removeAt(position)
        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, Context.MODE_PRIVATE)
        sp.edit().putString("medicine_list", Gson().toJson(medicineList)).apply()
        Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
        loadMedicineList()
    }
}