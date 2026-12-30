package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ActionProposal
import com.example.core.AppContainer
import com.example.core.InstalledAppInfo
import com.example.core.RiskLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AppsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _apps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val apps: StateFlow<List<InstalledAppInfo>> = _apps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _apps.value = container.statusMonitor.queryVisibleApps()
        }
    }

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    fun launchApp(app: InstalledAppInfo) {
        viewModelScope.launch {
            val proposal = ActionProposal(
                id = UUID.randomUUID().toString(),
                actionId = "open_app",
                title = "Launch ${app.label}",
                summary = "Open ${app.packageName}",
                params = mapOf("appName" to app.label, "packageName" to app.packageName),
                riskLevel = RiskLevel.LOW
            )
            val res = container.actionPolicyEngine.execute(
                proposal = proposal,
                source = "apps_launcher",
                confirmedByUser = true
            )
            _statusBanner.value = res.message
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
