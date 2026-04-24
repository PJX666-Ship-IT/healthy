package com.itcast.lib_remind

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import com.itcast.lib_base1.LowStepAlertActivity
import com.itcast.lib_base1.NotificationUtil

class StepCheckReceiver : BroadcastReceiver(), SensorEventListener {

    private var mContext: Context? = null

    override fun onReceive(context: Context, intent: Intent) {
        mContext = context
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor != null) {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val steps = event.values[0].toInt()
        val context = mContext ?: return

        if (steps < 2000) {
            // ====================== 我修复了这里 ======================
            val i = Intent(context, LowStepAlertActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            // ==========================================================

            val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val fullPi = PendingIntent.getActivity(context, 3001, i, piFlags)
            NotificationUtil(context).sendFullScreenNotification(
                title = "步数提醒",
                text = "今日步数偏低，建议活动",
                fullScreenPendingIntent = fullPi,
                notificationId = 3001
            )
        }

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sm.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}