package com.itcast.lib_remind

import android.app.Activity
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.*

class FullScreenAlertActivity : Activity() {

    private var mediaPlayer: MediaPlayer? = null
    private var originalHour = -1
    private var originalMinute = -1
    private var medicineName = ""
    private var pillCount = ""
    private var desc = ""
    private var medicineId = ""   // 新增：药品唯一ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 锁屏和点亮屏幕
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        setContentView(R.layout.activity_full_screen_alert)

        // 播放提醒铃声
        try {
            mediaPlayer = MediaPlayer.create(this, R.raw.reminder_ring_30s)
            mediaPlayer?.isLooping = true
            mediaPlayer?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 获取数据（注意：key 须与发送方一致，这里假设全屏通知启动时传入了这些字段）
        medicineName = intent.getStringExtra("name") ?: ""
        pillCount = intent.getStringExtra("pill") ?: ""
        desc = intent.getStringExtra("desc") ?: ""
        originalHour = intent.getIntExtra("time_hour", -1)
        originalMinute = intent.getIntExtra("time_minute", -1)
        medicineId = intent.getStringExtra("medicine_id") ?: ""   // 新增

        findViewById<TextView>(R.id.tv_title).text = "💊 该吃药啦！"
        findViewById<TextView>(R.id.tv_name).text = "药品：$medicineName"
        findViewById<TextView>(R.id.tv_pill).text = "服用：$pillCount 粒"
        if (desc.isNotBlank()) {
            findViewById<TextView>(R.id.tv_desc).text = "备注：$desc"
        }

        // 确定 → 打卡 + 安排明天闹钟
        findViewById<Button>(R.id.btn_ok).setOnClickListener {
            saveTodayCheck()
            scheduleNextDayAlarm()   // 内部调用统一工具
            stopMusic()
            finish()
        }

        // 稍后 10 分钟 → 设置一次性延时闹钟
        findViewById<Button>(R.id.btn_later).setOnClickListener {
            setTenMinutesLaterAlarm() // 内部调用统一工具
            stopMusic()
            finish()
        }
    }

    private fun saveTodayCheck() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val sp = getSharedPreferences("medicine_check", MODE_PRIVATE)
        sp.edit().putBoolean(today, true).apply()
        Toast.makeText(this, "✅ 今日已打卡完成", Toast.LENGTH_SHORT).show()
    }

    /**
     * 为明天同一时间重新设置闹钟（使用统一工具方法）
     */
    private fun scheduleNextDayAlarm() {
        if (medicineId.isEmpty() || originalHour == -1 || originalMinute == -1) {
            Toast.makeText(this, "缺少提醒参数，无法安排明日提醒", Toast.LENGTH_SHORT).show()
            return
        }
        // 调用 MedicineReceiver 统一接口，保证 ID、权限、参数完全一致
        MedicineReceiver.setReminderAlarm(
            context = this,
            medicineId = medicineId,
            hour = originalHour,
            minute = originalMinute,
            count = pillCount,
            note = medicineName,
            desc = desc,
            isDelay = false   // 每日循环
        )
    }

    /**
     * 10 分钟后再次提醒（一次性闹钟）
     */
    private fun setTenMinutesLaterAlarm() {
        if (medicineId.isEmpty()) {
            Toast.makeText(this, "缺少药品ID，无法设置延时", Toast.LENGTH_SHORT).show()
            return
        }
        val calendar = Calendar.getInstance().apply { add(Calendar.MINUTE, 10) }
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)

        MedicineReceiver.setReminderAlarm(
            context = this,
            medicineId = medicineId,
            hour = hour,
            minute = minute,
            count = pillCount,
            note = medicineName,
            desc = desc,
            isDelay = true   // 一次性闹钟，不自动重复
        )
    }

    private fun stopMusic() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopMusic()
    }
}