package com.itcast.module_health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.itcast.lib_base1.AppPrefs
import com.itcast.lib_base1.Medicine
import com.itcast.lib_remind.MedicineReceiver

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_BOOT_COMPLETED == intent.action) {
            rebuildAllAlarms(context)
        }
    }

    private fun rebuildAllAlarms(context: Context) {
        val sp = context.getSharedPreferences(AppPrefs.MEDICINE_SP, Context.MODE_PRIVATE)
        val json = sp.getString("medicine_list", "") ?: return
        if (json.isEmpty()) return

        val type = object : TypeToken<List<Medicine>>() {}.type
        val list: List<Medicine> = Gson().fromJson(json, type)
        list.forEach { med ->
            med.timeList.forEach { time ->
                val parts = time.split(":")
                if (parts.size == 2) {
                    val hour = parts[0].toIntOrNull() ?: return@forEach
                    val minute = parts[1].toIntOrNull() ?: return@forEach
                    MedicineReceiver.setReminderAlarm(
                        context, med.id, hour, minute,
                        med.pillNum, med.name, med.desc, false
                    )
                }
            }
        }
    }
}
