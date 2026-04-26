package com.itcast.module_health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.AlarmManager
import android.app.PendingIntent
import android.os.Build
import android.util.Log
import java.util.*

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

                val times = listOf("12:00", "18:00", "23:30")
                times.forEachIndexed { idx, tm ->
                    val parts = tm.split(":")
                    val hour = parts[0].toInt()
                    val minute = parts[1].toInt()
                    val it = Intent(HealthSnapshotReceiver.ACTION_HEALTH_SNAPSHOT)
                    val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                    val pi = PendingIntent.getBroadcast(context, 2000 + idx, it, piFlags)

                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, if (hour == 24) 0 else hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        alarmManager.setExact(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    } else {
                        alarmManager.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                    }
                }

                val finIntent = Intent(HealthSnapshotReceiver.ACTION_HEALTH_FINALIZE)
                val finPi = PendingIntent.getBroadcast(context, 3001, finIntent, PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
                val finCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 1)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, finCal.timeInMillis, finPi)
                }
            } catch (e: Exception) {
                Log.e("BootReceiver", "failed to schedule snapshots", e)
            }
        }
    }
}
