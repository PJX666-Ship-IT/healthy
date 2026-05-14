package com.itcast.lib_base1

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.itcast.lib_remind.MedicineReceiver
import java.text.SimpleDateFormat
import java.util.*

class MedicineAlertActivity : Activity() {

    private lateinit var medicineId: String
    private var alarmId: Int = 0
    private var count: String = ""
    private var note: String = ""
    private var desc: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        setContentView(R.layout.activity_medicine_alert)

        medicineId = intent.getStringExtra("medicine_id") ?: ""
        alarmId = intent.getIntExtra("alarm_id", 0)
        count = intent.getStringExtra("count") ?: "1"
        note = intent.getStringExtra("msg") ?: ""
        desc = intent.getStringExtra("desc") ?: ""

        findViewById<TextView>(R.id.tv_alert_title).text = "⏰ 吃药时间"
        findViewById<TextView>(R.id.tv_alert_detail).text =
            "$note\n备注：${if (desc.isBlank()) "无" else desc}"

        findViewById<Button>(R.id.btn_taken).setOnClickListener {
            markAsTaken()
            cancelNotification()
            finish()
        }

        findViewById<Button>(R.id.btn_snooze).setOnClickListener {
            snoozeReminder()
            cancelNotification()
            finish()
        }
    }

    private fun markAsTaken() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val sp = getSharedPreferences("medicine_check", MODE_PRIVATE)
        sp.edit().putBoolean(today, true).apply()
        sendBroadcast(Intent("com.itcast.healthy.action.CHECK_UPDATED"))
        Toast.makeText(this, "已记录服药", Toast.LENGTH_SHORT).show()
    }

    private fun snoozeReminder() {
        val calendar = Calendar.getInstance().apply { add(Calendar.MINUTE, 10) }
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        // 使用统一工具方法，确保 ID、参数、权限处理一致
        MedicineReceiver.setReminderAlarm(
            context = this,
            medicineId = medicineId,
            hour = hour,
            minute = minute,
            count = count,
            note = note,
            desc = desc,
            isDelay = true   // 一次性延时闹钟
        )

        Toast.makeText(this, "10分钟后再次提醒", Toast.LENGTH_SHORT).show()
    }

    private fun cancelNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(alarmId)
    }
}