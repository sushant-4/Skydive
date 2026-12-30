package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class WakeWordForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wakePhrase: String = DEFAULT_WAKE_PHRASE
    private var awaitingCommand: Boolean = false
    private var activeListeningLoop: Boolean = false
    private var consecutiveErrors: Int = 0

    private val restartRunnable = Runnable {
        if (activeListeningLoop) {
            beginRecognitionCycle()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopWakeService()
                return START_NOT_STICKY
            }
            ACTION_LISTEN_NOW -> {
                awaitingCommand = true
                updateNotification("Listening for command...")
                VoiceCommandBus.updateStatus("Listening for command")
                scheduleRestart(150L)
                return START_STICKY
            }
            else -> {
                wakePhrase = intent?.getStringExtra(EXTRA_WAKE_PHRASE)
                    ?.trim()
                    ?.lowercase()
                    ?.ifBlank { DEFAULT_WAKE_PHRASE }
                    ?: DEFAULT_WAKE_PHRASE

                val micGranted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!micGranted) {
                    VoiceCommandBus.updateStatus("Mic permission missing")
                    stopSelf()
                    return START_NOT_STICKY
                }

                val notification = buildNotification("Listening for \"$wakePhrase\"")
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to start microphone foreground service", e)
                    VoiceCommandBus.updateStatus("Blocked by Android background policy")
                    stopSelf()
                    return START_NOT_STICKY
                }

                _isRunning.value = true
                activeListeningLoop = true
                awaitingCommand = false
                consecutiveErrors = 0
                VoiceCommandBus.updateStatus("Listening for \"$wakePhrase\"")
                mainHandler.post { beginRecognitionCycle() }
                return START_STICKY
            }
        }
    }

    private fun beginRecognitionCycle() {
        if (!activeListeningLoop) return

        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            VoiceCommandBus.updateStatus("Mic permission revoked")
            stopWakeService()
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            VoiceCommandBus.updateStatus("SpeechRecognizer unavailable")
            stopWakeService()
            return
        }

        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(createListener())
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer restart error", e)
            scheduleRestart(backoffMs())
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            val status = if (awaitingCommand) "Listening for command" else "Listening for \"$wakePhrase\""
            VoiceCommandBus.updateStatus(status)
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            VoiceCommandBus.updateRms((rmsdB + 2f) / 12f)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            VoiceCommandBus.updateRms(0f)
        }

        override fun onError(error: Int) {
            VoiceCommandBus.updateRms(0f)
            if (!activeListeningLoop) return

            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                VoiceCommandBus.updateStatus("Mic permission revoked")
                stopWakeService()
                return
            }

            val delayMs = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    consecutiveErrors = 0
                    if (awaitingCommand) {
                        awaitingCommand = false
                        updateNotification("Listening for \"$wakePhrase\"")
                    }
                    350L
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1_200L
                else -> {
                    consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(6)
                    backoffMs()
                }
            }
            scheduleRestart(delayMs)
        }

        override fun onResults(results: Bundle?) {
            consecutiveErrors = 0
            VoiceCommandBus.updateRms(0f)
            val candidates = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
            val primary = candidates.firstOrNull()?.trim().orEmpty()
            if (primary.isNotBlank()) {
                VoiceCommandBus.updateLastHeard(primary)
                handleRecognizedText(candidates)
            }
            scheduleRestart(450L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                VoiceCommandBus.updateLastHeard(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun handleRecognizedText(candidates: List<String>) {
        if (awaitingCommand) {
            val command = candidates.firstOrNull()?.trim().orEmpty()
            awaitingCommand = false
            if (command.isNotBlank()) {
                dispatchCommand(command)
            } else {
                updateNotification("Listening for \"$wakePhrase\"")
            }
            return
        }

        for (raw in candidates) {
            val lower = raw.lowercase(Locale.getDefault())
            val idx = lower.indexOf(wakePhrase)
            if (idx >= 0) {
                val trailingCommand = raw.substring(idx + wakePhrase.length)
                    .trim(' ', ',', '.', ':', '-', '!')
                if (trailingCommand.isNotBlank()) {
                    dispatchCommand(trailingCommand)
                } else {
                    awaitingCommand = true
                    updateNotification("Wake word heard — speak command")
                    VoiceCommandBus.updateStatus("Wake word heard — speak command")
                }
                return
            }
        }
    }

    private fun dispatchCommand(command: String) {
        updateNotification("Command: $command")
        VoiceCommandBus.updateStatus("Sent command: $command")
        VoiceCommandBus.emitCommand(commandText = command, wakePhrase = wakePhrase)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_VOICE_COMMAND, command)
        }
        try {
            startActivity(openAppIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to bring app to foreground for voice command", e)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (activeListeningLoop) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun backoffMs(): Long = (600L * (1 shl consecutiveErrors.coerceAtMost(4))).coerceAtMost(8_000L)

    private fun stopWakeService() {
        activeListeningLoop = false
        awaitingCommand = false
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.post {
            try {
                recognizer?.stopListening()
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
        }
        VoiceCommandBus.updateRms(0f)
        VoiceCommandBus.updateStatus("Stopped")
        _isRunning.value = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        activeListeningLoop = false
        mainHandler.removeCallbacks(restartRunnable)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        _isRunning.value = false
        VoiceCommandBus.updateRms(0f)
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_service_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, WakeWordForegroundService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val listenNowIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, WakeWordForegroundService::class.java).apply {
                action = ACTION_LISTEN_NOW
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS X Wake Listener")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_btn_speak_now,
                getString(R.string.action_listen_now),
                listenNowIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_stop_listening),
                stopIntent
            )
            .build()
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    companion object {
        private const val TAG = "WakeWordService"
        private const val CHANNEL_ID = "jarvis_wake_listener"
        private const val NOTIFICATION_ID = 7001
        private const val DEFAULT_WAKE_PHRASE = "hey jarvis"

        const val ACTION_START = "com.example.voice.ACTION_START"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP"
        const val ACTION_LISTEN_NOW = "com.example.voice.ACTION_LISTEN_NOW"
        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
        const val EXTRA_VOICE_COMMAND = "extra_voice_command"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context, wakePhrase: String) {
            val intent = Intent(context, WakeWordForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_WAKE_PHRASE, wakePhrase)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
