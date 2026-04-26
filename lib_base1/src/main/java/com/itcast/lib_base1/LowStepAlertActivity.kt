package com.itcast.lib.base1

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import com.itcast.lib.base1.R

class LowStepAlertActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        setContentView(R.layout.dialog_low_step)

        findViewById<Button>(R.id.btn_ok).setOnClickListener {
            finish()
        }
    }
}