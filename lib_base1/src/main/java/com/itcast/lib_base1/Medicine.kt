package com.itcast.lib.base1

import java.io.Serializable

data class Medicine(
    var name: String,
    var pillNum: String,
    var timeList: MutableList<String>,
    var desc: String
) : Serializable