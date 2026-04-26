package com.itcast.lib_remind

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.MedicineAlertActivity
import com.itcast.lib_base1.NotificationUtil
import java.util.Calendar

class MedicineReceiver : BroadcastReceiver() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val SMS_WAIT_TIME = 600000L // 10分钟

    override fun onReceive(ctx: Context, intent: Intent) {
        // ================ 新增：处理延后广播 ================
        if (intent.action == "com.itcast.health.ACTION_DELAY_MEDICINE") {
            val alarmId = intent.getIntExtra("alarm_id", -1)
            val count = intent.getStringExtra("count") ?: "1"
            if (alarmId != -1) {
                startDelayRemind(ctx, alarmId, count)
            }
            return
        }
        // ====================================================

        val count = intent.getStringExtra("count") ?: "1"
        val note = intent.getStringExtra("note") ?: ""
        val hour = intent.getIntExtra("time_hour", -1)
        val minute = intent.getIntExtra("time_minute", -1)
        val seed = intent.getStringExtra("seed") ?: ""

        val base = if (hour >= 0 && minute >= 0) hour * 60 + minute else (System.currentTimeMillis() and 0xFFFF).toInt()
        val alarmId = base xor seed.hashCode()

        val sp = ctx.getSharedPreferences(AppPrefs.MEDICINE_CHECK, Context.MODE_PRIVATE)
        sp.edit().putBoolean("pending_$alarmId", true).apply()

        // 记录闹钟触发，便于在设备上无法收到通知时排查
        try {
            val prev = sp.getString("fire_log", "") ?: ""
            val entry = "${System.currentTimeMillis()}|fire|$alarmId|hour:$hour|min:$minute|note:$note"
            sp.edit().putString("fire_log", prev + entry + "\n").apply()
            sp.edit().putLong("last_fire_$alarmId", System.currentTimeMillis()).apply()
            Log.i("MedicineDebug", "Alarm fired: id=$alarmId hour=$hour minute=$minute note=$note")
        } catch (e: Exception) {
            Log.e("MedicineReceiver", "记录闹钟触发日志失败", e)
        }

        val alertIntent = Intent(ctx, MedicineAlertActivity::class.java).apply {
            putExtra("msg", "用药提醒\n服用：$count 粒\n备注：$note")
            putExtra("alarm_id", alarmId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val fullScreenPi = PendingIntent.getActivity(ctx, alarmId, alertIntent, flags)
        try {
            NotificationUtil(ctx).sendFullScreenNotification(
                title = "💊 用药提醒",
                text = "请按时服药：$count 粒",
                fullScreenPendingIntent = fullScreenPi,
                notificationId = alarmId
            )
            Log.i("MedicineDebug", "Notification sent for alarm:$alarmId")
            // 成功发送通知的记录
            try {
                val sentSp = ctx.getSharedPreferences(AppPrefs.MEDICINE_CHECK, Context.MODE_PRIVATE)
                sentSp.edit().putString("last_notify_$alarmId", System.currentTimeMillis().toString()).apply()
            } catch (e: Exception) {
                Log.e("MedicineReceiver", "记录通知发送时间失败", e)
            }
        } catch (e: Exception) {
            Log.e("MedicineDebug", "Notification failed for alarm:$alarmId err=${e.message}")
            Log.e("MedicineReceiver", "sendFullScreenNotification 失败", e)
            try {
                val errSp = ctx.getSharedPreferences(AppPrefs.MEDICINE_CHECK, Context.MODE_PRIVATE)
                val prev = errSp.getString("notify_error_log", "") ?: ""
                val entry = "${System.currentTimeMillis()}|notify_error|$alarmId|${e.message}\n"
                errSp.edit().putString("notify_error_log", prev + entry).apply()
            } catch (ee: Exception) {
                Log.e("MedicineReceiver", "写入通知错误日志失败", ee)
            }
        }

        // 兼容性增强：部分 ROM 会屏蔽 full-screen intent，主动尝试直接启动弹窗 Activity 作为降级
        try {
            ctx.startActivity(alertIntent)
        } catch (e: Exception) {
            Log.w("MedicineReceiver", "startActivity fallback failed", e)
        }

        try {
            val alarmMgr = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val nextCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                add(Calendar.DAY_OF_MONTH, 1)
            }

            val scheduleIntent = Intent(ctx, MedicineReceiver::class.java).apply {
                putExtra("count", count)
                putExtra("note", note)
                putExtra("time_hour", hour)
                putExtra("time_minute", minute)
                putExtra("seed", seed)
            }
            val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val pi = PendingIntent.getBroadcast(ctx, alarmId, scheduleIntent, piFlags)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmMgr.setExact(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pi)
            } else {
                alarmMgr.set(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pi)
            }
            Log.i("MedicineDebug", "Rescheduled next alarm: id=$alarmId at ${nextCal.time}")
        } catch (e: Exception) {
            Log.e("MedicineReceiver", "重新安排次日闹钟失败", e)
        }

        mainHandler.postDelayed({
            val confirmed = sp.getBoolean("confirmed_$alarmId", false)
            val delayed = sp.getBoolean("delayed_$alarmId", false)
            if (!confirmed && !delayed) {
                val cfg = ctx.getSharedPreferences(AppPrefs.MEDICINE_CONFIG, Context.MODE_PRIVATE)
                if (ctx.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                    return@postDelayed
                }
                val enabled = cfg.getBoolean("alert_enabled", true)
                if (enabled) {
                    sendSmsToFirstContact(ctx, count, note)
                }
            }
        }, SMS_WAIT_TIME)
    }

    companion object {
        fun startDelayRemind(ctx: Context, alarmId: Int, count: String) {
            val sp = ctx.getSharedPreferences(AppPrefs.MEDICINE_CHECK, Context.MODE_PRIVATE)
            sp.edit().putBoolean("delayed_$alarmId", true).apply()

            Handler(Looper.getMainLooper()).postDelayed({
                val stillConfirmed = sp.getBoolean("confirmed_$alarmId", false)
                if (!stillConfirmed) {
                    val alertIntent = Intent(ctx, MedicineAlertActivity::class.java).apply {
                        putExtra("msg", "【延后提醒】\n用药：$count 粒")
                        putExtra("alarm_id", alarmId)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }

                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                    val fullPi = PendingIntent.getActivity(ctx, alarmId + 1, alertIntent, flags)
                    NotificationUtil(ctx).sendFullScreenNotification(
                        title = "【延后提醒】",
                        text = "用药：$count 粒",
                        fullScreenPendingIntent = fullPi,
                        notificationId = alarmId + 1
                    )
                }
                sp.edit().putBoolean("delayed_$alarmId", false).apply()
            }, 600000L)
        }
    }

    private fun sendSmsToFirstContact(ctx: Context, count: String, note: String) {
        val sp = ctx.getSharedPreferences(AppPrefs.CONTACT_DB, Context.MODE_PRIVATE)
        val list = sp.getStringSet("phone_list", emptySet())?.toList() ?: emptyList()
        if (list.isEmpty()) return

        val phone = list.first().trim()
        val sms = """
            【用药超时提醒】
            家人未按时服药
            剂量：$count 粒
            备注：$note
        """.trimIndent()

        try {
            SmsManager.getDefault().sendTextMessage(phone, null, sms, null, null)
            Toast.makeText(ctx, "已通知第一位紧急联系人", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("MedicineReceiver", "发送短信失败: $phone", e)
        }
    }
}