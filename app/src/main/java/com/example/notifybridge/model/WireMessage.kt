// model/WireMessage.kt
package com.example.notifybridge.model

data class WireMessage(
    val type: String = "message",
    val thread_id: String,
    val mid: String,
    val pkg: String,
    val title: String?,
    val sender: String?,
    val text: String?,
    val ts: Long,
    val originDevice: String = "android"
)
