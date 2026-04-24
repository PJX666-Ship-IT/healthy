package com.itcast.lib_remind

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.NightRestActivity
import com.itcast.lib_base1.NotificationUtil
import java.text.SimpleDateFormat
import java.util.*

class NightRestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val sp = context.getSharedPreferences(AppPrefs.REST_SP, Context.MODE_PRIVATE)
        val todayFlag = sp.getString("rest_tip_date", "")

        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(System.currentTimeMillis())
        if (todayFlag == nowDate) return

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour !in 0..1) return

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isScreenOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            powerManager.isInteractive
        } else {
            @Suppress("DEPRECATION")
            powerManager.isScreenOn
        }

        if (isScreenOn) {
            // ✅ 正确写法：在 apply 块里调用 addFlags
            val alertIntent = Intent(context, NightRestActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

            val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val fullPi = PendingIntent.getActivity(context, 2001, alertIntent, piFlags)
            NotificationUtil(context).sendFullScreenNotification(
                title = "休息提示",
                text = "现在是休息时间，建议放下手机休息",
                fullScreenPendingIntent = fullPi,
                notificationId = 2001
            )

            sp.edit().putString("rest_tip_date", nowDate).apply()
        }
    }
}