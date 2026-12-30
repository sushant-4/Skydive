package com.example.automation

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.core.DeviceStatusSnapshot
import com.example.core.InstalledAppInfo
import com.example.voice.WakeWordForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DeviceStatusMonitor(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val torchCameraId: String? = findTorchCameraId()
    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    init {
        if (cameraManager != null && torchCameraId != null) {
            try {
                cameraManager.registerTorchCallback(
                    object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                            if (cameraId == torchCameraId) {
                                _torchEnabled.value = enabled
                            }
                        }

                        override fun onTorchModeUnavailable(cameraId: String) {
                            if (cameraId == torchCameraId) {
                                _torchEnabled.value = false
                            }
                        }
                    },
                    null
                )
            } catch (_: Exception) {
                // Torch callback unavailable on emulators without camera hardware.
            }
        }
    }

    private fun findTorchCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isTorchAvailable(): Boolean = torchCameraId != null

    fun setTorchMode(enable: Boolean): Result<Boolean> {
        val manager = cameraManager ?: return Result.failure(IllegalStateException("Camera service unavailable."))
        val id = torchCameraId ?: return Result.failure(IllegalStateException("No flashlight hardware detected on this device."))
        return try {
            manager.setTorchMode(id, enable)
            _torchEnabled.value = enable
            Result.success(enable)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isMicPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun isNotificationPermissionGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun isAccessibilityEnabled(): Boolean {
        if (JarvisAccessibilityService.isConnected.value) return true
        return try {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val expected = ComponentName(context, JarvisAccessibilityService::class.java).flattenToString()
            enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        } catch (_: Exception) {
            false
        }
    }

    fun queryVisibleApps(): List<InstalledAppInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    InstalledAppInfo(label = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun snapshot(): DeviceStatusSnapshot {
        val batteryPct = try {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 }
        } catch (_: Exception) {
            null
        }
        val charging = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                batteryManager?.isCharging == true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

        val (netLabel, netConnected) = readNetworkStatus()
        val speechAvailable = try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Exception) {
            false
        }

        return DeviceStatusSnapshot(
            batteryPercent = batteryPct,
            batteryCharging = charging,
            networkLabel = netLabel,
            networkConnected = netConnected,
            torchAvailable = isTorchAvailable(),
            torchEnabled = _torchEnabled.value,
            micPermissionGranted = isMicPermissionGranted(),
            notificationsGranted = isNotificationPermissionGranted(),
            accessibilityEnabled = isAccessibilityEnabled(),
            wakeServiceRunning = WakeWordForegroundService.isRunning.value,
            speechRecognitionAvailable = speechAvailable,
            visibleAppCount = queryVisibleApps().size
        )
    }

    private fun readNetworkStatus(): Pair<String, Boolean> {
        val cm = connectivityManager ?: return "Unavailable" to false
        return try {
            val active = cm.activeNetwork ?: return "Offline" to false
            val caps = cm.getNetworkCapabilities(active) ?: return "Offline" to false
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular" to true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet" to true
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN" to true
                else -> "Connected" to true
            }
        } catch (_: Exception) {
            "Unavailable" to false
        }
    }
}
