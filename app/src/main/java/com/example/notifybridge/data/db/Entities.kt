// data/db/Entities.kt
package com.example.notifybridge.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(indices = [Index(value = ["sourcePkg","threadKey"], unique = true)])
data class ThreadEntity(
    @PrimaryKey val id: String,
    val sourcePkg: String,
    val threadKey: String,
    val title: String?,
    val lastMsgTs: Long
)

@Entity(indices = [Index("threadId"), Index(value = ["sourcePkg","notifKey"], unique = true)])
data class MessageEntity(
    @PrimaryKey val mid: String,
    val threadId: String,
    val sourcePkg: String,
    val notifKey: String,
    val sender: String?,
    val text: String?,
    val ts: Long,
    val isIncoming: Boolean? = null
)