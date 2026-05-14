package com.itcast.lib_base1

import android.Manifest
import android.app.NotificationChannel
import android.app.Notification
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

class NotificationUtil(private val context: Context) {

    private val CHANNEL_ID = "medicine_reminder_channel"
    private val CHANNEL_NAME = "用药提醒"
    private val NOTIFICATION_ID = 1001

    fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "用于用药与提醒的高优先级通知"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            // 使用系统默认提示音
            val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            channel.setSound(defaultSoundUri, audioAttr)

            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    fun sendFullScreenNotification(
        channelId: String = CHANNEL_ID,
        title: String,
        text: String,
        fullScreenPendingIntent: PendingIntent?,
        notificationId: Int = NOTIFICATION_ID
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // ensure channel exists
                createNotificationChannel()
            }

            // Android 13+ requires POST_NOTIFICATIONS permission
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val pm = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                if (pm != PackageManager.PERMISSION_GRANTED) {
                    // 无通知权限，直接启动 Activity
                    Log.w("NotificationUtil", "无 POST_NOTIFICATIONS 权限，直接启动 Activity")
                    fullScreenPendingIntent?.send()
                    return
                }
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setFullScreenIntent(fullScreenPendingIntent, true)

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notificationId, builder.build())
        } catch (e: Exception) {
            Log.e("NotificationUtil", "发送 full-screen 通知失败，降级启动 Activity", e)
            // 降级：直接启动 Activity
            try {
                fullScreenPendingIntent?.send()
            } catch (e2: Exception) {
                Log.e("NotificationUtil", "启动 Activity 也失败", e2)
            }
        }
    }
}