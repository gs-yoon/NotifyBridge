package com.example.notifybridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import com.example.notifybridge.di.AppGraph
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import com.example.notifybridge.notify.MyNotificationListener

class MainActivity : AppCompatActivity() {
    private lateinit var userIdText: TextView
    private lateinit var listView: ListView
    private val allowList = mutableSetOf<String>() // UI에서 관리

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        userIdText = findViewById(R.id.userIdText)
        listView = findViewById(R.id.listApps)

        findViewById<Button>(R.id.btnGrantPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnReloadApps).setOnClickListener {
            loadInstalledApps()
        }

        Firebase.auth.addAuthStateListener {
            val uid = it.currentUser?.uid ?: "(로그인 안 됨)"
            userIdText.text = "User ID: $uid"
        }

        loadInstalledApps()
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { it.packageName }
            .sorted()

        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_multiple_choice, apps)
        listView.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        listView.adapter = adapter

        // 현재 allowList 반영
        apps.forEachIndexed { index, pkg ->
            if (AppGraph.allowList.contains(pkg)) {
                listView.setItemChecked(index, true)
                allowList.add(pkg)
            }
        }

        listView.setOnItemClickListener { _, _, pos, _ ->
            val pkg = apps[pos]
            if (allowList.contains(pkg)) {
                allowList.remove(pkg)
            } else {
                allowList.add(pkg)
            }
            // 전역 AppGraph에도 반영
            AppGraph.allowList = allowList.toSet()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isNotificationServiceEnabled(this)) {
            // 권한 없으면 안내
        }
    }

    private fun isNotificationServiceEnabled(context: Context): Boolean {
        val cn = ComponentName(context, MyNotificationListener::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }
}