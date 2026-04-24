package com.itcast.healthy

data class ChatMessage(
    val content: String,
    val isUser: Boolean // true=用户，false=AI
)