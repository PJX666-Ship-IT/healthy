package com.itcast.healthy

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class AIActivity : Activity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var inputMsg: EditText
    private lateinit var btnSend: Button
    private lateinit var btnVoice: ImageButton
    private val messageList = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter
    private val client = OkHttpClient()

    private val DASHSCOPE_API_KEY = "sk-9828917825324b649ae1a8f6b388d16b"
    private val REQUEST_VOICE_CODE = 100
    private val PERMISSION_RECORD = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai)

        findViewById<Button>(R.id.btn_back).setOnClickListener { finish() }

        recyclerView = findViewById(R.id.chat_recycler)
        inputMsg = findViewById(R.id.input_msg)
        btnSend = findViewById(R.id.btn_send)
        btnVoice = findViewById(R.id.btn_voice)

        adapter = ChatAdapter(messageList)
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        addMessage("你好！我是智能健康AI助手，有什么可以帮你？", false)

        // 发送按钮
        btnSend.setOnClickListener {
            val text = inputMsg.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            addMessage(text, true)
            inputMsg.setText("")
            requestTongyi(text)
        }

        // 语音按钮
        btnVoice.setOnClickListener {
            checkMicPermission()
        }
    }

    // 检查麦克风权限
    private fun checkMicPermission() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.RECORD_AUDIO),
                PERMISSION_RECORD
            )
        } else {
            startVoiceInput()
        }
    }

    // 权限申请结果
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_RECORD) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput()
            } else {
                Toast.makeText(this, "需要麦克风权限才能语音输入", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 启动系统语音识别
    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请说话，我将为你识别")
        }
        try {
            startActivityForResult(intent, REQUEST_VOICE_CODE)
        } catch (e: Exception) {
            Toast.makeText(this, "当前设备不支持语音识别", Toast.LENGTH_SHORT).show()
        }
    }

    // 语音识别结果
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VOICE_CODE
            && resultCode == RESULT_OK
            && data != null
        ) {
            val list = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val content = list?.get(0) ?: ""
            inputMsg.setText(content)
        }
    }

    private fun addMessage(content: String, isUser: Boolean) {
        messageList.add(ChatMessage(content, isUser))
        adapter.notifyItemInserted(messageList.size - 1)
        recyclerView.scrollToPosition(messageList.size - 1)
    }

    // 通义千问请求
    private fun requestTongyi(question: String) {
        addMessage("正在思考...", false)

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", "你是专业老年健康助手，回答简短通俗易懂")
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", question)
            })
        }

        val json = JSONObject().apply {
            put("model", "qwen-turbo")
            put("messages", messages)
        }

        val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val body = RequestBody.create(mediaType, json.toString())

        val request = Request.Builder()
            .url("https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation")
            .post(body)
            .addHeader("Authorization", "Bearer $DASHSCOPE_API_KEY")
            .addHeader("Content-Type", "application/json")
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    removeThinking()
                    addMessage(localAnswer(question), false)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val res = response.body?.string()
                runOnUiThread {
                    removeThinking()
                    try {
                        val obj = JSONObject(res!!)
                        val text = obj.getJSONObject("output")
                            .getJSONArray("choices")
                            .getJSONObject(0)
                            .getString("text")
                        addMessage(text, false)
                    } catch (e: Exception) {
                        addMessage(localAnswer(question), false)
                    }
                }
            }
        })
    }

    private fun removeThinking() {
        if (messageList.isNotEmpty() && messageList.last().content == "正在思考...") {
            messageList.removeAt(messageList.size - 1)
            adapter.notifyItemRemoved(messageList.size)
        }
    }

    // 本地兜底回答
    private fun localAnswer(q: String): String {
        return when {
            q.contains("血压") -> "高血压建议少油少盐、按时吃药、少生气、早睡早起。"
            q.contains("血糖") -> "血糖高少吃米饭馒头，多吃蔬菜，饭后散步。"
            q.contains("睡眠") -> "睡前少玩手机，睡前喝温牛奶，作息规律。"
            q.contains("感冒") -> "多喝热水、多休息，严重及时就医。"
            else -> "我可以回答血压、血糖、睡眠、饮食等健康问题。"
        }
    }
}