package com.itcast.lib_remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class StepCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // 通过字符串启动 StepBackgroundService，避免跨模块直接依赖
        val serviceIntent = Intent().apply {
            setClassName(context.packageName, "com.itcast.healthy.StepBackgroundService")
            action = "CHECK_LOW_STEP"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}