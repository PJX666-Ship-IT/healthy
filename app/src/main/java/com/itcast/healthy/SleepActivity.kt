package com.itcast.healthy

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import java.text.SimpleDateFormat
import java.util.*

class SleepActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvTime: TextView
    private lateinit var sp: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sleep)

        tvStatus = findViewById(R.id.tv_status)
        tvTime = findViewById(R.id.tv_time)
        sp = getSharedPreferences(AppPrefs.SLEEP_DB, Context.MODE_PRIVATE)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        // 启动监测
        try {
            startService(android.content.Intent(this, SleepMonitorService::class.java))
        } catch (e: Exception) {
        }
    }

    private fun loadSleepData() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val sleep = sp.getLong("sleep_$today", 0)
        val hours = (sleep / 1000 / 3600).toInt()
        val mins = (sleep / 1000 % 3600 / 60).toInt()
        tvTime.text = "今日睡眠：$hours 小时 $mins 分钟"
    }

    override fun onResume() {
        super.onResume()
        loadSleepData()
    }
}