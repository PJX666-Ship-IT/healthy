package com.itcast.healthy

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import com.itcast.module_health.CallActivity
import com.itcast.module_health.DataActivity
import com.itcast.module_health.DoctorAdviceActivity
import com.itcast.module_health.RecordActivity
import com.itcast.module_medicine.MedicineActivity
import com.itcast.module_user.UserActivity

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 用药提醒
        findViewById<Button>(R.id.btn_medicine).setOnClickListener {
            startActivity(Intent(this, MedicineActivity::class.java))
        }
        // 血压血糖记录
        findViewById<Button>(R.id.btn_record).setOnClickListener {
            startActivity(Intent(this, RecordActivity::class.java))
        }
        // 一键呼叫子女
        findViewById<Button>(R.id.btn_call).setOnClickListener {
            startActivity(Intent(this, CallActivity::class.java))
        }
        // 健康数据
        findViewById<Button>(R.id.btn_data).setOnClickListener {
            startActivity(Intent(this, DataActivity::class.java))
        }
        // 计步运动
        findViewById<Button>(R.id.btn_step).setOnClickListener {
            startActivity(Intent(this, StepActivity::class.java))
        }
        // 睡眠监测
        findViewById<Button>(R.id.btn_sleep).setOnClickListener {
            startActivity(Intent(this, SleepActivity::class.java))
        }
        // 个人中心
        findViewById<Button>(R.id.btn_user).setOnClickListener {
            startActivity(Intent(this, UserActivity::class.java))
        }
        // 设置
        findViewById<Button>(R.id.btn_setting).setOnClickListener {
            startActivity(Intent(this, SettingActivity::class.java))
        }
        findViewById<Button>(R.id.btn_doctor_advice).setOnClickListener {
            startActivity(Intent(this, DoctorAdviceActivity::class.java))
        }
    }
}