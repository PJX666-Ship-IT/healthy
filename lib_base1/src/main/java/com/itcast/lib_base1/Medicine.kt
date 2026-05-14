package com.itcast.lib_base1

import java.util.UUID

data class Medicine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val pillNum: String,
    val timeList: List<String>,
    val desc: String
)