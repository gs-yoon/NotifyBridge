package com.example.notifybridge.data.db

import androidx.room.*

@Dao
interface ThreadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(thread: ThreadEntity)
}

@Dao
interface MessageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(m: MessageEntity): Long

    @Update
    suspend fun update(m: MessageEntity)
}
