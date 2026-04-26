package com.itcast.module_health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.itcast.lib_base1.AppPrefs
import java.text.SimpleDateFormat
import java.util.*

/**
 * 接收定时快照和最终写入事件：
 * - ACTION_HEALTH_SNAPSHOT: 在 12:00/18:00/24:00 触发，写入 snapshot_yyyy-MM-dd_HH:mm
 * - ACTION_HEALTH_FINALIZE: 在 01:00 触发，读取当天所有 snapshot 并将最后一次写入 HEALTH_DATA 的 final_yyyy-MM-dd
 */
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
                    // 将当前快照写入 snapshot_yyyy-MM-dd_HH:mm
                    val key = "snapshot_${date}_$time"
                    // 从 HEALTH_HISTORY 读取当天最后一条记录（若有）并保存为快照内容
                    val hist = context.getSharedPreferences(AppPrefs.HEALTH_HISTORY, Context.MODE_PRIVATE)
                    val dayData = hist.getString(date, "") ?: ""
                    // 只保存最后一条（若有）
                    val parts = dayData.split("------------------------").map { it.trim() }.filter { it.isNotEmpty() }
                    val last = if (parts.isNotEmpty()) parts.last() else dayData
                    sp.edit().putString(key, last).apply()
                    Log.i("HealthSnapshot", "snapshot saved: $key")
                }
                ACTION_HEALTH_FINALIZE -> {
                    // 在凌晨 1:00，读取当天所有 snapshot_*，取最新一个写入 final_yyyy-MM-dd
                    val prefix = "snapshot_${date}_"
                    val all = sp.all.keys.filter { it.startsWith(prefix) }.sorted()
                    if (all.isNotEmpty()) {
                        val lastKey = all.last()
                        val lastVal = sp.getString(lastKey, "") ?: ""
                        val finalKey = "final_${date}"
                        sp.edit().putString(finalKey, lastVal).apply()
                        Log.i("HealthSnapshot", "finalized $finalKey from $lastKey")
                        // 同时发出保存广播，通知 UI 刷新
                        val b = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED")
                        b.putExtra("date", date)
                        context.sendBroadcast(b)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("HealthSnapshot", "snapshot error", e)
        }
    }
}
