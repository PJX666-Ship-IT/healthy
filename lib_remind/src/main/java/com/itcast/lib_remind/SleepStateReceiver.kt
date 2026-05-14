package com.itcast.lib_remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.*

class SleepStateReceiver : BroadcastReceiver() {

    companion object {
        private var sleepStartTime: Long = 0L  // 静态变量，跨实例保持
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onReceive(context: Context, intent: Intent) {
        val sp = context.getSharedPreferences("sleep_db", Context.MODE_PRIVATE)
        val action = intent.action

        when (action) {
            Intent.ACTION_SCREEN_OFF -> {
                // 只在夜间（20:00~08:00）才开始计时，避免白天误记录
                if (isNightTime() && sleepStartTime == 0L) {
                    sleepStartTime = System.currentTimeMillis()
                }
            }
            Intent.ACTION_SCREEN_ON -> {
                if (sleepStartTime > 0L) {
                    val endTime = System.currentTimeMillis()
                    val duration = endTime - sleepStartTime
                    val today = dateFormat.format(Date())
                    val old = sp.getLong("sleep_$today", 0L)
                    sp.edit().putLong("sleep_$today", old + duration).apply()
                    sleepStartTime = 0L  // 重置
                }
            }
        }
    }

    // 判断是否是晚上 20:00 ~ 早上 08:00
    private fun isNightTime(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 20 || hour < 8
    }
}