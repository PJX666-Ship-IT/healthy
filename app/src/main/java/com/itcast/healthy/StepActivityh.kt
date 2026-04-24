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
import com.itcast.lib_remind.StepCheckReceiver
import java.util.*

class StepActivity : Activity(), SensorEventListener {

    private lateinit var tvStep: TextView
    private lateinit var tvTip: TextView
    private lateinit var sensorManager: SensorManager
    private var todayStep = 0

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

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
            todayStep = event.values[0].toInt()
            tvStep.text = todayStep.toString()
            updateTip()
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