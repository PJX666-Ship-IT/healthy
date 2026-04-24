package com.itcast.lib_base1

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.itcast.lib.base1.R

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
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
            }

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
                    // 无通知权限，记录并降级为不使用 full-screen intent
                    Log.w("NotificationUtil", "无 POST_NOTIFICATIONS 权限，降级通知显示")
                    val builder = NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(title)
                        .setContentText(text)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(notificationId, builder.build())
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
            Log.e("NotificationUtil", "发送 full-screen 通知失败", e)
        }
    }
}