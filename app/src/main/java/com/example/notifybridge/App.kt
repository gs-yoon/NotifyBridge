// App.kt
package com.example.notifybridge

import android.app.Application
import com.example.notifybridge.di.AppGraph
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)

        // 익명 로그인 (1인 사용 가정)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (Firebase.auth.currentUser == null) {
                    val res = Firebase.auth.signInAnonymously()
                    res.await()
                }
            } catch (_: Throwable) {
                // 로그인 실패 시에도 AppGraph 초기화는 진행하되, 업로드는 Work에서 재시도
            } finally {
                AppGraph.init(this@App)
            }
        }
    }
}
