package com.itcast.lib_remind

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class WeeklyReportReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent?) {
        val spSet = ctx.getSharedPreferences("health_setting", Context.MODE_PRIVATE)
        val enabled = spSet.getBoolean("weekly_send_enabled", false)
        if (!enabled) return

        // 获取第一个子女号码
        val spContact = ctx.getSharedPreferences("contact_db", Context.MODE_PRIVATE)
        val contacts = spContact.getStringSet("phone_list", emptySet())?.toList() ?: emptyList()
        if (contacts.isEmpty()) return

        val phone = contacts.first().trim()
        if (phone.isEmpty()) return

        // 生成周报
        val report = generateWeekReport(ctx)

        // 发送短信（先检查权限）
        try {
            val pm = ctx.checkSelfPermission(Manifest.permission.SEND_SMS)
            if (pm != PackageManager.PERMISSION_GRANTED) {
                // 无短信权限，记录并退出
                return
            }
            SmsManager.getDefault().sendTextMessage(phone, null, report, null, null)
            Toast.makeText(ctx, "✅ 本周健康周报已发送给子女", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.e("WeeklyReportReceiver", "发送周报短信失败", e)
        }
    }

    // 生成周报内容
    private fun generateWeekReport(ctx: Context): String {
        val sp = ctx.getSharedPreferences("health_history", Context.MODE_PRIVATE)
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        var abnormalCount = 0
        var totalRecords = 0
        val weekTips = mutableListOf<String>()

        for (i in 0..6) {
            val date = df.format(cal.time)
            val r = sp.getString(date, "") ?: ""
            if (r.isBlank()) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                continue
            }
            totalRecords++

            var sys = 0
            var dia = 0
            var hr = 0
            var step = 0
            var sleep = 0.0

            r.split("\n").forEach { line ->
                try {
                    if (line.contains("收缩压")) sys = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    if (line.contains("舒张压")) dia = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    if (line.contains("心率")) hr = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    if (line.contains("步数")) step = line.filter { it.isDigit() }.toIntOrNull() ?: 0
                    if (line.contains("睡眠")) sleep = line.split(":").last().trim().toDoubleOrNull() ?: 0.0
                } catch (e: Exception) {
                    Log.e("WeeklyReportReceiver", "解析周报数据时出错", e)
                }
            }

            if (sys > 140 || dia > 90) {
                abnormalCount++
                weekTips.add("血压偏高")
            }
            if (hr > 100 || hr < 60) {
                abnormalCount++
                weekTips.add("心率异常")
            }
            if (step < 5000) weekTips.add("步数不足")
            if (sleep < 6) weekTips.add("睡眠不足")

            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        val tips = weekTips.distinct().joinToString("、")
        return """
            【健康周报】
            本周记录：$totalRecords 天
            异常天数：$abnormalCount 天
            注意事项：${if (tips.isEmpty()) "正常" else tips}
            请多关心家人健康！
        """.trimIndent()
    }
}