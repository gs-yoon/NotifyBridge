// sync/PublishWork.kt
package com.example.notifybridge.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.notifybridge.di.AppGraph
import com.example.notifybridge.model.WireMessage
import com.google.gson.Gson

class PublishWork(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val json = inputData.getString("json") ?: return Result.failure()
        val wire = Gson().fromJson(json, WireMessage::class.java)
        return try {
            val userId = runCatching { AppGraph.userId }.getOrNull()
                ?: return Result.retry()
            AppGraph.repo.upload(userId, wire)
            Result.success()
        } catch (t: Throwable) {
            // 네트워크 일시 실패 시 재시도
            Result.retry()
        }
    }
}
