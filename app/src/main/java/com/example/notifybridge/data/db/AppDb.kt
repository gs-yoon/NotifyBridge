package com.example.notifybridge.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ThreadEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun threads(): ThreadDao
    abstract fun messages(): MessageDao
}
