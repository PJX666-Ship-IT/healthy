package com.itcast.module_health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.itcast.lib_base1.AppPrefs
import java.text.SimpleDateFormat
import java.util.*

class HealthSnapshotReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_HEALTH_SNAPSHOT = "com.itcast.healthy.ACTION_HEALTH_SNAPSHOT"
        const val ACTION_HEALTH_FINALIZE = "com.itcast.healthy.ACTION_HEALTH_FINALIZE"
    }

    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val sp = context.getSharedPreferences(AppPrefs.HEALTH_DATA, Context.MODE_PRIVATE)
            val now = Date()
            val date = dateFmt.format(now)
            val time = timeFmt.format(now)

            when (intent.action) {
                ACTION_HEALTH_SNAPSHOT -> {
                    val key = "snapshot_${date}_$time"
                    val finalRecord = buildFinalRecord(context, date) // ✅ 这里统一构建包含步数、睡眠的完整记录
                    sp.edit().putString(key, finalRecord).apply()
                    Log.i("HealthSnapshot", "快照已保存：$key")
                }

                ACTION_HEALTH_FINALIZE -> {
                    val prefix = "snapshot_${date}_"
                    val all = sp.all.keys.filter { it.startsWith(prefix) }.sorted()
                    if (all.isNotEmpty()) {
                        val lastKey = all.last()
                        val lastVal = sp.getString(lastKey, "") ?: ""
                        val finalKey = "final_${date}"
                        sp.edit().putString(finalKey, lastVal).apply()

                        val b = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED")
                        b.putExtra("date", date)
                        context.sendBroadcast(b)
                        Log.i("HealthSnapshot", "最终化完成：$finalKey")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("HealthSnapshot", "快照出错", e)
        }
    }

    // ======================
    // ✅ 核心：自动把 血压血糖 + 步数 + 睡眠 + 用药 合成一条完整健康数据
    // ======================
    private fun buildFinalRecord(context: Context, date: String): String {
        val spHealth = context.getSharedPreferences(AppPrefs.HEALTH_DATA, Context.MODE_PRIVATE)
        val spHistory = context.getSharedPreferences(AppPrefs.HEALTH_HISTORY, Context.MODE_PRIVATE)
        val spSleep = context.getSharedPreferences(AppPrefs.SLEEP_DB, Context.MODE_PRIVATE)

        // 1. 取最后一次血压血糖心率
        val dayData = spHistory.getString(date, "") ?: ""
        val parts = dayData.split("------------------------")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val lastRecord = if (parts.isNotEmpty()) parts.last() else ""

        // 2. 步数
        val step = spHealth.getInt("step_$date", 0)

        // 3. 睡眠
        val sleepMs = spSleep.getLong("sleep_$date", 0)
        val sleepHour = String.format("%.1f", sleepMs / 1000.0 / 3600)

        // 4. 用药
        val medicine = spHealth.getString("medicine_$date", "none")

        // 拼接最终完整记录
        val sb = StringBuilder()
        if (lastRecord.isNotEmpty()) {
            sb.append(lastRecord)
            sb.append("\n")
        }
        if (step > 0) {
            sb.append("步数：$step\n")
        }
        if (sleepMs > 0) {
            sb.append("睡眠：${sleepHour}h\n")
        }
        if (medicine != "none") {
            sb.append("用药状态：$medicine\n")
        }
        return sb.toString().trim()
    }
}
