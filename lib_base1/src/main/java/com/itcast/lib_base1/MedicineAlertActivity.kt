package com.itcast.lib_base1

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import com.itcast.lib.base1.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MedicineAlertActivity : Activity() {

    private lateinit var spCheck: SharedPreferences
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)

        // 锁屏显示（修复了 getSystemService 错误）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContentView(R.layout.dialog_alert_full)
        val msg = intent.getStringExtra("msg")
        findViewById<TextView>(R.id.tv_msg).text = msg

        spCheck = getSharedPreferences(AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)
        val alarmId = intent.getIntExtra("alarm_id", -1)
        val count = intent.getStringExtra("count") ?: "1"

        // 已服药
        findViewById<Button>(R.id.btn_ok).setOnClickListener {
            if (alarmId != -1) {
                spCheck.edit().putBoolean("confirmed_$alarmId", true).apply()
            }
            addTakeCount()
            finish()
        }

        // 延后提醒（🔥 关键修复：不直接调用 MedicineReceiver，避免循环依赖）
        findViewById<Button>(R.id.btn_delay).setOnClickListener {
            // 发送广播通知延后
            val intent = Intent("com.itcast.health.ACTION_DELAY_MEDICINE")
            intent.putExtra("alarm_id", alarmId)
            intent.putExtra("count", count)
            sendBroadcast(intent)
            finish()
        }
    }

    // 当日服药次数+1
    private fun addTakeCount() {
        val today = dateFormat.format(Date())
        val total = spCheck.getInt("medicine_total_$today", 2)
        var take = spCheck.getInt("medicine_take_$today", 0)
        if (take < total) take++

        spCheck.edit()
            .putInt("medicine_take_$today", take)
            .putInt("medicine_total_$today", total)
            .apply()

        syncToHealthData(take, total, today)
    }

    // 同步健康数据
    private fun syncToHealthData(take: Int, total: Int, date: String) {
        val spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
        val status = when {
            take <= 0 -> "miss"
            take < total -> "late"
            else -> "normal"
        }
        spHealth.edit().putString("medicine_$date", status).apply()
    }
}