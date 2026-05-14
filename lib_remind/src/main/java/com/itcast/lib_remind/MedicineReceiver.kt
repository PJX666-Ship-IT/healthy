package com.itcast.lib_remind

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.*

class MedicineReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val medicineId = intent.getStringExtra("medicine_id") ?: return
        val count = intent.getStringExtra("count") ?: "1"
        val note = intent.getStringExtra("note") ?: ""
        val desc = intent.getStringExtra("desc") ?: ""
        val hour = intent.getIntExtra("time_hour", -1)
        val minute = intent.getIntExtra("time_minute", -1)
        val isDelay = intent.getBooleanExtra("is_delay", false)
        val alarmId = generateAlarmId(medicineId, hour, minute)

        createNotificationChannel(ctx)

        val fullScreenIntent = Intent().apply {
            setClassName(ctx.packageName, "com.itcast.lib_base1.MedicineAlertActivity")
            putExtra("medicine_id", medicineId)
            putExtra("msg", "$note 每次 $count 粒，请及时服药")
            putExtra("alarm_id", alarmId)
            putExtra("count", count)
            putExtra("desc", desc)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            ctx, alarmId, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clickIntent = Intent().apply {
            setClassName(ctx.packageName, "com.itcast.lib_base1.MedicineAlertActivity")
            putExtra("medicine_id", medicineId)
            putExtra("msg", "$note 每次 $count 粒，请及时服药")
            putExtra("alarm_id", alarmId)
            putExtra("count", count)
            putExtra("desc", desc)
        }
        val clickPendingIntent = PendingIntent.getActivity(
            ctx, alarmId + 10000, clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setContentTitle("⏰ 吃药提醒")
            .setContentText("$note 每次 $count 粒")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(clickPendingIntent)
            .setAutoCancel(false)
            .setOngoing(true)
            .build()

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(alarmId, notification)

        if (!isDelay) {
            setReminderAlarm(ctx, medicineId, hour, minute, count, note, desc, false)
        }
    }

    private fun createNotificationChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "用药提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "准时弹出全屏吃药提醒界面"
                setShowBadge(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 500, 500)
                setBypassDnd(true)

                // 设置自定义提示音（res/raw/reminder_ring_30s.mp3）
                val soundUri = Uri.parse("android.resource://${ctx.packageName}/raw/reminder_ring_30s")
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)       // 闹钟用途，确保在静音/免打扰下也能响
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUri, audioAttributes)
            }
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "medicine_reminder_channel"

        fun generateAlarmId(medicineId: String, hour: Int, minute: Int): Int {
            return "med_${medicineId}_${hour}_${minute}".hashCode()
        }

        fun setReminderAlarm(
            context: Context,
            medicineId: String,
            hour: Int,
            minute: Int,
            count: String,
            note: String,
            desc: String,
            isDelay: Boolean = false
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val alarmId = generateAlarmId(medicineId, hour, minute)

            val intent = Intent(context, MedicineReceiver::class.java).apply {
                putExtra("medicine_id", medicineId)
                putExtra("count", count)
                putExtra("note", note)
                putExtra("desc", desc)
                putExtra("time_hour", hour)
                putExtra("time_minute", minute)
                if (isDelay) putExtra("is_delay", true)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context, alarmId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val triggerTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                if (!isDelay && timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_MONTH, 1)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, pendingIntent)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerTime.timeInMillis, null),
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP, triggerTime.timeInMillis, pendingIntent
                    )
                }
            }
        }

        fun cancelReminderAlarm(context: Context, medicineId: String, hour: Int, minute: Int) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val alarmId = generateAlarmId(medicineId, hour, minute)
            val intent = Intent(context, MedicineReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context, alarmId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }
}