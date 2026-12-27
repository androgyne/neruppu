/*
 * Copyright (C) 2026 thamizh-root
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.havenapp.neruppu

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.havenapp.neruppu.data.camera.CameraManager
import org.havenapp.neruppu.domain.model.CameraLensOption
import org.havenapp.neruppu.domain.model.SensorCapabilities
import org.havenapp.neruppu.domain.repository.MediaStorageRepository
import org.havenapp.neruppu.domain.util.AudioCaptureScope
import org.havenapp.neruppu.domain.util.AudioDuration
import org.havenapp.neruppu.domain.util.HeartbeatInterval
import org.havenapp.neruppu.domain.util.MediaStorageLimit
import org.havenapp.neruppu.domain.util.PhotoCaptureScope
import org.havenapp.neruppu.domain.util.VideoCaptureScope
import org.havenapp.neruppu.domain.util.VideoDuration
import org.havenapp.neruppu.domain.repository.AuthProtectionRepository
import org.havenapp.neruppu.domain.repository.DeletePasswordRepository
import org.havenapp.neruppu.service.MonitoringService
import org.havenapp.neruppu.ui.features.dashboard.DashboardScreen
import org.havenapp.neruppu.ui.features.logs.LogsScreen
import org.havenapp.neruppu.ui.features.logs.LogsViewModel
import org.havenapp.neruppu.ui.features.permission.PermissionScreen
import org.havenapp.neruppu.ui.features.settings.SettingsScreen
import org.havenapp.neruppu.ui.features.settings.PasswordField
import org.havenapp.neruppu.ui.features.settings.PasswordManagementDialog
import org.havenapp.neruppu.ui.security.BiometricAuth
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint
import org.havenapp.neruppu.core.ui.theme.*

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var deletePasswordRepository: DeletePasswordRepository

    @Inject
    lateinit var authProtectionRepository: AuthProtectionRepository

    private var stopAuthRequest by mutableIntStateOf(0)

    @Inject
    lateinit var cameraManager: CameraManager

    @Inject
    lateinit var mediaStorageRepository: MediaStorageRepository

    private val monitoringService = mutableStateOf<MonitoringService?>(null)
    private var isBinding = false
    private var isBound = false
    private var hasPermissions by mutableStateOf(false)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName?, service: IBinder?) {
            if (isDestroyed) return
            val binder = service as MonitoringService.LocalBinder
            monitoringService.value = binder.getService()
            isBound = true
        }

        override fun onServiceDisconnected(arg0: ComponentName?) {
            monitoringService.value = null
            isBound = false
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        hasPermissions = allGranted
        if (allGranted) {
            bindMonitoringService()
        }
    }

    private fun bindMonitoringService() {
        if (!isBinding) {
            isBinding = bindService(Intent(this, MonitoringService::class.java), connection, BIND_AUTO_CREATE)
        }
    }

    private fun getRequiredPermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return permissions.toTypedArray()
    }

    private fun hasAllPermissions(): Boolean {
        return getRequiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(this, permission) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkAndRequestPermissions() {
        if (!hasAllPermissions()) {
            requestPermissionLauncher.launch(getRequiredPermissions())
        } else {
            hasPermissions = true
            bindMonitoringService()
        }
    }

    override fun onResume() {
        super.onResume()
        val currentlyHasPermissions = hasAllPermissions()
        if (hasPermissions != currentlyHasPermissions) {
            hasPermissions = currentlyHasPermissions
            if (hasPermissions) {
                bindMonitoringService()
            }
        }
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onDestroy() {
        if (isBinding || isBound) {
            try {
                unbindService(connection)
            } catch (_: IllegalArgumentException) {
            }
        }
        isBinding = false
        isBound = false
        monitoringService.value = null
        super.onDestroy()
    }

    private fun handleStopAuthIntent(intent: Intent?) {
        if (intent?.action == MonitoringService.ACTION_STOP_GUARDING_AUTH) {
            stopAuthRequest++
            intent.action = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStopAuthIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !hasPermissions }
        super.onCreate(savedInstanceState)
        handleStopAuthIntent(intent)

        checkAndRequestPermissions()

        setContent {
            val prefs = getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
            var themeMode by remember {
                mutableStateOf(prefs.getString("theme_mode", "system") ?: "system")
            }
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            NeruppuTheme(darkTheme = darkTheme) {
                if (!hasPermissions) {
                    PermissionScreen(
                        onPermissionsGranted = {
                            hasPermissions = true
                            bindMonitoringService()
                        },
                        onOpenSettings = {
                            startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", packageName, null)
                                )
                            )
                        }
                    )
                } else {
                    MainAppScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            prefs.edit().putString("theme_mode", mode).apply()
                        }
                    )
                }
            }
        }
    }

    @Composable
    private fun MainAppScreen(
        themeMode: String = "system",
        onThemeModeChange: (String) -> Unit = {}
    ) {
        var selectedTab by remember { mutableIntStateOf(0) }
        var calibrationActive by remember { mutableStateOf(false) }
        val logsViewModel: LogsViewModel = hiltViewModel()

        val context = LocalContext.current
        val prefs = context.getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
        val sensorCapabilities = remember(context) { detectSensorCapabilities(context) }
        val service = monitoringService.value
        val emptyBool = remember { MutableStateFlow(false) }
        val emptyDouble = remember { MutableStateFlow(0.0) }
        val emptyFloat = remember { MutableStateFlow(0f) }
        val emptyLong = remember { MutableStateFlow(0L) }
        val emptyString = remember { MutableStateFlow<String?>(null) }
        val isMonitoring by (service?.isMonitoring ?: emptyBool).collectAsState()
        val motionLevel by (service?.motionLevel ?: emptyDouble).collectAsState()
        val audioLevel by (service?.audioLevel ?: emptyFloat).collectAsState()
        val accelerometerRatio by (service?.accelerometerRatio ?: emptyFloat).collectAsState()
        val accelerometerThresholdReached by (service?.accelerometerThresholdReached ?: emptyBool).collectAsState()
        val lightLevel by (service?.lightLevel ?: emptyFloat).collectAsState()
        val lightDeltaLux by (service?.lightDeltaLux ?: emptyFloat).collectAsState()
        val lightThresholdLux by (service?.lightThresholdLux ?: emptyFloat).collectAsState()
        val sessionStartTime by (service?.sessionStartTime ?: emptyLong).collectAsState()
        val lastGuardedTime by (service?.lastGuardedTime ?: emptyLong).collectAsState()
        val motionThresholdPercent by (service?.motionThresholdPercent ?: emptyFloat).collectAsState()
        val audioThresholdRms by (service?.audioThresholdRms ?: emptyFloat).collectAsState()
        val soundPausedReason by (service?.soundPausedReason ?: emptyString).collectAsState()

        LaunchedEffect(selectedTab, calibrationActive, service) {
            if (selectedTab != 2) calibrationActive = false
            service?.setUiActive(selectedTab == 2 && calibrationActive)
        }

        var motionEnabled by remember { mutableStateOf(prefs.getBoolean("motion_enabled", true)) }
        var soundEnabled by remember { mutableStateOf(prefs.getBoolean("sound_enabled", true)) }
        var lightEnabled by remember { mutableStateOf(prefs.getBoolean("light_enabled", false)) }
        var cameraSensitivityPercent by remember { mutableIntStateOf(prefs.getInt("camera_sensitivity_percent", 50)) }
        var microphoneSensitivityPercent by remember { mutableIntStateOf(prefs.getInt("microphone_sensitivity_percent", 50)) }
        var localNotifications by remember {
            mutableStateOf(
                prefs.getBoolean("local_notifications", prefs.getBoolean("push_alerts", true))
            )
        }
        var lightSensitivityPercent by remember {
            mutableIntStateOf(prefs.getInt("light_sensitivity_percent", 50))
        }
        var savePhotos by remember { mutableStateOf(prefs.getBoolean("save_photos", true)) }
        var cameraLensMode by remember {
            val legacyFront = prefs.getBoolean("use_front_camera", false)
            mutableStateOf(
                prefs.getString("camera_lens_mode", null)
                    ?: if (legacyFront) CameraLensOption.MODE_FRONT else CameraLensOption.MODE_AUTO
            )
        }
        val cameraLensOptions = remember { cameraManager.availableLensOptions() }
        val cameraLensLabel = cameraLensOptions.firstOrNull { it.mode == cameraLensMode }?.label
            ?: "Rear — Auto (widest available)"
        var saveVideos by remember { mutableStateOf(prefs.getBoolean("save_videos", true)) }
        var videoCaptureScope by remember {
            mutableStateOf(
                VideoCaptureScope.normalize(
                    prefs.getString(VideoCaptureScope.PREF_KEY, VideoCaptureScope.DEFAULT)
                )
            )
        }
        var preRollEnabled by remember { mutableStateOf(prefs.getBoolean("preroll_enabled", false)) }
        var flashOnAlert by remember { mutableStateOf(prefs.getBoolean("flash_on_alert", false)) }
        var accelerometerEnabled by remember { mutableStateOf(prefs.getBoolean("accelerometer_enabled", true)) }
        var wifiEnabled by remember { mutableStateOf(prefs.getBoolean("wifi_enabled", true)) }
        var chargerEnabled by remember { mutableStateOf(prefs.getBoolean("charger_enabled", true)) }
        var lowBatteryEnabled by remember { mutableStateOf(prefs.getBoolean("low_battery_enabled", true)) }
        var heartbeatEnabled by remember { mutableStateOf(prefs.getBoolean("heartbeat_enabled", false)) }
        var monitoringEventsEnabled by remember {
            mutableStateOf(prefs.getBoolean("monitoring_events_enabled", true))
        }
        var heartbeatIntervalMinutes by remember {
            mutableIntStateOf(prefs.getInt("heartbeat_interval_minutes", HeartbeatInterval.DEFAULT_MINUTES))
        }
        var alertCooldownSeconds by remember { mutableIntStateOf(prefs.getInt("alert_cooldown_seconds", 30)) }
        var photoCaptureScope by remember {
            mutableStateOf(
                PhotoCaptureScope.normalize(
                    prefs.getString(PhotoCaptureScope.PREF_KEY, PhotoCaptureScope.DEFAULT)
                )
            )
        }
        var videoDurationSeconds by remember {
            mutableStateOf(
                VideoDuration.sanitize(
                    prefs.getInt("video_duration_seconds", VideoDuration.DEFAULT_SECONDS)
                )
            )
        }
        var useFrontCamera by remember { mutableStateOf(cameraLensMode == CameraLensOption.MODE_FRONT) }
        var showCameraPreview by remember { mutableStateOf(false) }
        LaunchedEffect(selectedTab) {
            if (selectedTab != 2) showCameraPreview = false
        }
        var storageLimitMb by remember {
            mutableStateOf(
                MediaStorageLimit.sanitize(
                    prefs.getInt("media_storage_limit_mb", MediaStorageLimit.DEFAULT_MB)
                )
            )
        }
        var autoDeleteEnabled by remember {
            mutableStateOf(
                prefs.getBoolean(MediaStorageLimit.PREF_AUTO_DELETE, MediaStorageLimit.DEFAULT_AUTO_DELETE)
            )
        }
        var storageUsedBytes by remember { mutableStateOf(0L) }
        val activityScope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            runCatching {
                mediaStorageRepository.cleanupOrphanedMedia()
                if (autoDeleteEnabled) {
                    mediaStorageRepository.enforceStorageLimit(MediaStorageLimit.bytesFor(storageLimitMb))
                }
            }
            storageUsedBytes = runCatching {
                mediaStorageRepository.getStorageUsageBytes()
            }.getOrDefault(0L)
        }

        LaunchedEffect(selectedTab, storageLimitMb) {
            if (selectedTab == 2) {
                while (isActive) {
                    storageUsedBytes = runCatching {
                        mediaStorageRepository.getStorageUsageBytes()
                    }.getOrDefault(0L)
                    delay(2000L)
                }
            }
        }
        var saveAudioEnabled by remember { mutableStateOf(prefs.getBoolean("save_audio_enabled", true)) }
        var audioCaptureScope by remember {
            mutableStateOf(
                AudioCaptureScope.normalize(
                    prefs.getString(AudioCaptureScope.PREF_KEY, AudioCaptureScope.DEFAULT)
                )
            )
        }
        var audioClipDurationSeconds by remember {
            mutableIntStateOf(
                AudioDuration.sanitize(
                    prefs.getInt("audio_clip_duration_seconds", AudioDuration.DEFAULT_SECONDS)
                )
            )
        }

        val stopAuthRequestToken = stopAuthRequest
        var pendingStopAfterAuth by remember { mutableStateOf(false) }
        var showStopCodeDialog by remember { mutableStateOf(false) }
        var stopCode by remember { mutableStateOf("") }
        var showEventsCodeDialog by remember { mutableStateOf(false) }
        var eventsCode by remember { mutableStateOf("") }

        val performVerifiedStop: () -> Unit = {
            val currentService = monitoringService.value
            if (currentService != null) {
                if (currentService.isMonitoring.value) currentService.toggleMonitoring()
            } else {
                pendingStopAfterAuth = true
            }
        }

        val requestStopAuthentication: () -> Unit = {
            val protected = deletePasswordRepository.hasPassword() &&
                authProtectionRepository.protectStopping
            if (!protected) {
                performVerifiedStop()
            } else {
                val activity = context as? FragmentActivity
                if (activity != null && BiometricAuth.isAvailable(context)) {
                    BiometricAuth.authenticate(
                        activity = activity,
                        title = "Verify to stop guarding",
                        subtitle = "Confirm your fingerprint to stop Neruppu"
                    ) { result ->
                        when (result) {
                            BiometricAuth.Result.Authenticated -> performVerifiedStop()
                            BiometricAuth.Result.UseCode -> {
                                stopCode = ""
                                showStopCodeDialog = true
                            }
                            BiometricAuth.Result.Cancelled -> Unit
                        }
                    }
                } else {
                    stopCode = ""
                    showStopCodeDialog = true
                }
            }
        }

        val requestEventsAuthentication: () -> Unit = {
            val protectedEvents = deletePasswordRepository.hasPassword() &&
                authProtectionRepository.protectEvents
            if (!protectedEvents) {
                selectedTab = 1
            } else {
                val activity = context as? FragmentActivity
                if (activity != null && BiometricAuth.isAvailable(context)) {
                    BiometricAuth.authenticate(
                        activity = activity,
                        title = "Verify to view past events",
                        subtitle = "Confirm your fingerprint to view past events"
                    ) { result ->
                        when (result) {
                            BiometricAuth.Result.Authenticated -> selectedTab = 1
                            BiometricAuth.Result.UseCode -> {
                                eventsCode = ""
                                showEventsCodeDialog = true
                            }
                            BiometricAuth.Result.Cancelled -> Unit
                        }
                    }
                } else {
                    eventsCode = ""
                    showEventsCodeDialog = true
                }
            }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && selectedTab == 1 &&
                    deletePasswordRepository.hasPassword() && authProtectionRepository.protectEvents
                ) {
                    selectedTab = 0
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(stopAuthRequestToken) {
            if (stopAuthRequestToken > 0) {
                selectedTab = 0
                requestStopAuthentication()
            }
        }

        LaunchedEffect(monitoringService.value, pendingStopAfterAuth) {
            val currentService = monitoringService.value
            if (pendingStopAfterAuth && currentService != null) {
                if (currentService.isMonitoring.value) currentService.toggleMonitoring()
                pendingStopAfterAuth = false
            }
        }

        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = Neruppu.colors.surface,
                    modifier = Modifier.height(80.dp),
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Neruppu.colors.textPrimary,
                            selectedTextColor = Neruppu.colors.textPrimary,
                            unselectedIconColor = Neruppu.colors.textSecondary,
                            unselectedTextColor = Neruppu.colors.textSecondary,
                            indicatorColor = Neruppu.colors.orange.copy(alpha = 0.1f)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { requestEventsAuthentication() },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_events), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Neruppu.colors.textPrimary,
                            selectedTextColor = Neruppu.colors.textPrimary,
                            unselectedIconColor = Neruppu.colors.textSecondary,
                            unselectedTextColor = Neruppu.colors.textSecondary,
                            indicatorColor = Neruppu.colors.orange.copy(alpha = 0.1f)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Neruppu.colors.textPrimary,
                            selectedTextColor = Neruppu.colors.textPrimary,
                            unselectedIconColor = Neruppu.colors.textSecondary,
                            unselectedTextColor = Neruppu.colors.textSecondary,
                            indicatorColor = Neruppu.colors.orange.copy(alpha = 0.1f)
                        )
                    )
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                when (selectedTab) {
                    0 -> {
                        if (service != null) {
                            val isMonitoring by service.isMonitoring.collectAsState()
                            val motionLevel by service.motionLevel.collectAsState()
                            val audioLevel by service.audioLevel.collectAsState()
                            val lightLevel by service.lightLevel.collectAsState()
                            val sessionStartTime by service.sessionStartTime.collectAsState()
                            val lastGuardedTime by service.lastGuardedTime.collectAsState()
                            val cooldownRemainingSeconds by service.cooldownRemainingSeconds.collectAsState()
                            val cooldownSource by service.cooldownSource.collectAsState()

                            val effectiveDarkTheme = when (themeMode) {
                                "dark" -> true
                                "light" -> false
                                else -> isSystemInDarkTheme()
                            }
                            DashboardScreen(
                                isMonitoring = isMonitoring,
                                motionLevel = motionLevel,
                                audioLevel = audioLevel,
                                lightLevel = lightLevel,
                                lightDeltaLux = lightDeltaLux,
                                lightThresholdLux = lightThresholdLux,
                                accelerometerRatio = accelerometerRatio,
                                accelerometerThresholdReached = accelerometerThresholdReached,
                                    onToggleMonitoring = {
                                        if (!isMonitoring) {
                                            val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                            val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (!hasCamera || !hasAudio) {
                                                hasPermissions = false
                                                return@DashboardScreen
                                            }
                                            val intent = Intent(context, MonitoringService::class.java)
                                            context.startForegroundService(intent)
                                            service.toggleMonitoring()
                                        } else {
                                            requestStopAuthentication()
                                        }
                                    },
                                useFrontCamera = useFrontCamera,
                                sessionStartTime = sessionStartTime,
                                lastGuardedTime = lastGuardedTime,
                                cooldownRemainingSeconds = cooldownRemainingSeconds,
                                cooldownSource = cooldownSource,
                                motionThresholdPercent = motionThresholdPercent,
                                audioThresholdRms = audioThresholdRms,
                                soundPausedReason = soundPausedReason,
                                capabilities = sensorCapabilities,
                                motionEnabled = motionEnabled,
                                soundEnabled = soundEnabled,
                                lightEnabled = lightEnabled,
                                isDarkTheme = effectiveDarkTheme,
                                onToggleTheme = {
                                    onThemeModeChange(if (effectiveDarkTheme) "light" else "dark")
                                },
                                cameraLensLabel = cameraLensLabel,
                                onCameraPreviewProviderChanged = { provider ->
                                    monitoringService.value?.setCameraPreviewProvider(provider)
                                }
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Neruppu.colors.orange)
                            }
                        }
                    }
                    1 -> {
                        LogsScreen(
                            viewModel = logsViewModel,
                            onRequestDelete = { logsViewModel.requestDelete() }
                        )
                    }
                    2 -> {
                        SettingsScreen(
                            motionEnabled = motionEnabled,
                            onMotionToggle = {
                                motionEnabled = it
                                prefs.edit().putBoolean("motion_enabled", it).apply()
                            },
                            soundEnabled = soundEnabled,
                            onSoundToggle = {
                                soundEnabled = it
                                prefs.edit().putBoolean("sound_enabled", it).apply()
                            },
                            lightEnabled = lightEnabled,
                            onLightToggle = {
                                lightEnabled = it
                                prefs.edit().putBoolean("light_enabled", it).apply()
                            },
                            accelerometerEnabled = accelerometerEnabled,
                            onAccelerometerToggle = {
                                accelerometerEnabled = it
                                prefs.edit().putBoolean("accelerometer_enabled", it).apply()
                            },
                            cameraSensitivityPercent = cameraSensitivityPercent,
                            onCameraSensitivityChange = {
                                cameraSensitivityPercent = it
                                prefs.edit().putInt("camera_sensitivity_percent", it).apply()
                            },
                            microphoneSensitivityPercent = microphoneSensitivityPercent,
                            onMicrophoneSensitivityChange = {
                                microphoneSensitivityPercent = it
                                prefs.edit().putInt("microphone_sensitivity_percent", it).apply()
                            },
                            lightSensitivityPercent = lightSensitivityPercent,
                            onLightSensitivityChange = {
                                lightSensitivityPercent = it
                                prefs.edit().putInt("light_sensitivity_percent", it).apply()
                            },
                            localNotifications = localNotifications,
                            onLocalNotificationsToggle = {
                                localNotifications = it
                                prefs.edit()
                                    .putBoolean("local_notifications", it)
                                    .remove("push_alerts")
                                    .apply()
                            },
                            savePhotos = savePhotos,
                            onSavePhotosToggle = {
                                savePhotos = it
                                prefs.edit().putBoolean("save_photos", it).apply()
                            },
                            saveAudioEnabled = saveAudioEnabled,
                            onSaveAudioToggle = {
                                saveAudioEnabled = it
                                prefs.edit().putBoolean("save_audio_enabled", it).apply()
                            },
                            audioCaptureScope = audioCaptureScope,
                            onAudioCaptureScopeChange = { scope ->
                                audioCaptureScope = AudioCaptureScope.normalize(scope)
                                prefs.edit()
                                    .putString(AudioCaptureScope.PREF_KEY, audioCaptureScope)
                                    .apply()
                            },
                            audioClipDurationSeconds = audioClipDurationSeconds,
                            onAudioClipDurationChange = { seconds ->
                                val sanitized = AudioDuration.sanitize(seconds)
                                audioClipDurationSeconds = sanitized
                                prefs.edit()
                                    .putInt("audio_clip_duration_seconds", sanitized)
                                    .apply()
                            },
                            cameraLensOptions = cameraLensOptions,
                            cameraLensMode = cameraLensMode,
                            onCameraLensModeChange = {
                                cameraLensMode = it
                                useFrontCamera = it == CameraLensOption.MODE_FRONT
                                prefs.edit().putString("camera_lens_mode", it).apply()
                            },
                            saveVideos = saveVideos,
                            onSaveVideosToggle = {
                                saveVideos = it
                                prefs.edit().putBoolean("save_videos", it).apply()
                            },
                            preRollEnabled = preRollEnabled,
                            onPreRollToggle = { enabled ->
                                preRollEnabled = enabled
                                prefs.edit().putBoolean("preroll_enabled", enabled).apply()
                                if (enabled && !saveVideos) {
                                    saveVideos = true
                                    prefs.edit().putBoolean("save_videos", true).apply()
                                }
                            },
                            flashOnAlert = flashOnAlert,
                            onFlashOnAlertToggle = {
                                flashOnAlert = it
                                prefs.edit().putBoolean("flash_on_alert", it).apply()
                            },
                            wifiEnabled = wifiEnabled,
                            onWifiToggle = {
                                wifiEnabled = it
                                prefs.edit().putBoolean("wifi_enabled", it).apply()
                            },
                            chargerEnabled = chargerEnabled,
                            onChargerToggle = {
                                chargerEnabled = it
                                prefs.edit().putBoolean("charger_enabled", it).apply()
                            },
                            lowBatteryEnabled = lowBatteryEnabled,
                            onLowBatteryToggle = {
                                lowBatteryEnabled = it
                                prefs.edit().putBoolean("low_battery_enabled", it).apply()
                            },
                            heartbeatEnabled = heartbeatEnabled,
                            onHeartbeatToggle = {
                                heartbeatEnabled = it
                                prefs.edit().putBoolean("heartbeat_enabled", it).apply()
                            },
                            monitoringEventsEnabled = monitoringEventsEnabled,
                            onMonitoringEventsToggle = {
                                monitoringEventsEnabled = it
                                prefs.edit().putBoolean("monitoring_events_enabled", it).apply()
                            },
                            heartbeatIntervalMinutes = heartbeatIntervalMinutes,
                            onHeartbeatIntervalChange = {
                                heartbeatIntervalMinutes = it
                                prefs.edit().putInt("heartbeat_interval_minutes", it).apply()
                            },
                            alertCooldownSeconds = alertCooldownSeconds,
                            onAlertCooldownChange = {
                                alertCooldownSeconds = it
                                prefs.edit().putInt("alert_cooldown_seconds", it).apply()
                            },
                            photoCaptureScope = photoCaptureScope,
                            onPhotoCaptureScopeChange = { scope ->
                                photoCaptureScope = PhotoCaptureScope.normalize(scope)
                                prefs.edit()
                                    .putString(PhotoCaptureScope.PREF_KEY, photoCaptureScope)
                                    .apply()
                            },
                            capabilities = sensorCapabilities,
                            calibrationAvailable = service != null,
                            calibrationActive = calibrationActive,
                            onCalibrationToggle = { active -> calibrationActive = active },
                            isMonitoring = isMonitoring,
                            motionLevel = motionLevel,
                            audioLevel = audioLevel,
                            motionThresholdPercent = motionThresholdPercent,
                            audioThresholdRms = audioThresholdRms,
                            lightLevel = lightLevel,
                            lightDeltaLux = lightDeltaLux,
                            lightThresholdLux = lightThresholdLux,
                            autoDeleteEnabled = autoDeleteEnabled,
                            onAutoDeleteToggle = { enabled ->
                                autoDeleteEnabled = enabled
                                prefs.edit().putBoolean(MediaStorageLimit.PREF_AUTO_DELETE, enabled).apply()
                                if (enabled) {
                                    activityScope.launch {
                                        runCatching {
                                            mediaStorageRepository.enforceStorageLimit(
                                                MediaStorageLimit.bytesFor(storageLimitMb)
                                            )
                                        }
                                        storageUsedBytes = runCatching {
                                            mediaStorageRepository.getStorageUsageBytes()
                                        }.getOrDefault(storageUsedBytes)
                                    }
                                }
                            },
                            storageLimitMb = storageLimitMb,
                            onStorageLimitChange = { requested ->
                                val sanitized = MediaStorageLimit.sanitize(requested)
                                storageLimitMb = sanitized
                                prefs.edit().putInt("media_storage_limit_mb", sanitized).apply()
                                if (autoDeleteEnabled) {
                                    activityScope.launch {
                                        runCatching {
                                            mediaStorageRepository.enforceStorageLimit(
                                                MediaStorageLimit.bytesFor(sanitized)
                                            )
                                        }
                                        storageUsedBytes = runCatching {
                                            mediaStorageRepository.getStorageUsageBytes()
                                        }.getOrDefault(storageUsedBytes)
                                    }
                                }
                            },
                            storageUsedBytes = storageUsedBytes,
                            videoCaptureScope = videoCaptureScope,
                            onVideoCaptureScopeChange = { scope ->
                                videoCaptureScope = VideoCaptureScope.normalize(scope)
                                prefs.edit().putString(VideoCaptureScope.PREF_KEY, videoCaptureScope).apply()
                            },
                            videoDurationSeconds = videoDurationSeconds,
                            onVideoDurationChange = { seconds ->
                                val sanitized = VideoDuration.sanitize(seconds)
                                videoDurationSeconds = sanitized
                                prefs.edit().putInt("video_duration_seconds", sanitized).apply()
                            },
                            cameraPreviewActive = showCameraPreview,
                            onCameraPreviewToggle = { showCameraPreview = !showCameraPreview },
                            onCameraPreviewProviderChanged = { provider ->
                                monitoringService.value?.setCameraPreviewProvider(provider)
                            }
                        )
                    }
                }

                if (showStopCodeDialog) {
                    PasswordManagementDialog(
                        title = "Verify code",
                        description = "Enter your code to stop guarding. If you cancel, guarding continues.",
                        fields = listOf(
                            PasswordField(
                                label = "Code",
                                value = stopCode,
                                onValueChange = { stopCode = it.filter(Char::isDigit) },
                                isPassword = true,
                                digitsOnly = true
                            )
                        ),
                        confirmText = "Verify",
                        isVisible = showStopCodeDialog,
                        onConfirm = {
                            if (deletePasswordRepository.verifyPassword(stopCode)) {
                                showStopCodeDialog = false
                                stopCode = ""
                                performVerifiedStop()
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Code is incorrect.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onDismiss = {
                            showStopCodeDialog = false
                            stopCode = ""
                        }
                    )
                }

                if (showEventsCodeDialog) {
                    PasswordManagementDialog(
                        title = "Verify code",
                        description = "Enter your code to view past events. If you cancel, events stay hidden.",
                        fields = listOf(
                            PasswordField(
                                label = "Code",
                                value = eventsCode,
                                onValueChange = { eventsCode = it.filter(Char::isDigit) },
                                isPassword = true,
                                digitsOnly = true
                            )
                        ),
                        confirmText = "Verify",
                        isVisible = showEventsCodeDialog,
                        onConfirm = {
                            if (deletePasswordRepository.verifyPassword(eventsCode)) {
                                showEventsCodeDialog = false
                                eventsCode = ""
                                selectedTab = 1
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "Code is incorrect.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onDismiss = {
                            showEventsCodeDialog = false
                            eventsCode = ""
                        }
                    )
                }
            }
        }
    }

    private fun detectSensorCapabilities(context: Context): SensorCapabilities {
        val packageManager = context.packageManager
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return SensorCapabilities(
            hasCamera = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY),
            hasMicrophone = packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE),
            hasLight = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT) != null,
            hasAccelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        )
    }
}
