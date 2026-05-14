package com.itcast.module_health

import android.app.Activity
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import com.itcast.lib_base1.AppPrefs
import com.itcast.module.health.R
import java.text.SimpleDateFormat
import java.util.*

class DoctorAdviceActivity : Activity() {

    private lateinit var tvAdvice: TextView
    private lateinit var sp: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_doctor_advice)

        tvAdvice = findViewById(R.id.tv_advice)
        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        sp = getSharedPreferences(AppPrefs.HEALTH_DATA, MODE_PRIVATE)
        showAdviceByYesterdayData()
    }

    private fun showAdviceByYesterdayData() {
        val yesterday = getYesterdayDate()

        val bpHigh = sp.getInt("bp_high_$yesterday", -1)
        val bpLow = sp.getInt("bp_low_$yesterday", -1)
        val sugar = sp.getFloat("sugar_$yesterday", -1f)
        val step = sp.getInt("step_$yesterday", -1)
        val sleepHour = sp.getFloat("sleep_$yesterday", -1f)

        // 用药状态
        val medicineStatus = sp.getString("medicine_$yesterday", "none")
        // 打卡次数
        val takeCount = sp.getInt("medicine_take_$yesterday", 0)
        val totalCount = sp.getInt("medicine_total_$yesterday", 0)

        if (bpHigh == -1 && bpLow == -1 && sugar == -1f && step == -1 && sleepHour == -1f
            && medicineStatus == "none" && totalCount == 0
        ) {
            tvAdvice.text = "📝 你还没有任何健康记录，医师暂时无法给出建议。\n\n" +
                    "请先记录血压、血糖、运动、睡眠等数据。\n\n" +
                    "医师会通过前一天的数据给你最恰当的建议"
            return
        }

        val sb = StringBuilder()
        sb.append("📅 日期：$yesterday（前一天数据）\n\n")

        // ========== 用药打卡（仅在有用药计划时显示详细次数） ==========
        if (totalCount > 0) {
            sb.append("【用药打卡情况】\n")
            sb.append("• 每日计划：$totalCount 次\n")
            sb.append("• 已打卡：$takeCount 次\n")

            when {
                takeCount <= 0 -> sb.append("❌ 未打卡\n")
                takeCount < totalCount -> sb.append("⚠️ 打卡完成一半\n")
                else -> sb.append("✅ 打卡已全部完成\n")
            }

            when (medicineStatus) {
                "normal" -> sb.append("• 整体：按时服药 ✅\n\n")
                "late" -> sb.append("• 整体：延迟服药 ⚠️\n\n")
                "miss" -> sb.append("• 整体：漏服 ❌\n\n")
                else -> sb.append("\n")
            }
        } else if (medicineStatus != "none") {
            // 没有计划但记录了状态（理论上不会，但保留兼容）
            sb.append("【用药状态】\n")
            when (medicineStatus) {
                "normal" -> sb.append("按时服药 ✅\n\n")
                "late" -> sb.append("延迟服药 ⚠️\n\n")
                "miss" -> sb.append("漏服 ❌\n\n")
                else -> sb.append("\n")
            }
        }

        // 血压
        if (bpHigh != -1 && bpLow != -1) {
            sb.append("【血压情况】\n")
            when {
                bpHigh >= 140 || bpLow >= 90 -> sb.append("⚠️ 血压偏高 → 少盐饮食、多休息、避免情绪激动。\n\n")
                bpHigh < 90 || bpLow < 60 -> sb.append("⚠️ 血压偏低 → 起身动作慢一点，防止头晕。\n\n")
                else -> sb.append("✅ 血压正常 → 继续保持良好状态。\n\n")
            }
        }

        // 血糖
        if (sugar != -1f) {
            sb.append("【血糖情况】\n")
            when {
                sugar >= 7.0f -> sb.append("⚠️ 血糖偏高 → 控制主食、甜食，饭后散步。\n\n")
                sugar < 3.9f -> sb.append("⚠️ 血糖偏低 → 及时补充食物，避免低血糖。\n\n")
                else -> sb.append("✅ 血糖正常 → 饮食规律，状态良好。\n\n")
            }
        }

        // 步数
        if (step != -1) {
            sb.append("【运动情况】\n")
            when {
                step < 2000 -> sb.append("⚠️ 运动偏少 → 建议每天慢走 3000~6000 步。\n\n")
                step > 8000 -> sb.append("⚠️ 运动偏多 → 中老年量力而行，不要过度运动。\n\n")
                else -> sb.append("✅ 运动量适中 → 有助健康，继续保持。\n\n")
            }
        }

        // 睡眠
        if (sleepHour != -1f) {
            sb.append("【睡眠情况】\n")
            when {
                sleepHour < 5 -> sb.append("⚠️ 睡眠不足 → 尽量 22:00 前入睡。\n\n")
                sleepHour > 9 -> sb.append("⚠️ 睡眠时间过长 → 白天适当活动，避免久躺。\n\n")
                else -> sb.append("✅ 睡眠良好 → 充足睡眠有助修复身体。\n\n")
            }
        }

        // 综合建议
        sb.append("【综合医师建议】\n")
        val hasProblem = (bpHigh >= 140) || (sugar >= 7.0f) || (step < 2000) || (sleepHour < 5)
                || (medicineStatus == "miss") || (totalCount > 0 && takeCount < totalCount)
        if (hasProblem) {
            sb.append("💡 建议规律作息、清淡饮食、按时服药、适度运动，身体会越来越稳定。")
        } else {
            sb.append("🎉 您昨天整体健康状况良好！继续保持健康生活方式。")
        }

        tvAdvice.text = sb.toString()
    }

    private fun getYesterdayDate(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(cal.time)
    }
}