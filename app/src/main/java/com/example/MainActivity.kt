package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.core.AppContainer
import com.example.core.configureAppCheck
import com.example.navigation.JarvisApp
import com.example.voice.WakeWordForegroundService

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private val pendingVoiceCommand = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        appContainer = AppContainer(applicationContext)
        extractVoiceCommand(intent)

        setContent {
            JarvisApp(
                container = appContainer,
                incomingVoiceCommand = pendingVoiceCommand.value,
                onIncomingVoiceCommandConsumed = { pendingVoiceCommand.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractVoiceCommand(intent)
    }

    private fun extractVoiceCommand(intent: Intent?) {
        val cmd = intent?.getStringExtra(WakeWordForegroundService.EXTRA_VOICE_COMMAND)
        if (!cmd.isNullOrBlank()) {
            pendingVoiceCommand.value = cmd
            intent.removeExtra(WakeWordForegroundService.EXTRA_VOICE_COMMAND)
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            appContainer.voiceEngine.release()
        }
        super.onDestroy()
    }
}
