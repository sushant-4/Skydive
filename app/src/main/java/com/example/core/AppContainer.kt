package com.example.core

import android.content.Context
import com.example.ai.CustomGatewayAiRepository
import com.example.ai.FirebaseAiRepository
import com.example.automation.ActionPolicyEngine
import com.example.automation.DeviceStatusMonitor
import com.example.data.JarvisRepository
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.JarvisDatabase
import com.example.data.prefs.UserPreferencesStore
import com.example.voice.VoiceEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: JarvisDatabase by lazy { JarvisDatabase.getInstance(appContext) }
    val repository: JarvisRepository by lazy { JarvisRepository(database) }
    val preferencesStore: UserPreferencesStore by lazy { UserPreferencesStore(appContext) }
    val statusMonitor: DeviceStatusMonitor by lazy { DeviceStatusMonitor(appContext) }
    val actionPolicyEngine: ActionPolicyEngine by lazy {
        ActionPolicyEngine(appContext, statusMonitor, repository)
    }
    val firebaseAiRepository: FirebaseAiRepository by lazy { FirebaseAiRepository() }
    val customGatewayAiRepository: CustomGatewayAiRepository by lazy { CustomGatewayAiRepository() }
    val voiceEngine: VoiceEngine by lazy { VoiceEngine(appContext) }
    val cloudSyncRepository: CloudSyncRepository by lazy { CloudSyncRepository(appContext) }
}
