package com.itcast.lib_remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.itcast.lib.base1.AppPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SleepStateReceiver : BroadcastReceiver() {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private var sleepStartTime: Long = 0L

    override fun onReceive(context: Context, intent: Intent) {
    val sp = context.getSharedPreferences(AppPrefs.SLEEP_DB, Context.MODE_PRIVATE)
        val action = intent.action

        when (action) {
            // 熄屏：开始睡眠计时
            Intent.ACTION_SCREEN_OFF -> {
                sleepStartTime = System.currentTimeMillis()
            }
            // 亮屏：结束睡眠，保存时长
            Intent.ACTION_SCREEN_ON -> {
                if (sleepStartTime <= 0) return
                val endTime = System.currentTimeMillis()
                val duration = endTime - sleepStartTime
                val today = dateFormat.format(Date())

                // 累加当日睡眠时长
                val old = sp.getLong("sleep_$today", 0L)
                sp.edit().putLong("sleep_$today", old + duration).apply()

                sleepStartTime = 0L
            }
        }
    }
}