package com.itcast.module_health

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class RecordActivity : Activity() {

    private lateinit var sp: SharedPreferences
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_record)

    sp = getSharedPreferences(AppPrefs.HEALTH_HISTORY, MODE_PRIVATE)

        val btnBack = findViewById<Button>(R.id.btn_back)
        val btnHistory = findViewById<Button>(R.id.btn_history)
        val etHigh = findViewById<EditText>(R.id.et_high_pressure)
        val etLow = findViewById<EditText>(R.id.et_low_pressure)
        val etSugar = findViewById<EditText>(R.id.et_blood_sugar)
        val btnSave = findViewById<Button>(R.id.btn_save)
        val tvResult = findViewById<TextView>(R.id.tv_result)
        val btnUndo = findViewById<Button>(R.id.btn_undo)
        val btnClear = findViewById<Button>(R.id.btn_clear_today)

        // 用于撤销：保存前的原始当天数据
        var previousData: String? = null
        var undoRunnable: Runnable? = null

        btnBack.setOnClickListener { finish() }

        // 进入历史记录
        btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        btnSave.setOnClickListener {
            val highStr = etHigh.text.toString().trim()
            val lowStr = etLow.text.toString().trim()
            val sugarStr = etSugar.text.toString().trim()

            if (highStr.isBlank() || lowStr.isBlank() || sugarStr.isBlank()) {
                Toast.makeText(this, "请填写完整数据！", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val high = highStr.toIntOrNull() ?: 0
            val low = lowStr.toIntOrNull() ?: 0
            val sugar = sugarStr.toFloatOrNull() ?: 0f

            val date = dateFormat.format(Date())
            val time = timeFormat.format(Date())

            // 限制：每天最多允许 3 条记录
            val existing = sp.getString(date, "") ?: ""
            val existingEntries = if (existing.isBlank()) emptyList() else existing.split("------------------------").map { it.trim() }.filter { it.isNotEmpty() }
            if (existingEntries.size >= 3) {
                Toast.makeText(this, "\u4e00\u65e5\u4e0a\u9650\u8bb0\u5f55 3 \u6b21\uff0c\u8bf7\u786e\u8ba4\u6210\u6b63\u7684\u7b2c\u4e00\u6b21\u8bb0\u5f55", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // 异常判断
            val highErr = (high > 140 || high < 90)
            val lowErr = (low > 90 || low < 60)
            val sugarErr = (sugar > 7.0 || sugar < 3.9)

            val highTip = if (highErr) "【异常】" else ""
            val lowTip = if (lowErr) "【异常】" else ""
            val sugarTip = if (sugarErr) "【异常】" else ""

            val record = """
                日期：$date
                时间：$time
                收缩压：$high $highTip
                舒张压：$low $lowTip
                血糖：$sugar $sugarTip
                ------------------------
            """.trimIndent()

            val old = sp.getString(date, "") ?: ""
            val all = if (old.isBlank()) record else "$old\n$record"
            sp.edit().putString(date, all).apply()

            // 广播通知：已保存健康数据，其他页面可据此刷新
            val updateIntent = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED")
            updateIntent.putExtra("date", date)
            sendBroadcast(updateIntent)

            tvResult.text = "✅ 保存成功！"
            etHigh.text.clear()
            etLow.text.clear()
            etSugar.text.clear()
            Toast.makeText(this, "已保存到历史记录", Toast.LENGTH_SHORT).show()

            // 保存完成后：记录上一次的数据以便撤销，并显示撤销按钮（8秒可撤销）
            previousData = old
            btnUndo.visibility = android.view.View.VISIBLE
            // 取消旧的 runnable
            undoRunnable?.let { android.os.Handler(android.os.Looper.getMainLooper()).removeCallbacks(it) }
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            undoRunnable = Runnable {
                btnUndo.visibility = android.view.View.GONE
            }
            handler.postDelayed(undoRunnable!!, 8000)

            btnUndo.setOnClickListener {
                // 恢复之前的历史（可能为空）
                sp.edit().putString(date, previousData ?: "").apply()
                // 同步删除 HEALTH_DATA snapshot/final 当天的条目（谨慎：若用户手动修改则可能覆盖）
                val spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
                val keysToRemove = spHealth.all.keys.filter { it.startsWith("snapshot_${date}_") || it == "final_${date}" }
                val ed = spHealth.edit()
                keysToRemove.forEach { ed.remove(it) }
                ed.apply()
                // 广播并刷新
                val b = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED")
                b.putExtra("date", date)
                sendBroadcast(b)
                btnUndo.visibility = android.view.View.GONE
                Toast.makeText(this, "已撤销本次保存", Toast.LENGTH_SHORT).show()
                // 清除 runnable
                undoRunnable?.let { handler.removeCallbacks(it) }
            }
        }

        // 清除当天记录按钮（与 HistoryActivity 行为一致）
        btnClear.setOnClickListener {
            val date = dateFormat.format(Date())
            android.app.AlertDialog.Builder(this)
                .setTitle("确认清除")
                .setMessage("确定要删除 $date 的所有记录吗？此操作不可恢复。")
                .setPositiveButton("删除") { _, _ ->
                    sp.edit().remove(date).apply()
                    val spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
                    val keysToRemove = spHealth.all.keys.filter { it.startsWith("snapshot_${date}_") || it == "final_${date}" }
                    val ed = spHealth.edit()
                    keysToRemove.forEach { ed.remove(it) }
                    ed.apply()
                    val b = Intent("com.itcast.healthy.ACTION_HEALTH_SAVED")
                    b.putExtra("date", date)
                    sendBroadcast(b)
                    tvResult.text = "已删除当天记录"
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }
}