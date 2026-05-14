package com.itcast.module_medicine

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.medicine.R
import java.text.SimpleDateFormat
import java.util.*

class MedicineCheckHistoryActivity : Activity() {

    private lateinit var llContainer: LinearLayout
    private lateinit var spCheck: SharedPreferences
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medicine_history)
        llContainer = findViewById(R.id.ll_history_container)
    spCheck = getSharedPreferences(AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        loadHistoryList()
    }

    private fun loadHistoryList() {
        val cal = Calendar.getInstance()
        // 读取最近7天记录
        repeat(7) {
            val date = dateFormat.format(cal.time)
            val take = spCheck.getInt("medicine_take_$date", 0)
            val total = spCheck.getInt("medicine_total_$date", 2)

            val itemView = LayoutInflater.from(this).inflate(R.layout.item_medicine_day, null)
            val tvDate = itemView.findViewById<TextView>(R.id.tv_day_date)
            val tvStatus = itemView.findViewById<TextView>(R.id.tv_day_status)
            val vGray = itemView.findViewById<View>(R.id.view_gray)
            val vGreen = itemView.findViewById<View>(R.id.view_green)

            tvDate.text = date

            val grayParams = vGray.layoutParams as LinearLayout.LayoutParams
            val greenParams = vGreen.layoutParams as LinearLayout.LayoutParams

            when {
                take <= 0 -> {
                    tvStatus.text = "今日未打卡"
                    tvStatus.setTextColor(0xff999999.toInt())
                    vGray.setBackgroundColor(0xffcccccc.toInt())
                    vGreen.setBackgroundColor(0xffcccccc.toInt())
                }
                take < total -> {
                    tvStatus.text = "今日打卡已完成一半"
                    tvStatus.setTextColor(0xFFFF9800.toInt())
                    vGray.setBackgroundColor(0xffcccccc.toInt())
                    vGreen.setBackgroundColor(0xff4CAF50.toInt())
                }
                else -> {
                    tvStatus.text = "今日打卡已完成"
                    tvStatus.setTextColor(0xff4CAF50.toInt())
                    vGray.setBackgroundColor(0xff4CAF50.toInt())
                    vGreen.setBackgroundColor(0xff4CAF50.toInt())
                }
            }
            llContainer.addView(itemView)
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
    }
}