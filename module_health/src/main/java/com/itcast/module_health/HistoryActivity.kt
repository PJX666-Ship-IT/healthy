package com.itcast.module_health

import android.app.Activity
import android.app.DatePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Build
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

    private val healthSavedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val savedDate = intent?.getStringExtra("date")
            val current = dateFormat.format(calendar.time)
            if (savedDate == null || savedDate == current) {
                showRecord()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)
        tvDate = findViewById(R.id.tv_date)
        tvRecord = findViewById(R.id.tv_record)
        val btnClear = findViewById<Button>(R.id.btn_clear_today)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        findViewById<Button>(R.id.prev).setOnClickListener {
            calendar.add(Calendar.DAY_OF_MONTH, -1)
            showRecord()
        }

        findViewById<Button>(R.id.next).setOnClickListener {
            calendar.add(Calendar.DAY_OF_MONTH, 1)
            showRecord()
        }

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

        btnClear.setOnClickListener {
            val date = dateFormat.format(calendar.time)
            android.app.AlertDialog.Builder(this)
                .setTitle("确认清除")
                .setMessage("确定要删除 $date 的所有记录吗？此操作不可恢复。")
                .setPositiveButton("删除") { _, _ ->
                    sp.edit().remove(date).apply()
                    val spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
                    val keysToRemove = spHealth.all.keys.filter {
                        it.startsWith("snapshot_${date}_") || it == "final_${date}"
                    }
                    val editor = spHealth.edit()
                    keysToRemove.forEach { editor.remove(it) }
                    editor.apply()
                    val b = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED").setPackage(/* TODO: provide the application ID. For example: */
                        packageName
                    )
                    b.putExtra("date", date)
                    sendBroadcast(b)
                    showRecord()
                }
                .setNegativeButton("取消", null)
                .show()
        }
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
        } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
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