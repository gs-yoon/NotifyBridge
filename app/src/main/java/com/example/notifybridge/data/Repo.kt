// data/db/Repo.kt
package com.example.notifybridge.data.db

import com.example.notifybridge.model.WireMessage
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class Repo(
    private val db: AppDb,
    private val fs: FirebaseFirestore
) {
    suspend fun upsertThreadAndMessage(
        thread: ThreadEntity,
        msg: MessageEntity
    ) = withContext(Dispatchers.IO) {
        db.runInTransaction {
            db.threads().upsert(thread)
            val inserted = db.messages().insertIgnore(msg)
            if (inserted == -1L) db.messages().update(msg)
        }
    }

    suspend fun upload(userId: String, wire: WireMessage) {
        fs.collection("users").document(userId)
            .collection("messages").document(wire.mid)
            .set(wire)
    }
}
