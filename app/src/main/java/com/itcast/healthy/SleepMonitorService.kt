package com.itcast.healthy

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.*

class SleepMonitorService : Service() {

    private var sleepStartTime = 0L
    private lateinit var sp: SharedPreferences

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (isNightTime() && sleepStartTime == 0L) {
                        sleepStartTime = System.currentTimeMillis()
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (sleepStartTime > 0L) {
                        val endTime = System.currentTimeMillis()
                        val duration = endTime - sleepStartTime
                        saveSleepDuration(duration)
                        sleepStartTime = 0L
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sp = getSharedPreferences("sleep_db", Context.MODE_PRIVATE)

        // 前台通知，避免被杀死
        startForegroundNotification()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)
    }

    private fun isNightTime(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 20 || hour < 8
    }

    private fun saveSleepDuration(duration: Long) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val old = sp.getLong("sleep_$today", 0L)
        sp.edit().putLong("sleep_$today", old + duration).apply()
    }

    private fun startForegroundNotification() {
        val channelId = "sleep_monitor_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "睡眠监测",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "后台睡眠监测服务" }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, Intent(this, SleepActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("睡眠监测运行中")
            .setContentText("夜间自动记录睡眠时长")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(1001, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(screenReceiver)
        // 如果销毁时仍在睡眠计时，保存时长
        if (sleepStartTime > 0L) {
            val duration = System.currentTimeMillis() - sleepStartTime
            saveSleepDuration(duration)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}