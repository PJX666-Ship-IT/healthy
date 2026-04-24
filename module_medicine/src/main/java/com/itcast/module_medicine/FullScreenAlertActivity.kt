package com.itcast.module_medicine

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import com.itcast.module.medicine.R

class FullScreenAlertActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 锁屏也能弹出
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    or WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                    or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        setContentView(R.layout.activity_full_screen_alert)

        val name = intent.getStringExtra("name") ?: ""
        val pill = intent.getStringExtra("pill") ?: ""

        findViewById<TextView>(R.id.tv_title).text = "💊 该吃药啦！"
        findViewById<TextView>(R.id.tv_name).text = "药品：$name"
        findViewById<TextView>(R.id.tv_pill).text = "一次服用：$pill 粒"

        findViewById<Button>(R.id.btn_ok).setOnClickListener {
            finish()
        }
    }
}