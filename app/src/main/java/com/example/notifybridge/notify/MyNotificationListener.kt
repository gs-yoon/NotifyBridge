// notify/MyNotificationListener.kt
package com.example.notifybridge.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.notifybridge.di.AppGraph
import com.example.notifybridge.model.WireMessage
import com.example.notifybridge.sync.PublishWork
import com.example.notifybridge.data.db.ThreadEntity
import com.example.notifybridge.data.db.MessageEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MyNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onListenerConnected() {
        // 필요 시 getActiveNotifications()로 초기 스냅샷
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (!AppGraph.allowList.contains(pkg)) return

        val parsed = NotificationParser.parse(
            n = sbn.notification,
            pkg = pkg,
            ts = sbn.postTime,
            notifKey = sbn.key
        ) ?: return

        val thread = ThreadEntity(
            id = parsed.threadId,
            sourcePkg = parsed.pkg,
            threadKey = parsed.threadKey,
            title = parsed.title,
            lastMsgTs = parsed.ts
        )
        val msg = MessageEntity(
            mid = parsed.mid,
            threadId = parsed.threadId,
            sourcePkg = parsed.pkg,
            notifKey = parsed.notifKey,
            sender = parsed.sender,
            text = parsed.text,
            ts = parsed.ts,
            isIncoming = true
        )

        scope.launch {
            AppGraph.repo.upsertThreadAndMessage(thread, msg)

            val wire = WireMessage(
                thread_id = parsed.threadId,
                mid = parsed.mid,
                pkg = parsed.pkg,
                title = parsed.title,
                sender = parsed.sender,
                text = parsed.text,
                ts = parsed.ts
            )
            val json = com.google.gson.Gson().toJson(wire)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<PublishWork>()
                .setInputData(workDataOf("json" to json))
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(this@MyNotificationListener).enqueue(request)
        }
    }
}
