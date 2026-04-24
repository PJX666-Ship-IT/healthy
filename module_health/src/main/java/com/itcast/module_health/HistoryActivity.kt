package com.itcast.module_health

import android.app.Activity
import android.app.DatePickerDialog
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class HistoryActivity : Activity() {

    private lateinit var sp: SharedPreferences
    private lateinit var tvDate: TextView
    private lateinit var tvRecord: TextView
    private val calendar = Calendar.getInstance()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

    sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
        tvDate = findViewById(R.id.tv_date)
        tvRecord = findViewById(R.id.tv_record)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        findViewById<Button>(R.id.prev).setOnClickListener {
            calendar.add(Calendar.DAY_OF_MONTH, -1)
            showRecord()
        }

        findViewById<Button>(R.id.next).setOnClickListener {
            calendar.add(Calendar.DAY_OF_MONTH, 1)
            showRecord()
        }

        // 点击日期 → 选择日期
        tvDate.setOnClickListener {
            val y = calendar.get(Calendar.YEAR)
            val m = calendar.get(Calendar.MONTH)
            val d = calendar.get(Calendar.DAY_OF_MONTH)

            DatePickerDialog(this, { _, year, month, day ->
                calendar.set(year, month, day)
                showRecord()
            }, y, m, d).show()
        }

        showRecord()
    }

    private fun showRecord() {
        val date = dateFormat.format(calendar.time)
        tvDate.text = date

        val data = sp.getString(date, null)

        if (data.isNullOrEmpty()) {
            tvRecord.text = "✅ 当天暂无记录"
            tvDate.setBackgroundColor(Color.WHITE)
            tvDate.setTextColor(Color.BLACK)
            return
        }

        // 判断是否异常
        val hasError = data.contains("【异常】")

        if (hasError) {
            tvDate.setBackgroundColor(Color.RED)
            tvDate.setTextColor(Color.WHITE)
        } else {
            tvDate.setBackgroundColor(Color.GREEN)
            tvDate.setTextColor(Color.WHITE)
        }

        tvRecord.text = data
    }
}