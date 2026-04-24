package com.itcast.lib_remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.itcast.lib_base1.NotificationUtil

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val notificationUtil = NotificationUtil(context)
        notificationUtil.createNotificationChannel()

        // 直接用你已经写好的工具类发送通知
        notificationUtil.sendFullScreenNotification(
            title = "💊 用药提醒",
            text = "请按时服药",
            fullScreenPendingIntent = null, // 这里可以按你的需求传入 PendingIntent
            notificationId = 1001
        )
    }
}