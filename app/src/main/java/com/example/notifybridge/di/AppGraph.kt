// di/AppGraph.kt
package com.example.notifybridge.di

import android.content.Context
import androidx.room.Room
import com.example.notifybridge.data.db.AppDb
import com.example.notifybridge.data.db.Repo
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

object AppGraph {
    lateinit var db: AppDb
        private set
    lateinit var repo: Repo
        private set
    val userId: String get() = Firebase.auth.currentUser!!.uid

    fun init(ctx: Context) {
        db = Room.databaseBuilder(ctx, AppDb::class.java, "notify.db")
            .fallbackToDestructiveMigration()
            .build()
        repo = Repo(db, Firebase.firestore)
    }

    // 간단 allowlist: 실제론 설정 화면/Datastore로 관리
    var allowList = setOf(
        "com.kakao.talk",
        "com.whatsapp",
        "org.telegram.messenger",
        "com.google.android.gm"
    )
}
