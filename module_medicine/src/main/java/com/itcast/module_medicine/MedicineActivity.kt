package com.itcast.module_medicine

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
import com.itcast.lib_base1.NotificationUtil
import com.itcast.module.medicine.R
import java.text.SimpleDateFormat
import java.util.*

class MedicineActivity : Activity() {

    private lateinit var tvEmptyTip: TextView
    private lateinit var llContainer: LinearLayout
    private lateinit var scrollContent: ScrollView
    private lateinit var toggleAlert: ToggleButton

    // 打卡控件
    private lateinit var tvTodayState: TextView
    private lateinit var todayGray: View
    private lateinit var todayGreen: View

    private val gson = Gson()
    private val medicineList = mutableListOf<Medicine>()
    private lateinit var spConfig: SharedPreferences
    private lateinit var spCheck: SharedPreferences

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_medicine)

        tvEmptyTip = findViewById(R.id.tv_empty_tip)
        llContainer = findViewById(R.id.ll_medicine_list)
        scrollContent = findViewById(R.id.scroll_content)
        toggleAlert = findViewById(R.id.toggle_alert)

        // 绑定打卡控件
        tvTodayState = findViewById(R.id.tv_today_state)
        todayGray = findViewById(R.id.today_gray_view)
        todayGreen = findViewById(R.id.today_green_view)

    spConfig = getSharedPreferences(AppPrefs.MEDICINE_CONFIG, MODE_PRIVATE)
    spCheck = getSharedPreferences(AppPrefs.MEDICINE_CHECK, MODE_PRIVATE)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_add_medicine).setOnClickListener {
            startActivity(Intent(this, AddMedicineActivity::class.java))
        }

        // 跳转历史打卡
        findViewById<Button>(R.id.btn_medicine_history).setOnClickListener {
            startActivity(Intent(this, MedicineCheckHistoryActivity::class.java))
        }

        val isEnabled = spConfig.getBoolean("alert_enabled", true)
        toggleAlert.isChecked = isEnabled
        toggleAlert.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) saveAlertConfig(true)
            else checkPasswordBeforeClose()
        }

        NotificationUtil(this).createNotificationChannel()
        loadMedicineData()
        refreshTodayCheckUI()
    }

    // 刷新今日打卡UI 三色状态
    private fun refreshTodayCheckUI() {
        val today = dateFormat.format(Date())
        val take = spCheck.getInt("medicine_take_$today", 0)
        val total = spCheck.getInt("medicine_total_$today", 2)

        // 获取并修改布局参数
        val grayParams = todayGray.layoutParams as LinearLayout.LayoutParams
        val greenParams = todayGreen.layoutParams as LinearLayout.LayoutParams

        when {
            take <= 0 -> {
                // 全灰 未打卡
                tvTodayState.text = "今日未打卡"
                tvTodayState.setTextColor(0xff999999.toInt())

                grayParams.weight = 1f
                greenParams.weight = 1f
                todayGray.layoutParams = grayParams
                todayGreen.layoutParams = greenParams

                todayGray.setBackgroundColor(0xffcccccc.toInt())
                todayGreen.setBackgroundColor(0xffcccccc.toInt())
            }
            take < total -> {
                // 一半绿一半灰
                tvTodayState.text = "今日打卡已完成一半"
                tvTodayState.setTextColor(0xFFFF9800.toInt())

                grayParams.weight = 1f
                greenParams.weight = 1f
                todayGray.layoutParams = grayParams
                todayGreen.layoutParams = greenParams

                todayGray.setBackgroundColor(0xffcccccc.toInt())
                todayGreen.setBackgroundColor(0xff4CAF50.toInt())
            }
            else -> {
                // 全绿 完成
                tvTodayState.text = "今日打卡已完成"
                tvTodayState.setTextColor(0xff4CAF50.toInt())

                grayParams.weight = 0f
                greenParams.weight = 2f
                todayGray.layoutParams = grayParams
                todayGreen.layoutParams = greenParams

                todayGray.setBackgroundColor(0xff4CAF50.toInt())
                todayGreen.setBackgroundColor(0xff4CAF50.toInt())
            }
        }
    }

    // 密码、药品列表逻辑不变
    private fun checkPasswordBeforeClose(){
        val pwd = spConfig.getString("alert_password","")
        if(pwd.isNullOrEmpty()) showSetPasswordDialog()
        else showInputPasswordDialog(pwd)
    }

    private fun showInputPasswordDialog(realPwd:String){
        val edit = EditText(this)
        AlertDialog.Builder(this)
            .setTitle("关闭需要验证")
            .setView(edit)
            .setPositiveButton("确定"){_,_ ->
                val input = edit.text.toString().trim()
                if(input == realPwd){
                    saveAlertConfig(false)
                    Toast.makeText(this,"已关闭提醒",Toast.LENGTH_SHORT).show()
                }else{
                    toggleAlert.isChecked = true
                    Toast.makeText(this,"密码错误",Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消"){_,_ -> toggleAlert.isChecked = true }
            .show()
    }

    private fun showSetPasswordDialog(){
        val edit = EditText(this)
        AlertDialog.Builder(this)
            .setTitle("设置关闭密码")
            .setView(edit)
            .setPositiveButton("确定"){_,_ ->
                val p = edit.text.toString().trim()
                if(p.length in 4..6){
                    spConfig.edit().putString("alert_password",p).apply()
                    saveAlertConfig(false)
                }else{
                    toggleAlert.isChecked = true
                }
            }
            .setNegativeButton("取消"){_,_ -> toggleAlert.isChecked = true }
            .show()
    }

    private fun saveAlertConfig(enabled:Boolean){
        spConfig.edit().putBoolean("alert_enabled",enabled).apply()
    }

    private fun loadMedicineData(){
    val sp = getSharedPreferences(AppPrefs.MEDICINE_SP, MODE_PRIVATE)
        val json = sp.getString("medicine_list","")
        if(json.isNullOrEmpty()){
            tvEmptyTip.visibility = View.VISIBLE
            scrollContent.visibility = View.GONE
            return
        }
        val type = object : TypeToken<MutableList<Medicine>>(){}.type
        medicineList.clear()
        medicineList.addAll(gson.fromJson(json,type))
        if(medicineList.isEmpty()){
            tvEmptyTip.visibility = View.VISIBLE
            scrollContent.visibility = View.GONE
        }else{
            tvEmptyTip.visibility = View.GONE
            scrollContent.visibility = View.VISIBLE
            showMedicineItem()
        }
    }

    private fun showMedicineItem(){
        llContainer.removeAllViews()
        medicineList.forEachIndexed { index, medicine ->
            val itemLayout = LinearLayout(this)
            itemLayout.orientation = LinearLayout.HORIZONTAL
            itemLayout.setPadding(12,12,12,12)
            itemLayout.setBackgroundColor(0xfff5f5f5.toInt())
            itemLayout.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }

            val textLayout = LinearLayout(this)
            textLayout.orientation = LinearLayout.VERTICAL
            textLayout.layoutParams = LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f)

            val tvName = TextView(this).apply {
                text = "药品：${medicine.name}"
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val tvPill = TextView(this).apply {
                text = "用量：${medicine.pillNum} 粒"
                textSize = 16f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val tvTime = TextView(this).apply {
                text = "时间：${medicine.timeList.joinToString("、")}"
                textSize = 16f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val tvDesc = TextView(this).apply {
                text = "备注：${medicine.desc}"
                textSize = 15f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }

            // 尝试启用自动缩放（若平台支持），提高对大字体设置的适配
            try {
                val enableAutosize = resources.getBoolean(com.itcast.module.medicine.R.bool.enable_text_autosize)
                if (enableAutosize) {
                    tvName.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
                    tvPill.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
                    tvTime.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
                    tvDesc.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
                }
            } catch (ignored: Throwable) {
                // 部分旧系统可能不支持自动缩放，忽略
            }

            textLayout.addView(tvName)
            textLayout.addView(tvPill)
            textLayout.addView(tvTime)
            textLayout.addView(tvDesc)

            val btnDel = Button(this).apply {
                text = "删除"
                setBackgroundColor(0xffff4444.toInt())
                setTextColor(Color.WHITE)
                textSize = 16f
            }
            btnDel.setOnClickListener {
                medicineList.removeAt(index)
                saveToLocal()
                loadMedicineData()
            }
            itemLayout.addView(textLayout)
            itemLayout.addView(btnDel)
            llContainer.addView(itemLayout)
        }
    }

    private fun saveToLocal(){
        val sp = getSharedPreferences(AppPrefs.MEDICINE_SP,MODE_PRIVATE)
        sp.edit().putString("medicine_list",gson.toJson(medicineList)).apply()
    }

    override fun onResume() {
        super.onResume()
        refreshTodayCheckUI()
    }
}