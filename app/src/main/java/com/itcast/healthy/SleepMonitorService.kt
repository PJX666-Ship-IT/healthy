package com.itcast.healthy

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.IBinder
import java.text.SimpleDateFormat
import java.util.*

class SleepMonitorService : Service() {

    private var sleepStartTime = 0L
    private lateinit var sp: SharedPreferences

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (isNightTime()) {
                        startSleep()
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    stopSleep()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sp = getSharedPreferences("sleep_db", Context.MODE_PRIVATE)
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

    private fun startSleep() {
        // 避免重复开始计时（如果已经开始则忽略）
        if (sleepStartTime == 0L) {
            sleepStartTime = System.currentTimeMillis()
        }
    }

    private fun stopSleep() {
        if (sleepStartTime > 0) {
            val duration = System.currentTimeMillis() - sleepStartTime
            saveSleepDuration(duration)
            sleepStartTime = 0L
        }
    }

    private fun saveSleepDuration(duration: Long) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val old = sp.getLong("sleep_$today", 0)
        sp.edit().putLong("sleep_$today", old + duration).apply()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(screenReceiver)
        stopSleep()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}