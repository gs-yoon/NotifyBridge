// notify/NotificationParser.kt
package com.example.notifybridge.notify

import android.app.Notification
import android.os.Build
import androidx.core.app.NotificationCompat
import java.security.MessageDigest

data class Parsed(
    val threadId: String,
    val threadKey: String,
    val mid: String,
    val pkg: String,
    val notifKey: String,
    val title: String?,
    val sender: String?,
    val text: String?,
    val ts: Long
)

object NotificationParser {
    fun parse(n: Notification, pkg: String, ts: Long, notifKey: String): Parsed? {
        val extras = n.extras
        var title: String? = null
        var sender: String? = null
        var text: String? = null
        var threadKey: String? = null
        var shortcutId: String? = null

        val ms = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(n)

        if (ms != null && !ms.messages.isNullOrEmpty()) {
            val last = ms.messages.last()
            title = ms.conversationTitle?.toString()
            sender = last?.sender?.toString() ?: last?.person?.name?.toString()
            text = last?.text?.toString()
            threadKey = title ?: sender
        } else {
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            text = (extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString()
            sender = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
            threadKey = extras.getString(Notification.EXTRA_CONVERSATION_TITLE)
                ?: extras.getString(Notification.EXTRA_SUB_TEXT)
                        ?: title
        }

        if (Build.VERSION.SDK_INT >= 30) {
            shortcutId = extras.getString(Notification.EXTRA_SHORTCUT_ID)
        }

        if (text.isNullOrBlank()) return null

        val stableThreadId = stableId("$pkg|${shortcutId ?: ""}|${threadKey ?: ""}")
        val stableMid = stableId("$pkg|$notifKey|$ts|${text.take(64)}")

        return Parsed(
            threadId = stableThreadId,
            threadKey = (shortcutId ?: threadKey ?: "default"),
            mid = stableMid,
            pkg = pkg,
            notifKey = notifKey,
            title = title,
            sender = sender,
            text = text,
            ts = ts
        )
    }

    private fun stableId(s: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        return md.take(16).joinToString("") { "%02x".format(it) } // 128bit 축약
    }
}
