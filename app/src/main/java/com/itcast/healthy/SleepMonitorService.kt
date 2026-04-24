package com.itcast.healthy

import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.itcast.lib_remind.NightRestReceiver
import com.itcast.lib_remind.SleepStateReceiver

class SleepMonitorService : Service() {

    private lateinit var sleepReceiver: SleepStateReceiver
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())

    private val checkTask = object : Runnable {
        override fun run() {
            val checkIntent = Intent(this@SleepMonitorService, NightRestReceiver::class.java)
            sendBroadcast(checkIntent)
            handler.postDelayed(this, 180000) // 3分钟后再次检测
        }
    }

    // Service的onCreate() 不能带参数！
    override fun onCreate() {
        super.onCreate()

        // 申请部分唤醒锁，防止服务被系统休眠杀死
        val powerMgr = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerMgr.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "health:sleepLock")
        wakeLock?.acquire()

        // 注册屏幕开关广播，用于睡眠计时
        sleepReceiver = SleepStateReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(sleepReceiver, filter)

        // 启动夜间休息检测
        handler.post(checkTask)
    }

    override fun onDestroy() {
        super.onDestroy()
        // 清理资源，避免内存泄漏
        unregisterReceiver(sleepReceiver)
        wakeLock?.release()
        handler.removeCallbacks(checkTask)
    }

    override fun onBind(intent: Intent): IBinder? = null
}