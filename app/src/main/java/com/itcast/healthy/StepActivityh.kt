package com.itcast.healthy

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Locale
import com.itcast.lib_remind.StepCheckReceiver
import java.util.*
import com.itcast.lib.base1.AppPrefs

class StepActivity : Activity(), SensorEventListener {

    companion object {
        private const val PREFS_NAME = "step_prefs"
        private const val KEY_BASE = "base_step"
        private const val KEY_DAY = "base_day"
    }

    private lateinit var tvStep: TextView
    private lateinit var tvTip: TextView
    private lateinit var sensorManager: SensorManager
    private var todayStep = 0
    private var baseStep = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_step)

        tvStep = findViewById(R.id.tv_step)
        tvTip = findViewById(R.id.tv_tip)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }
        setDailyCheckAlarm()
    }

    override fun onResume() {
        super.onResume()
        val stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (stepSensor == null) {
            Toast.makeText(this, "该设备不支持计步", Toast.LENGTH_SHORT).show()
            return
        }
        sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onPause() {
        super.onPause()
        // 注销监听，节省电量
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
            val totalSteps = event.values[0].toInt()

            // 读取保存的基线和日期
            val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedDay = prefs.getString(KEY_DAY, null)
            val todayStr = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())

            if (savedDay == null || savedDay != todayStr) {
                // 跨天或首次启动：以当前累计值为基线
                prefs.edit().putString(KEY_DAY, todayStr).putInt(KEY_BASE, totalSteps).apply()
                baseStep = totalSteps
                todayStep = 0
            } else {
                baseStep = prefs.getInt(KEY_BASE, totalSteps)
                val delta = totalSteps - baseStep
                if (delta >= 0) {
                    todayStep = delta
                } else {
                    // 传感器可能重置（如设备重启），重新设置基线
                    prefs.edit().putInt(KEY_BASE, totalSteps).apply()
                    baseStep = totalSteps
                    todayStep = 0
                }
            }

            tvStep.text = todayStep.toString()
            updateTip()

            // 将当天步数写入到全局健康数据 prefs，供统计页面读取
            try {
                val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val spHealth = getSharedPreferences(AppPrefs.HEALTH_DATA, Context.MODE_PRIVATE)
                spHealth.edit().putInt("step_$dateKey", todayStep).apply()
            } catch (e: Exception) {
                // 忽略写入失败
            }
        }
    }

    private fun updateTip() {
        if (todayStep < 2000) {
            tvTip.text = "步数较少，建议多走动"
            tvTip.setTextColor(0xFFFF4444.toInt())
        } else {
            tvTip.text = "运动量良好"
            tvTip.setTextColor(0xFF4CAF50.toInt())
        }
    }

    private fun setDailyCheckAlarm() {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        val intent = Intent(this, StepCheckReceiver::class.java)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val pending = PendingIntent.getBroadcast(this, 1003, intent, pendingFlags)
        val alarm = getSystemService(ALARM_SERVICE) as AlarmManager
        alarm.setRepeating(
            AlarmManager.RTC,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}