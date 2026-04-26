package com.itcast.module_medicine

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.ToggleButton
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
import com.itcast.module.medicine.R
import java.security.MessageDigest

class MedicineActivity : Activity() {
    private val gson = Gson()
    private var recv: android.content.BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medicine)

        // 实时刷新接收器：当用药被确认或健康数据保存时刷新列表
        recv = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
                renderMedicineList()
            }
        }
        registerReceiver(recv, IntentFilter("com.itcast.healthy.ACTION_MEDICINE_CONFIRMED"))
        registerReceiver(recv, IntentFilter("com.itcast.healthy.ACTION_HEALTH_SAVED"))

        findViewById<Button>(R.id.btn_add_medicine).setOnClickListener {
            startActivity(Intent(this, AddMedicineActivity::class.java))
        }
        findViewById<Button>(R.id.btn_medicine_history).setOnClickListener {
            startActivity(Intent(this, MedicineCheckHistoryActivity::class.java))
        }

        findViewById<Button>(R.id.btn_back).setOnClickListener {
            finish()
        }

        val toggle = findViewById<ToggleButton>(R.id.toggle_alert)
        // default enabled
        val cfg = getSharedPreferences(AppPrefs.MEDICINE_CONFIG, MODE_PRIVATE)
        if (!cfg.contains("alert_enabled")) cfg.edit().putBoolean("alert_enabled", true).apply()
        toggle.isChecked = cfg.getBoolean("alert_enabled", true)

        toggle.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked) {
                // trying to turn off -> require password set/verify
                val pwd = cfg.getString("toggle_pwd", null)
                if (pwd.isNullOrEmpty()) {
                    // first time set password
                    showSetPasswordDialog { success ->
                        if (success) {
                            cfg.edit().putBoolean("alert_enabled", false).apply()
                            toggle.isChecked = false
                        } else {
                            toggle.isChecked = true
                        }
                    }
                } else {
                    showVerifyPasswordDialog(pwd) { ok ->
                        if (ok) {
                            cfg.edit().putBoolean("alert_enabled", false).apply()
                            toggle.isChecked = false
                        } else {
                            toggle.isChecked = true
                        }
                    }
                }
            } else {
                // enable without password
                cfg.edit().putBoolean("alert_enabled", true).apply()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        renderMedicineList()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            recv?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun renderMedicineList() {
        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, MODE_PRIVATE)
        val json = sp.getString("medicine_list", "")
        val listType = object : TypeToken<MutableList<Medicine>>() {}.type
        val list: MutableList<Medicine> = if (!json.isNullOrEmpty()) gson.fromJson(json, listType) else mutableListOf()

        val spCheck = getSharedPreferences(AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)

        val scroll = findViewById<ScrollView>(R.id.scroll_content)
        val container = findViewById<LinearLayout>(R.id.ll_medicine_list)
        container.removeAllViews()

        // 今日打卡统计
        var totalTimes = 0
        var completedTimes = 0

        if (list.isEmpty()) {
            scroll.visibility = View.GONE
            findViewById<TextView>(R.id.tv_empty_tip).visibility = View.VISIBLE

            // 清空打卡UI
            val tvToday = findViewById<TextView>(R.id.tv_today_state)
            val grayView = findViewById<View>(R.id.today_gray_view)
            val greenView = findViewById<View>(R.id.today_green_view)
            tvToday.text = "今日无用药计划"
            grayView.layoutParams = (grayView.layoutParams as LinearLayout.LayoutParams).apply { weight = 1f }
            greenView.layoutParams = (greenView.layoutParams as LinearLayout.LayoutParams).apply { weight = 0f }
            return
        } else {
            scroll.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tv_empty_tip).visibility = View.GONE
        }

        list.forEachIndexed { index, m ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(8, 8, 8, 8)
                }
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 12, 12, 12)
            }

            val wrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvTitle = TextView(this).apply {
                text = "${m.name}  ·  ${m.pillNum}粒"
                textSize = 18f
            }

            // 时间行
            val tvTime = TextView(this).apply {
                val sb = StringBuilder()
                sb.append("时间：")
                val parts = m.timeList.map { t ->
                    var status = "未知"
                    val p = t.split(":")
                    if (p.size >= 2) {
                        val h = p[0].toIntOrNull() ?: 0
                        val mm = p[1].toIntOrNull() ?: 0
                        var base = h * 60 + mm
                        var alarmId = base xor (m.name?.hashCode() ?: 0)
                        if (alarmId == Int.MIN_VALUE) alarmId = 0
                        if (alarmId < 0) alarmId = -alarmId

                        // 统计次数
                        totalTimes++
                        when {
                            spCheck.getBoolean("confirmed_$alarmId", false) -> {
                                completedTimes++
                                status = "已服药"
                            }
                            spCheck.getBoolean("delayed_$alarmId", false) -> status = "已延后"
                            spCheck.getBoolean("pending_$alarmId", false) -> status = "待处理"
                            else -> status = "未提醒"
                        }
                    }
                    "$t($status)"
                }
                sb.append(parts.joinToString("  "))
                text = sb.toString()
                textSize = 14f
                setPadding(0, 6, 0, 0)
            }

            // 备注行（放在时间下面）
            val tvDesc = TextView(this).apply {
                text = "备注：${m.desc}"
                textSize = 14f
                setPadding(0, 4, 0, 6)
            }

            wrap.addView(tvTitle)
            wrap.addView(tvTime)
            wrap.addView(tvDesc)

            val del = Button(this).apply {
                text = "删除"
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                setOnClickListener {
                    AlertDialog.Builder(this@MedicineActivity)
                        .setTitle("确认删除")
                        .setMessage("删除 ${m.name} 吗？")
                        .setPositiveButton("删除") { _, _ ->
                            list.removeAt(index)
                            sp.edit().putString("medicine_list", gson.toJson(list)).apply()
                            renderMedicineList()
                        }
                        .setNegativeButton("取消", null)
                        .show()
                }
            }

            row.addView(wrap)
            row.addView(del)
            container.addView(row)
        }

        // ========== 刷新今日打卡 UI（实时更新）==========
        val tvToday = findViewById<TextView>(R.id.tv_today_state)
        val grayView = findViewById<View>(R.id.today_gray_view)
        val greenView = findViewById<View>(R.id.today_green_view)

        if (totalTimes == 0) {
            tvToday.text = "今日无用药计划"
            grayView.layoutParams = (grayView.layoutParams as LinearLayout.LayoutParams).apply { weight = 1f }
            greenView.layoutParams = (greenView.layoutParams as LinearLayout.LayoutParams).apply { weight = 0f }
        } else {
            tvToday.text = "已完成：$completedTimes / 共 $totalTimes 次"
            greenView.layoutParams = (greenView.layoutParams as LinearLayout.LayoutParams).apply {
                weight = completedTimes.toFloat()
            }
            grayView.layoutParams = (grayView.layoutParams as LinearLayout.LayoutParams).apply {
                weight = (totalTimes - completedTimes).toFloat()
            }
        }
    }

    private fun showSetPasswordDialog(callback: (Boolean) -> Unit) {
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        et.filters = arrayOf(InputFilter.LengthFilter(6))

        AlertDialog.Builder(this)
            .setTitle("首次关闭请设置6位密码")
            .setView(et)
            .setPositiveButton("设置") { _, _ ->
                val v = et.text.toString().trim()
                if (v.length == 6) {
                    val sp = getSharedPreferences(AppPrefs.MEDICINE_CONFIG, MODE_PRIVATE)
                    sp.edit().putString("toggle_pwd", sha256(v)).putBoolean("alert_enabled", false).apply()
                    callback(true)
                } else {
                    callback(false)
                }
            }
            .setNegativeButton("取消") { _, _ -> callback(false) }
            .setCancelable(false)
            .show()
    }

    private fun showVerifyPasswordDialog(storedHash: String, callback: (Boolean) -> Unit) {
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        et.filters = arrayOf(InputFilter.LengthFilter(6))

        AlertDialog.Builder(this)
            .setTitle("请输入6位密码以关闭提醒")
            .setView(et)
            .setPositiveButton("确认") { _, _ ->
                val v = et.text.toString().trim()
                if (v.length == 6 && sha256(v) == storedHash) {
                    callback(true)
                } else {
                    AlertDialog.Builder(this)
                        .setTitle("错误")
                        .setMessage("密码错误，请重试")
                        .setPositiveButton("确定", null)
                        .show()
                    callback(false)
                }
            }
            .setNegativeButton("取消") { _, _ -> callback(false) }
            .setCancelable(false)
            .show()
    }

    private fun sha256(s: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(s.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}