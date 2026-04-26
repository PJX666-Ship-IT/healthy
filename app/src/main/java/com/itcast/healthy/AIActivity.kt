package com.itcast.healthy

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class AIActivity : Activity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var inputMsg: EditText
    private lateinit var btnSend: Button
    private lateinit var btnVoice: ImageButton
    private val messageList = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter

    private val REQUEST_VOICE_CODE = 100
    private val PERMISSION_RECORD = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai)

        // 进入页面 弹窗提示 2秒自动消失
        showDevTipDialog()

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        recyclerView = findViewById(R.id.chat_recycler)
        inputMsg = findViewById(R.id.input_msg)
        btnSend = findViewById(R.id.btn_send)
        btnVoice = findViewById(R.id.btn_voice)

        // 检查设备语音识别能力并设置视觉提示（但不阻止点击）；实际可用性在 checkMicPermission 内判断
        val recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(this)
        btnVoice.alpha = if (recognizerAvailable) 1.0f else 0.6f
        // 统一入口：在点击时再判断支持/权限
        btnVoice.setOnClickListener {
            checkMicPermission()
        }

        adapter = ChatAdapter(messageList)
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        addMessage("你好，我是健康AI助手，有哪里不舒服都可以直接问我～", false)

        btnSend.setOnClickListener {
            val text = inputMsg.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            addMessage(text, true)
            inputMsg.setText("")

            Handler(Looper.getMainLooper()).postDelayed({
                val reply = getSmartHealthReply(text) +
                        "\n\n温馨提示：以上内容仅作健康参考，身体不适请及时咨询专业医生。"
                addMessage(reply, false)
            }, 600)
        }

        btnVoice.setOnClickListener {
            checkMicPermission()
        }
    }

    // 2秒自动关闭 提示弹窗
    private fun showDevTipDialog() {
        val dialog = AlertDialog.Builder(this)
            .setMessage("本智能健康功能还在持续优化中，目前还有不足，敬请理解包容~")
            .setCancelable(false)
            .create()
        dialog.show()
        Handler(Looper.getMainLooper()).postDelayed({
            if (dialog.isShowing) dialog.dismiss()
        }, 2000)
    }

    // 麦克风权限
    private fun checkMicPermission() {
        // 先判断设备是否真正支持语音识别
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "当前设备不支持语音输入", Toast.LENGTH_SHORT).show()
            return
        }

        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(android.Manifest.permission.RECORD_AUDIO), PERMISSION_RECORD
            )
        } else {
            startVoiceInput()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_RECORD) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput()
            } else {
                Toast.makeText(this,"需要麦克风权限才能语音说话",Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 语音识别
    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "当前设备不支持语音输入", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请说出你的身体情况")
        }
        // 有些设备即便系统支持识别，也可能没有处理该 Intent 的 Activity，先检查再启动
        if (intent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "当前设备不支持语音输入", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            startActivityForResult(intent, REQUEST_VOICE_CODE)
        } catch (e: Exception) {
            // 捕获所有异常以避免在部分定制系统上崩溃
            Toast.makeText(this, "当前设备不支持语音输入", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VOICE_CODE && resultCode == RESULT_OK && data != null) {
            try {
                val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val text = results?.getOrNull(0)
                if (!text.isNullOrEmpty()) inputMsg.setText(text)
            } catch (e: Exception) {
                // 解析结果异常，忽略并提示
                Toast.makeText(this, "语音识别结果解析失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun addMessage(content: String, isUser: Boolean) {
        messageList.add(ChatMessage(content, isUser))
        adapter.notifyItemInserted(messageList.size - 1)
        recyclerView.scrollToPosition(messageList.size - 1)
    }

    // 最全 老人常见健康问题 全覆盖
    private fun getSmartHealthReply(question: String): String {
        return when {
            // 头疼 头晕 头胀
            question.contains("头疼") || question.contains("头痛")
                    || question.contains("头晕") || question.contains("头胀")
                    || question.contains("头昏") ->
                "头疼头晕建议：\n1. 立刻坐下或躺下休息，不要猛起猛站\n2. 保持环境安静，闭目放松\n3. 及时测量血压，很多不适都是血压波动引起\n4. 长期反复头晕头疼一定要去医院检查"

            // 发烧 感冒 咳嗽 喉咙痛
            question.contains("发烧") || question.contains("感冒")
                    || question.contains("咳嗽") || question.contains("喉咙痛")
                    || question.contains("流鼻涕") || question.contains("鼻塞") ->
                "感冒发烧护理：\n1. 多喝温水、多休息，不要劳累\n2. 饮食清淡，少吃生冷辛辣食物\n3. 低烧多休息观察，高烧合理使用退烧药\n4. 长时间不好、胸闷气喘要及时就医"

            // 高血压
            question.contains("血压") || question.contains("高血压")
                    || question.contains("高压高") || question.contains("低压高") ->
                "高血压日常注意：\n1. 少吃盐、咸菜、腌制品、肥肉\n2. 少生气、不熬夜、情绪平稳\n3. 降压药每天按时吃，不能自己乱停\n4. 早晚量血压，养成记录习惯"

            // 血糖 糖尿病
            question.contains("血糖") || question.contains("糖尿病")
                    || question.contains("血糖高") ->
                "血糖偏高注意：\n1. 少吃米饭、馒头、甜食、甜水果\n2. 多吃绿叶蔬菜，三餐定时定量\n3. 饭后慢走一会，帮助代谢血糖\n4. 严格按照医嘱用药，定期复查"

            // 失眠 睡不好
            question.contains("失眠") || question.contains("睡不着")
                    || question.contains("睡不好") || question.contains("多梦") ->
                "改善睡眠小方法：\n1. 睡前少看手机、不熬夜\n2. 晚上不喝茶、不喝酒、不吃太饱\n3. 每天固定时间睡觉起床\n4. 睡前泡脚、喝温牛奶有助入睡"

            // 心慌 胸闷 心脏
            question.contains("心慌") || question.contains("胸闷")
                    || question.contains("心跳快") || question.contains("气短") ->
                "心脏不适注意：\n1. 马上停下活动，安静坐着休息\n2. 避免劳累、生气、快走运动\n3. 饮食少油少盐，戒烟少酒\n4. 经常胸闷心慌，建议尽早检查心脏"

            // 胃痛 胃胀 肠胃
            question.contains("胃疼") || question.contains("胃痛")
                    || question.contains("胃胀") || question.contains("反酸")
                    || question.contains("肚子痛") ->
                "肠胃不舒服建议：\n1. 三餐规律，不吃太冷太硬太辣的食物\n2. 少吃油炸、甜食、夜宵\n3. 吃饭慢慢吃，不要暴饮暴食\n4. 长期胃痛反复，需要做胃部检查"

            // 便秘 拉肚子
            question.contains("便秘") || question.contains("大便干")
                    || question.contains("拉肚子") || question.contains("腹泻") ->
                "肠道调理建议：\n1. 便秘多喝温水、多吃蔬菜、粗粮\n2. 拉肚子吃清淡食物，不吃生冷油腻\n3. 养成每天固定排便的习惯\n4. 排便异常长时间不好及时就医"

            // 颈椎 脖子 肩膀
            question.contains("颈椎") || question.contains("脖子疼")
                    || question.contains("肩膀痛") || question.contains("肩酸") ->
                "肩颈颈椎保养：\n1. 不要长时间低头看手机\n2. 多抬头活动脖子，不要久坐不动\n3. 局部热敷、轻柔按摩缓解酸痛\n4. 枕头高低合适，保护颈椎"

            // 腰腿 关节 膝盖
            question.contains("腰痛") || question.contains("腿疼")
                    || question.contains("膝盖疼") || question.contains("关节痛")
                    || question.contains("老寒腿") ->
                "腰腿关节养护：\n1. 注意腿脚保暖，不要受凉吹风\n2. 少爬楼梯、少久站、少干重活\n3. 每天温水泡脚，适当热敷关节\n4. 关节经常疼痛建议去骨科看看"

            // 手麻 脚麻 麻木
            question.contains("手麻") || question.contains("脚麻")
                    || question.contains("麻木") || question.contains("手脚麻") ->
                "手脚麻木提醒：\n1. 不要长时间压着手脚、久坐不动\n2. 多活动四肢，促进血液循环\n3. 麻木常见于血糖、颈椎、血压问题\n4. 频繁麻木一定要去医院检查"

            // 牙痛 牙龈
            question.contains("牙疼") || question.contains("牙痛")
                    || question.contains("牙龈肿") ->
                "牙齿牙龈护理：\n1. 少吃上火、坚硬、过冷过热食物\n2. 早晚刷牙，饭后漱口\n3. 多喝水、饮食清淡减少上火\n4. 牙疼反复尽快看牙医"

            // 上火 口干 口苦
            question.contains("上火") || question.contains("口干")
                    || question.contains("口苦") ->
                "上火调理建议：\n1. 多喝白开水，少吃油炸辛辣\n2. 多吃青菜瓜果，饮食清淡\n3. 少熬夜，熬夜最容易上火\n4. 保持心情放松，少烦躁生气"

            // 眼睛 眼花 模糊
            question.contains("眼睛模糊") || question.contains("眼花")
                    || question.contains("眼干") || question.contains("视力差") ->
                "眼睛保护建议：\n1. 少长时间看手机、电视\n2. 多往远处看，放松眼睛\n3. 避免强光直射，合理用眼\n4. 中老年人定期检查眼睛"

            // 怕冷 乏力 体虚
            question.contains("怕冷") || question.contains("无力")
                    || question.contains("乏力") || question.contains("体虚") ->
                "体质虚弱调理：\n1. 全身注意保暖，尤其腰腹腿脚\n2. 三餐吃好，营养均衡不挑食\n3. 每天适当散步，增强身体抵抗力\n4. 长期浑身没劲建议体检看看"

            // 睡觉出汗 盗汗
            question.contains("睡觉出汗") || question.contains("盗汗") ->
                "夜间出汗调理：\n1. 被子不要盖太厚，房间多通风\n2. 睡前不吃太补、太辣的食物\n3. 作息规律，减少熬夜劳累\n4. 每天夜里大量出汗需要检查"

            // 通用养生
            question.contains("养生") || question.contains("保养")
                    || question.contains("健康建议") ->
                "老年人日常养生：\n1. 饮食清淡少油少盐，三餐规律\n2. 早睡早起，少劳累、少生气\n3. 坚持每天散步，适度活动身体\n4. 定期体检，慢病按时吃药"

            // 兜底
            else ->
                "我可以解答头疼、头晕、感冒发烧、血压血糖、失眠心慌、胃痛便秘、颈椎腰痛、手脚麻木、牙疼上火、眼睛干涩、体虚怕冷等常见老年健康问题。"
        }
    }
}