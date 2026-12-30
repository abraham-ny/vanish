package com.vitalsoft.vanish

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import com.vitalsoft.vanish.data.Repo
import com.vitalsoft.vanish.ui.VanishRoot

class MainActivity : ComponentActivity() {
    private val pendingChat = mutableStateOf<String?>(null)

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The top bars are always dodger blue, so keep the status bar icons light in both themes.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))

        Repo.init(applicationContext)
        Notifier.ensureChannel(this)
        if (Repo.alerts.value) PollJobService.schedule(this)
        pendingChat.value = intent?.getStringExtra(EXTRA_CHAT_ID)
        askForNotificationsOnce()

        setContent { VanishRoot(pendingChat) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_CHAT_ID)?.let { pendingChat.value = it }
    }

    override fun onStart() {
        super.onStart()
        Repo.setVisible(true)
    }

    override fun onStop() {
        Repo.setVisible(false)
        super.onStop()
    }

    /** Android 13+ needs the user's OK for notifications. Ask once; Settings can ask again via the alerts switch. */
    private fun askForNotificationsOnce() {
        if (Build.VERSION.SDK_INT < 33 || !Repo.alerts.value) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
        if (prefs.getBoolean("askedNotifications", false)) return
        prefs.edit().putBoolean("askedNotifications", true).apply()
        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        const val EXTRA_CHAT_ID = "chatId"
    }
}
