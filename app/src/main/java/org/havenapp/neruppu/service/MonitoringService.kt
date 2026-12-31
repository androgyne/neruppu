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

package org.havenapp.neruppu.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.Preview
import org.havenapp.neruppu.BuildConfig
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleService
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.havenapp.neruppu.R
import org.havenapp.neruppu.data.audio.AudioRecorder
import org.havenapp.neruppu.data.camera.CameraManager
import org.havenapp.neruppu.data.sensors.*
import org.havenapp.neruppu.domain.util.MediaStorageLimit
import org.havenapp.neruppu.domain.model.Event
import org.havenapp.neruppu.domain.model.CameraLensOption
import org.havenapp.neruppu.domain.util.AlertCooldownGate
import org.havenapp.neruppu.domain.util.BatteryAlertTracker
import org.havenapp.neruppu.domain.util.HeartbeatInterval
import org.havenapp.neruppu.domain.model.SensorType
import org.havenapp.neruppu.domain.model.UploadStatus
import org.havenapp.neruppu.domain.model.SensorEvent
import org.havenapp.neruppu.domain.model.AlertTarget
import org.havenapp.neruppu.domain.util.AudioCapturePolicy
import org.havenapp.neruppu.domain.util.AudioCaptureScope
import org.havenapp.neruppu.domain.util.AudioDuration
import org.havenapp.neruppu.domain.util.PhotoCapturePolicy
import org.havenapp.neruppu.domain.util.PhotoCaptureScope
import org.havenapp.neruppu.domain.repository.AlertTargetRepository
import org.havenapp.neruppu.domain.repository.MediaStorageRepository
import org.havenapp.neruppu.domain.repository.AuthProtectionRepository
import org.havenapp.neruppu.domain.repository.DeletePasswordRepository
import org.havenapp.neruppu.domain.repository.MediaUploadRepository
import org.havenapp.neruppu.domain.repository.SensorRepository
import org.havenapp.neruppu.domain.usecase.HandleSensorEventUseCase
import org.havenapp.neruppu.domain.usecase.AttachAudioToEventUseCase
import org.havenapp.neruppu.domain.util.AccelerometerMotionTracker
import org.havenapp.neruppu.domain.util.SensorSensitivity
import org.havenapp.neruppu.domain.util.VideoCapturePolicy
import org.havenapp.neruppu.domain.util.VideoCaptureScope
import org.havenapp.neruppu.domain.util.VideoDuration
import org.havenapp.neruppu.worker.EventNotificationWorker
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import javax.inject.Inject

@AndroidEntryPoint
class MonitoringService : LifecycleService() {

    @Inject
    lateinit var sensorRepository: SensorRepository

    @Inject
    lateinit var handleSensorEventUseCase: HandleSensorEventUseCase

    @Inject
    lateinit var attachAudioToEventUseCase: AttachAudioToEventUseCase

    @Inject
    lateinit var alertTargetRepository: AlertTargetRepository

    @Inject
    lateinit var mediaUploadRepository: MediaUploadRepository

    @Inject
    lateinit var mediaStorageRepository: MediaStorageRepository

    @Inject
    lateinit var cameraManager: CameraManager

    @Inject
    lateinit var deletePasswordRepository: DeletePasswordRepository

    @Inject
    lateinit var authProtectionRepository: AuthProtectionRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wakeLockRefreshJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var sensorsJob: Job? = null
    private var heartbeatJob: Job? = null
    private var keepAliveJob: Job? = null
    
    private lateinit var accelerometerDriver: AccelerometerDriver
    private lateinit var microphoneDriver: MicrophoneDriver
    private lateinit var lightSensorDriver: LightSensorDriver
    private lateinit var significantMotionDriver: SignificantMotionDriver
    private lateinit var audioRecorder: AudioRecorder

    private val _motionLevel = MutableStateFlow(0.0)
    val motionLevel: StateFlow<Double> = _motionLevel

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel

    private val _soundPausedReason = MutableStateFlow<String?>(null)
    val soundPausedReason: StateFlow<String?> = _soundPausedReason

    private val _lightLevel = MutableStateFlow(0f)
    val lightLevel: StateFlow<Float> = _lightLevel

    private val _lightDeltaLux = MutableStateFlow(0f)
    val lightDeltaLux: StateFlow<Float> = _lightDeltaLux

    private val _lightThresholdLux = MutableStateFlow(SensorSensitivity.MIN_LIGHT_CHANGE_LUX)
    val lightThresholdLux: StateFlow<Float> = _lightThresholdLux

    private val _accelerometerRatio = MutableStateFlow(0f)
    val accelerometerRatio: StateFlow<Float> = _accelerometerRatio

    private val _accelerometerThresholdReached = MutableStateFlow(false)
    val accelerometerThresholdReached: StateFlow<Boolean> = _accelerometerThresholdReached

    private val accelerometerMotionTracker =
        AccelerometerMotionTracker(AccelerometerDriver.DEFAULT_EVENT_THRESHOLD)
    private var lastAccelerometerUiUpdate = 0L

    private val _motionThresholdPercent = MutableStateFlow(SensorSensitivity.motionThresholdPercent(50))
    val motionThresholdPercent: StateFlow<Float> = _motionThresholdPercent

    private val _audioThresholdRms = MutableStateFlow(SensorSensitivity.audioThresholdRms(0f, 50))
    val audioThresholdRms: StateFlow<Float> = _audioThresholdRms

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring

    private val _sessionStartTime = MutableStateFlow(0L)
    val sessionStartTime: StateFlow<Long> = _sessionStartTime

    private val _lastGuardedTime = MutableStateFlow(0L)
    val lastGuardedTime: StateFlow<Long> = _lastGuardedTime

    private val _cooldownRemainingSeconds = MutableStateFlow(0)
    val cooldownRemainingSeconds: StateFlow<Int> = _cooldownRemainingSeconds

    private val _cooldownSource = MutableStateFlow<SensorType?>(null)
    val cooldownSource: StateFlow<SensorType?> = _cooldownSource

    private var cooldownTickerJob: Job? = null

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    inner class LocalBinder : Binder() {
        fun getService(): MonitoringService = this@MonitoringService
    }

    private val binder = LocalBinder()

    private var prefChangeJob: Job? = null
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        prefChangeJob?.cancel()
        prefChangeJob = serviceScope.launch {
            delay(500) // debounce
            when (key) {
                "use_front_camera", "camera_lens_mode" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), re-binding camera...")
                    updatePrefValues()
                    startMonitoring()
                }
                "camera_sensitivity_percent", "microphone_sensitivity_percent", "light_sensitivity_percent", "save_photos", "save_photos_scope", "save_audio_enabled", "save_audio_scope", "audio_clip_duration_seconds" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating values...")
                    updatePrefValues()
                }
                "motion_enabled", "sound_enabled", "light_enabled", "accelerometer_enabled" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), restarting sensor flows...")
                    updatePrefValues()
                    restartSensorFlowsIfNeeded()
                }
                "wifi_enabled", "charger_enabled", "low_battery_enabled", "monitoring_events_enabled", "alert_cooldown_seconds", "flash_on_alert" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating values...")
                    updatePrefValues()
                    if (key == "wifi_enabled" || key == "charger_enabled" || key == "low_battery_enabled") {
                        syncExtraSensorListeners()
                    }
                }
                "heartbeat_enabled", "heartbeat_interval_minutes" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating heartbeat...")
                    updatePrefValues()
                    syncHeartbeatJob(forceRestart = true)
                }
                "save_videos", "save_videos_scope", "preroll_enabled", "video_duration_seconds", "local_notifications", "push_alerts" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating values...")
                    updatePrefValues()
                    cameraManager.setPreRollActive(shouldPreRoll())
                }
                "save_videos", "save_videos_scope", "video_duration_seconds", "local_notifications", "push_alerts" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating values...")
                    updatePrefValues()
                }
                "media_storage_limit_mb", "auto_delete_enabled" -> {
                    Log.d("MonitoringService", "Prefs changed ($key), updating storage values...")
                    updatePrefValues()
                    if ((key == "media_storage_limit_mb" || key == "auto_delete_enabled") && autoDeleteEnabledPref) {
                        enforceStorageLimit()
                    }
                }
            }
        }
    }

    private var savePhotosPref = true
    private var motionEnabledPref = true
    private var soundEnabledPref = true
    private var lightEnabledPref = false
    private var saveVideosPref = true
    private var videoCaptureScopePref = VideoCaptureScope.DEFAULT
    private var flashOnAlertPref = false
    private var accelerometerEnabledPref = true
    private var photoCaptureScopePref = PhotoCaptureScope.DEFAULT
    private var cameraSensitivityPercent = SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
    private var microphoneSensitivityPercent = SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
    private var lightSensitivityPercent = SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
    private var lightReferenceLux = 0f
    private var pendingLightDeltaLux = 0f
    private var pendingLightThresholdLux = SensorSensitivity.MIN_LIGHT_CHANGE_LUX
    private var lightHoldJob: Job? = null
    private var localNotificationsEnabledPref = true
    private var videoDurationSecondsPref = VideoDuration.DEFAULT_SECONDS
    private var saveAudioEnabledPref = true
    private var audioCaptureScopePref = AudioCaptureScope.DEFAULT
    private var audioClipDurationSecondsPref = AudioDuration.DEFAULT_SECONDS
    private var useFrontCameraPref = false
    private var lensModePref = CameraLensOption.MODE_AUTO
    private var cooldownSecondsPref = 30
    private var wifiEnabledPref = true
    private var chargerEnabledPref = true
    private var lowBatteryEnabledPref = true
    private var heartbeatEnabledPref = false
    private var monitoringEventsEnabledPref = true
    private var heartbeatIntervalMinutesPref = HeartbeatInterval.DEFAULT_MINUTES
    private var preRollEnabledPref = false

    private fun shouldPreRoll(): Boolean = _isMonitoring.value && saveVideosPref && preRollEnabledPref

    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var powerDisconnectReceiver: BroadcastReceiver? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private var batteryCheckJob: Job? = null
    private var wifiWasConnected = false
    private val batteryAlertTracker = BatteryAlertTracker()
    private var mediaStorageLimitMbPref = MediaStorageLimit.DEFAULT_MB
    private var autoDeleteEnabledPref = MediaStorageLimit.DEFAULT_AUTO_DELETE

    private fun updatePrefValues() {
        val prefs = getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
        savePhotosPref = prefs.getBoolean("save_photos", true)
        saveAudioEnabledPref = prefs.getBoolean("save_audio_enabled", true)
        audioCaptureScopePref = AudioCaptureScope.normalize(
            prefs.getString(AudioCaptureScope.PREF_KEY, AudioCaptureScope.DEFAULT)
        )
        val legacyAudioDuration = prefs.getFloat("audio_capture_duration", AudioDuration.DEFAULT_SECONDS.toFloat())
            .toInt()
        audioClipDurationSecondsPref = AudioDuration.sanitize(
            prefs.getInt("audio_clip_duration_seconds", legacyAudioDuration)
        )
        motionEnabledPref = prefs.getBoolean("motion_enabled", true)
        soundEnabledPref = prefs.getBoolean("sound_enabled", true)
        lightEnabledPref = prefs.getBoolean("light_enabled", false)
        saveVideosPref = prefs.getBoolean("save_videos", true)
        videoCaptureScopePref = VideoCaptureScope.normalize(
            prefs.getString(VideoCaptureScope.PREF_KEY, VideoCaptureScope.DEFAULT)
        )
        flashOnAlertPref = prefs.getBoolean("flash_on_alert", false)
        accelerometerEnabledPref = prefs.getBoolean("accelerometer_enabled", true)
        preRollEnabledPref = prefs.getBoolean("preroll_enabled", false)
        photoCaptureScopePref = PhotoCaptureScope.normalize(
            prefs.getString(PhotoCaptureScope.PREF_KEY, PhotoCaptureScope.DEFAULT)
        )
        cameraSensitivityPercent = prefs.getInt(
            "camera_sensitivity_percent",
            SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
        ).coerceIn(0, 100)
        microphoneSensitivityPercent = prefs.getInt(
            "microphone_sensitivity_percent",
            SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
        ).coerceIn(0, 100)
        lightSensitivityPercent = prefs.getInt(
            "light_sensitivity_percent",
            SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT
        ).coerceIn(0, 100)
        localNotificationsEnabledPref = prefs.getBoolean(
            "local_notifications",
            prefs.getBoolean("push_alerts", true)
        )
        videoDurationSecondsPref = VideoDuration.sanitize(
            prefs.getInt("video_duration_seconds", VideoDuration.DEFAULT_SECONDS)
        )
        val legacyFront = prefs.getBoolean("use_front_camera", false)
        lensModePref = prefs.getString("camera_lens_mode", null)
            ?: if (legacyFront) CameraLensOption.MODE_FRONT else CameraLensOption.MODE_AUTO
        useFrontCameraPref = lensModePref == CameraLensOption.MODE_FRONT
        cameraManager.setLensPreference(lensModePref)
        cooldownSecondsPref = prefs.getInt("alert_cooldown_seconds", 30)
            .coerceIn(COOLDOWN_MIN_SECONDS, COOLDOWN_MAX_SECONDS)
        wifiEnabledPref = prefs.getBoolean("wifi_enabled", true)
        chargerEnabledPref = prefs.getBoolean("charger_enabled", true)
        lowBatteryEnabledPref = prefs.getBoolean("low_battery_enabled", true)
        heartbeatEnabledPref = prefs.getBoolean("heartbeat_enabled", false)
        monitoringEventsEnabledPref = prefs.getBoolean("monitoring_events_enabled", true)
        heartbeatIntervalMinutesPref = HeartbeatInterval.normalize(
            prefs.getInt("heartbeat_interval_minutes", HeartbeatInterval.DEFAULT_MINUTES)
        )
        _motionThresholdPercent.value = SensorSensitivity.motionThresholdPercent(cameraSensitivityPercent)
        _audioThresholdRms.value = SensorSensitivity.audioThresholdRms(slowBaseline, microphoneSensitivityPercent)
        pendingLightThresholdLux = SensorSensitivity.lightChangeThreshold(
            lightReferenceLux,
            lightSensitivityPercent
        )
        if (lightHoldJob?.isActive != true) {
            _lightThresholdLux.value = pendingLightThresholdLux
        }
        mediaStorageLimitMbPref = MediaStorageLimit.sanitize(
            prefs.getInt("media_storage_limit_mb", MediaStorageLimit.DEFAULT_MB)
        )
        autoDeleteEnabledPref = prefs.getBoolean(
            MediaStorageLimit.PREF_AUTO_DELETE,
            MediaStorageLimit.DEFAULT_AUTO_DELETE
        )
    }

    private fun shouldRecordAudioForEvent(type: SensorType): Boolean =
        AudioCapturePolicy.shouldRecord(type, saveAudioEnabledPref, audioCaptureScopePref)

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return binder
    }

    private var isRecordingAudio = AtomicBoolean(false)
    private val microphoneEventGuardMs = 3_000L
    private val recordingEventIdsLock = Any()
    private val recordingEventIds = mutableListOf<Long>()
    private var lastNoiseTime = 0L
    private val alertCooldownGate = AlertCooldownGate()
    private var flashAlertJob: Job? = null
    private var microphoneJob: Job? = null
    private var uiSensorsJob: Job? = null

    private fun startCooldownTicker() {
        cooldownTickerJob?.cancel()
        cooldownTickerJob = serviceScope.launch {
            while (isActive && _isMonitoring.value) {
                updateCooldownRemaining()
                delay(250)
            }
        }
    }

    private fun stopCooldownTicker() {
        cooldownTickerJob?.cancel()
        cooldownTickerJob = null
        _cooldownRemainingSeconds.value = 0
        _cooldownSource.value = null
    }

    private fun updateCooldownRemaining() {
        val remaining = alertCooldownGate.remainingMillis(
            System.currentTimeMillis(),
            cooldownSecondsPref * 1000L
        )
        val remainingSeconds = ((remaining + 999L) / 1000L).toInt()
        _cooldownRemainingSeconds.value = remainingSeconds
        if (remainingSeconds == 0) {
            _cooldownSource.value = null
        }
    }

    private fun armCooldown(source: SensorType, nowMillis: Long = System.currentTimeMillis()) {
        alertCooldownGate.reset()
        alertCooldownGate.tryAcquire(nowMillis, cooldownSecondsPref * 1000L)
        _cooldownSource.value = source
        updateCooldownRemaining()
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("MonitoringService", "onCreate [PID: ${Process.myPid()}]")
        
        lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                Log.d("MonitoringService", "Lifecycle event: $event")
            }
        })

        createNotificationChannel()
        updateNotification()

        accelerometerDriver = AccelerometerDriver(this)
        microphoneDriver = MicrophoneDriver()
        lightSensorDriver = LightSensorDriver(this)
        significantMotionDriver = SignificantMotionDriver(this)
        audioRecorder = AudioRecorder(this)
        
        updatePrefValues()
        val prefs = getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        cleanupMediaStorage()

        serviceScope.launch {
            runCatching {
                if (alertTargetRepository.activeTarget == AlertTarget.NONE) {
                    sensorRepository.markPendingUploadsAsLocalOnly()
                }
            }.onFailure { error ->
                Log.w("MonitoringService", "Failed to reconcile pending uploads", error)
            }
        }

        _sessionStartTime.value = prefs.getLong("session_start_time", 0L)
        _lastGuardedTime.value = prefs.getLong("last_guarded_time", 0L)

        startHeartbeat()
        // Sensors will be started based on isMonitoring or UI visibility
        startMonitoringIfNeeded()
    }

    private fun cleanupMediaStorage() {
        serviceScope.launch {
            runCatching {
                mediaStorageRepository.cleanupOrphanedMedia()
                if (autoDeleteEnabledPref) {
                    mediaStorageRepository.enforceStorageLimit(
                        MediaStorageLimit.bytesFor(mediaStorageLimitMbPref)
                    )
                }
            }.onFailure { error ->
                Log.w("MonitoringService", "Storage cleanup failed", error)
            }
        }
    }

    private fun enforceStorageLimit() {
        if (!autoDeleteEnabledPref) return
        serviceScope.launch {
            runCatching {
                mediaStorageRepository.enforceStorageLimit(
                    MediaStorageLimit.bytesFor(mediaStorageLimitMbPref)
                )
            }.onFailure { error ->
                Log.w("MonitoringService", "Storage limit enforcement failed", error)
            }
        }
    }

    private fun startHeartbeat() {
        if (!BuildConfig.DEBUG) return
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                Log.v("MonitoringService", "HEARTBEAT - Monitoring: ${_isMonitoring.value}, UI: ${_uiActive.value}, PID: ${Process.myPid()}")
                delay(10000)
            }
        }
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Neruppu:MonitoringWakeLock")
        }
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire(10 * 60 * 1000L) // 10-minute timeout
            Log.d("MonitoringService", "WakeLock acquired")
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
            Log.d("MonitoringService", "WakeLock released")
        }
    }

    private fun startWakeLockIfNeeded() {
        if (_isMonitoring.value) {
            acquireWakeLock()
            startWakeLockRefresh()
        }
    }

    private fun stopWakeLockIfNeeded() {
        if (!_isMonitoring.value) {
            wakeLockRefreshJob?.cancel()
            wakeLockRefreshJob = null
            releaseWakeLock()
        }
    }

    private fun startWakeLockRefresh() {
        wakeLockRefreshJob?.cancel()
        wakeLockRefreshJob = serviceScope.launch {
            while (isActive && _isMonitoring.value) {
                delay(480 * 1000L) // Refresh every ~8 minutes (before 10-min timeout)
                if (_isMonitoring.value) {
                    val timeout = calculateWakeLockTimeout()
                    val powerManager = getSystemService(POWER_SERVICE) as PowerManager
                    if (wakeLock?.isHeld == true) {
                        wakeLock?.release()
                        Log.d("MonitoringService", "WakeLock refreshed (adaptive timeout: ${timeout/1000/60}min)")
                    }
                    wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Neruppu:MonitoringWakeLock")
                    wakeLock?.acquire(timeout)
                }
            }
        }
    }

    private fun calculateWakeLockTimeout(): Long {
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
        val batteryLevel = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val chargingStatus = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_STATUS)
        val isCharging = chargingStatus == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                        chargingStatus == android.os.BatteryManager.BATTERY_STATUS_FULL

        return when {
            isCharging -> 10 * 60 * 1000L // 10 minutes when charging
            batteryLevel < 20 -> 5 * 60 * 1000L // 5 minutes when battery low
            batteryLevel < 50 -> 7 * 60 * 1000L // 7 minutes when medium battery
            else -> 10 * 60 * 1000L // 10 minutes when high battery
        }
    }

    private fun startMonitoringIfNeeded() {
        // We need the service to be "active" (startMonitoring) if:
        // 1. We are actually monitoring (background or foreground)
        // 2. The UI is active and needs a preview/sensor levels
        if (_isMonitoring.value || _uiActive.value) {
            startMonitoring()
        } else {
            stopMonitoring()
        }
    }

    fun setCameraPreviewProvider(provider: Preview.SurfaceProvider?) {
        cameraManager.setPreviewSurfaceProvider(provider)
        if (provider != null) {
            _uiActive.value = true
            startMonitoring()
        } else if (_isMonitoring.value) {
            startMonitoring()
        } else {
            _uiActive.value = false
            startMonitoringIfNeeded()
        }
    }

    private val _uiActive = MutableStateFlow(false)
    fun setUiActive(active: Boolean) {
        _uiActive.value = active
        if (active) {
            startMonitoring()
        } else {
            startMonitoringIfNeeded()
        }
    }


    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        println("Neruppu: onStartCommand action=${intent?.action}")
        Log.d("MonitoringService", "onStartCommand: action=${intent?.action}")
        
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                if (deletePasswordRepository.hasPassword() && authProtectionRepository.protectStopping) {
                    Log.i("MonitoringService", "Stop service blocked: authentication required")
                } else {
                    Log.i("MonitoringService", "Stopping service via notification action")
                    stopSelf()
                }
            }
            "TRIGGER_MOTION_EVENT" -> {
                val level = intent.getDoubleExtra("motion_level", 0.0)
                serviceScope.launch {
                    handleEvent(SensorType.CAMERA_MOTION, "Motion detected (${intensityPercent(level.toFloat(), _motionThresholdPercent.value)}% of threshold)")
                }
            }
        }
        
        return START_STICKY
    }

    private fun syncExtraSensorListeners() {
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager
        val needWifi = _isMonitoring.value && wifiEnabledPref
        if (needWifi && connectivityManager != null && wifiNetworkCallback == null) {
            wifiWasConnected = false
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    wifiWasConnected = true
                }

                override fun onLost(network: Network) {
                    val hadWifi = wifiWasConnected
                    wifiWasConnected = false
                    if (hadWifi && _isMonitoring.value && wifiEnabledPref) {
                        Log.i("MonitoringService", "Wi-Fi connection lost")
                        serviceScope.launch {
                            handleEvent(SensorType.WIFI, "Wi-Fi connection lost", bypassCooldown = true)
                        }
                    }
                }
            }
            try {
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build()
                connectivityManager.registerNetworkCallback(request, callback)
                wifiNetworkCallback = callback
            } catch (e: Exception) {
                Log.w("MonitoringService", "Unable to register Wi-Fi callback", e)
            }
        } else if (!needWifi && wifiNetworkCallback != null) {
            try {
                connectivityManager?.unregisterNetworkCallback(wifiNetworkCallback!!)
            } catch (_: Exception) {
            }
            wifiNetworkCallback = null
            wifiWasConnected = false
        }

        val needCharger = _isMonitoring.value && chargerEnabledPref
        if (needCharger && powerDisconnectReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_POWER_DISCONNECTED &&
                        _isMonitoring.value && chargerEnabledPref
                    ) {
                        Log.i("MonitoringService", "Charger disconnected")
                        serviceScope.launch {
                            handleEvent(SensorType.POWER, "Charger disconnected", bypassCooldown = true)
                        }
                    }
                }
            }
            try {
                ContextCompat.registerReceiver(
                    this,
                    receiver,
                    IntentFilter(Intent.ACTION_POWER_DISCONNECTED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                powerDisconnectReceiver = receiver
            } catch (e: Exception) {
                Log.w("MonitoringService", "Unable to register charger receiver", e)
            }
        } else if (!needCharger && powerDisconnectReceiver != null) {
            try {
                unregisterReceiver(powerDisconnectReceiver)
            } catch (_: Exception) {
            }
            powerDisconnectReceiver = null
        }

        val needBattery = _isMonitoring.value && lowBatteryEnabledPref
        if (needBattery && batteryReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                        handleBatteryIntent(intent)
                    }
                }
            }
            try {
                val sticky = ContextCompat.registerReceiver(
                    this,
                    receiver,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                batteryReceiver = receiver
                sticky?.let { handleBatteryIntent(it) }
            } catch (e: Exception) {
                Log.w("MonitoringService", "Unable to register battery receiver", e)
            }
        } else if (!needBattery && batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: Exception) {
            }
            batteryReceiver = null
        }

        syncBatteryCheckJob(needBattery)
        syncHeartbeatJob()
    }

    private fun syncBatteryCheckJob(needBattery: Boolean) {
        if (!needBattery) {
            batteryCheckJob?.cancel()
            batteryCheckJob = null
            return
        }
        if (batteryCheckJob?.isActive == true) return
        batteryCheckJob = serviceScope.launch {
            while (isActive && _isMonitoring.value && lowBatteryEnabledPref) {
                delay(BATTERY_CHECK_INTERVAL_MS)
                if (_isMonitoring.value && lowBatteryEnabledPref) {
                    checkBatteryLevel()
                }
            }
        }
    }

    private fun checkBatteryLevel() {
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return
        val percent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (percent !in 0..100) return
        val status = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        val charging = batteryManager.isCharging ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        processBatteryLevel(percent, charging)
    }

    private fun handleBatteryIntent(intent: Intent) {
        if (!_isMonitoring.value || !lowBatteryEnabledPref) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) {
            (level * 100) / scale
        } else {
            (getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }
        if (percent !in 0..100) return

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val charging = plugged ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        processBatteryLevel(percent, charging)
    }

    private fun processBatteryLevel(percent: Int, charging: Boolean) {
        if (!_isMonitoring.value || !lowBatteryEnabledPref) return
        val threshold = batteryAlertTracker.update(percent, charging) ?: return

        Log.i("MonitoringService", "Low battery threshold reached: $percent% (threshold $threshold%)")
        serviceScope.launch {
            if (_isMonitoring.value && lowBatteryEnabledPref) {
                handleEvent(
                    type = SensorType.BATTERY,
                    description = "Battery low: $percent% (threshold $threshold%)",
                    bypassCooldown = true
                )
            }
        }
    }

    private fun syncHeartbeatJob(forceRestart: Boolean = false) {
        val needHeartbeat = _isMonitoring.value && heartbeatEnabledPref
        if (!needHeartbeat) {
            keepAliveJob?.cancel()
            keepAliveJob = null
            return
        }
        if (keepAliveJob?.isActive == true && !forceRestart) return
        keepAliveJob?.cancel()
        val intervalMs = HeartbeatInterval.normalize(heartbeatIntervalMinutesPref) * 60_000L
        keepAliveJob = serviceScope.launch {
            while (isActive && _isMonitoring.value && heartbeatEnabledPref) {
                delay(intervalMs)
                if (_isMonitoring.value && heartbeatEnabledPref) {
                    Log.i("MonitoringService", "Heartbeat interval reached")
                    handleEvent(
                        type = SensorType.HEARTBEAT,
                        description = "Neruppu is still running",
                        bypassCooldown = true
                    )
                }
            }
        }
    }

    private fun releaseExtraSensorListeners() {
        wifiNetworkCallback?.let { callback ->
            try {
                (getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager)
                    ?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
        wifiNetworkCallback = null
        wifiWasConnected = false
        powerDisconnectReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
        powerDisconnectReceiver = null
        batteryReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
        batteryReceiver = null
        batteryCheckJob?.cancel()
        batteryCheckJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    private fun restartSensorFlowsIfNeeded() {
        if (!_isMonitoring.value && !_uiActive.value) return
        microphoneJob?.cancel()
        microphoneJob = null
        uiSensorsJob?.cancel()
        uiSensorsJob = null
        sensorsJob?.cancel()
        sensorsJob = null
        startMonitoring()
    }

    fun toggleMonitoring() {
        val now = System.currentTimeMillis()
        _isMonitoring.value = !_isMonitoring.value
        if (_isMonitoring.value) {
            Log.d("MonitoringService", "Monitoring ACTIVATED")
            alertCooldownGate.reset()
            batteryAlertTracker.reset()
            updateCooldownRemaining()
            startCooldownTicker()
            resetAccelerometerState()
            fastBaseline = 0f
            slowBaseline = 0f
            _audioThresholdRms.value = SensorSensitivity.audioThresholdRms(0f, microphoneSensitivityPercent)
            _sessionStartTime.value = now
            getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
                .edit()
                .putLong("session_start_time", now)
                .remove("last_guarded_time")
                .apply()
            startWakeLockIfNeeded()
            updateNotification()
        } else {
            Log.d("MonitoringService", "Monitoring DEACTIVATED")
            stopCooldownTicker()
            resetAccelerometerState()
            _lastGuardedTime.value = now
            getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
                .edit()
                .remove("session_start_time")
                .putLong("last_guarded_time", now)
                .apply()
            stopWakeLockIfNeeded()
            updateNotification()
        }
        val transitionType = if (_isMonitoring.value) SensorType.MONITORING_START else SensorType.MONITORING_STOP
        val transitionDescription = if (_isMonitoring.value) {
            buildMonitoringStartDescription()
        } else {
            "Monitoring stopped"
        }
        if (monitoringEventsEnabledPref) {
            armCooldown(transitionType, now)
        }
        syncExtraSensorListeners()
        cameraManager.setPreRollActive(shouldPreRoll())
        startMonitoringIfNeeded()
        if (monitoringEventsEnabledPref) {
            serviceScope.launch {
                handleEvent(transitionType, transitionDescription, bypassCooldown = true)
            }
        }
    }

    private fun buildMonitoringStartDescription(): String {
        val prefs = getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
        val monitors = listOf(
            "Motion detection" to prefs.getBoolean("motion_enabled", true),
            "Acoustic monitor" to prefs.getBoolean("sound_enabled", true),
            "Luminosity" to prefs.getBoolean("light_enabled", false),
            "Accelerometer" to prefs.getBoolean("accelerometer_enabled", true),
            "Wi-Fi disconnection" to prefs.getBoolean("wifi_enabled", true),
            "Charger disconnection" to prefs.getBoolean("charger_enabled", true),
            "Low battery" to prefs.getBoolean("low_battery_enabled", true),
            "Heartbeat" to prefs.getBoolean("heartbeat_enabled", false)
        )
        val enabled = monitors.filter { it.second }.map { it.first }
        val disabled = monitors.filterNot { it.second }.map { it.first }
        return buildString {
            append("Monitoring started")
            append("\nEnabled: ").append(enabled.joinToString(", ").ifEmpty { "none" })
            append("\nDisabled: ").append(disabled.joinToString(", ").ifEmpty { "none" })
        }
    }

    private fun stopMonitoring() {
        Log.d("MonitoringService", "stopMonitoring() called - Monitoring: ${_isMonitoring.value}, UI: ${_uiActive.value}")
        
        // ONLY unbind camera if NO ONE needs it (not monitoring AND UI is not visible)
        if (!_isMonitoring.value && !_uiActive.value) {
            Log.d("MonitoringService", "Releasing camera system (Idle & UI hidden)")
            cameraManager.unbind()
        } else {
            Log.d("MonitoringService", "Keeping camera bound for Preview/UI")
        }

        microphoneJob?.cancel()
        microphoneJob = null
        uiSensorsJob?.cancel()
        uiSensorsJob = null
        sensorsJob?.cancel()
        sensorsJob = null
        isRecordingAudio.set(false)
        _audioLevel.value = 0f
        _soundPausedReason.value = null
        _lightLevel.value = 0f
        lightHoldJob?.cancel()
        lightHoldJob = null
        pendingLightDeltaLux = 0f
        pendingLightThresholdLux = SensorSensitivity.MIN_LIGHT_CHANGE_LUX
        _lightDeltaLux.value = 0f
        lightReferenceLux = 0f
        _lightThresholdLux.value = SensorSensitivity.MIN_LIGHT_CHANGE_LUX
        resetAccelerometerState()
        cameraManager.setPreRollActive(false)
        releaseExtraSensorListeners()
    }


    private fun startMonitoring() {
        Log.d("MonitoringService", "startMonitoring() called - Monitoring: ${_isMonitoring.value}, UI: ${_uiActive.value}")
        
// Always bind camera if we are either Monitoring OR UI is active
        if (_isMonitoring.value || _uiActive.value) {
            cameraManager.setLensPreference(lensModePref)
            cameraManager.bindCamera(
                lifecycleOwner = this,
                useFrontCamera = useFrontCameraPref,
                sensitivity = 15,
                enableMotionAnalysis = motionEnabledPref,
                onMotionDetected = { level ->
                    _motionLevel.value = level
                    if (_isMonitoring.value && motionEnabledPref && level > _motionThresholdPercent.value) {
                        Log.v("MonitoringService", "THRESHOLD EXCEEDED: $level (threshold: ${_motionThresholdPercent.value})")
                        serviceScope.launch {
                            handleEvent(SensorType.CAMERA_MOTION, "Motion detected (${intensityPercent(level.toFloat(), _motionThresholdPercent.value)}% of threshold)")
                        }
                    }
                }
            )
            cameraManager.setPreRollActive(shouldPreRoll())
        }

        if (_isMonitoring.value) {
            if (sensorsJob?.isActive == true) {
                Log.d("MonitoringService", "Sensors already running. Skipping re-initialization.")
                return
            }
            uiSensorsJob?.cancel()
            uiSensorsJob = null
            microphoneJob?.cancel()
            microphoneJob = null
            sensorsJob = serviceScope.launch {
                Log.v("MonitoringService", "Launching sensor flows...")
                
                if (accelerometerEnabledPref) {
                    val accelerometerFlow = accelerometerDriver.observeSamples()
                        .buffer()
                        .onEach { sample ->
                            applyAccelerometerSample(sample)
                            if (sample.triggered) {
                                Log.v("MonitoringService", "Motion event received")
                                if (_isMonitoring.value) {
                                    serviceScope.launch {
                                        handleEvent(
                                            SensorType.ACCELEROMETER,
                                            "Movement detected (${intensityPercent(sample.movementMagnitude, AccelerometerMotionTracker.DEFAULT_THRESHOLD_MPS2)}% of threshold)"
                                        )
                                    }
                                }
                            }
                        }
                    launch { accelerometerFlow.collect() }
                }

                if (lightEnabledPref) {
                    val lightFlow = lightSensorDriver.observeLightSamples { lightSensitivityPercent }
                        .buffer()
                        .onEach { sample ->
                            applyLightSample(sample)
                            if (sample.triggered) {
                                Log.v("MonitoringService", "Light event received")
                                if (_isMonitoring.value) {
                                    serviceScope.launch {
                                        handleEvent(SensorType.LIGHT, "Light change detected (${intensityPercent(sample.deltaLux, sample.thresholdLux)}% of threshold)")
                                    }
                                }
                            }
                        }
                    launch { lightFlow.collect() }
                } else {
                    _lightLevel.value = 0f
                }

                // Significant Motion Monitoring (Ultra-low power wakeups)
                if (accelerometerEnabledPref) {
                    launch {
                        significantMotionDriver.observeSignificantMotion().collect {
                            if (_isMonitoring.value) {
                                handleEvent(SensorType.ACCELEROMETER, "Phone moved (accelerometer)")
                            }
                        }
                    }
                }

                if (soundEnabledPref) {
                    startMicrophoneMonitoring()
                } else {
                    microphoneJob?.cancel()
                    microphoneJob = null
                    _audioLevel.value = 0f
                }
            }
        } else {
            sensorsJob?.cancel()
            sensorsJob = null
            microphoneJob?.cancel()
            microphoneJob = null
            _audioLevel.value = 0f
            if (_uiActive.value) {
                // If UI is active but NOT monitoring, only collect levels without creating events.
                if (uiSensorsJob?.isActive == true) return
                uiSensorsJob = serviceScope.launch {
                    if (lightEnabledPref) {
                        launch {
                            lightSensorDriver.observeLightSamples { lightSensitivityPercent }
                                .conflate()
                                .collect { sample -> applyLightSample(sample) }
                        }
                    } else {
                        _lightLevel.value = 0f
                    }
                    if (soundEnabledPref) {
                        launch {
                            microphoneDriver.observeNoise()
                                .conflate()
                                .collect { _audioLevel.value = it.toFloat() }
                        }
                    } else {
                        _audioLevel.value = 0f
                    }
                }
            }
        }
    }

    private fun applyAccelerometerSample(sample: AccelerometerSample) {
        val now = SystemClock.elapsedRealtime()
        val state = accelerometerMotionTracker.update(sample.movementMagnitude, now)
        if (state.thresholdReached != _accelerometerThresholdReached.value ||
            now - lastAccelerometerUiUpdate >= ACCELEROMETER_UI_UPDATE_MS
        ) {
            lastAccelerometerUiUpdate = now
            _accelerometerRatio.value = state.ratio
            _accelerometerThresholdReached.value = state.thresholdReached
        }
    }

    private fun resetAccelerometerState() {
        accelerometerMotionTracker.reset()
        lastAccelerometerUiUpdate = 0L
        _accelerometerRatio.value = 0f
        _accelerometerThresholdReached.value = false
    }

    private fun applyLightSample(sample: LightSample) {
        _lightLevel.value = sample.lux
        if (sample.triggered) {
            lightReferenceLux = sample.lux
            pendingLightDeltaLux = 0f
            pendingLightThresholdLux = SensorSensitivity.lightChangeThreshold(
                sample.lux,
                lightSensitivityPercent
            )
            _lightDeltaLux.value = sample.deltaLux
            _lightThresholdLux.value = sample.thresholdLux
            lightHoldJob?.cancel()
            lightHoldJob = serviceScope.launch {
                delay(LIGHT_THRESHOLD_HOLD_MS)
                _lightDeltaLux.value = pendingLightDeltaLux
                _lightThresholdLux.value = pendingLightThresholdLux
            }
        } else {
            lightReferenceLux = sample.referenceLux
            pendingLightDeltaLux = sample.deltaLux
            pendingLightThresholdLux = sample.thresholdLux
            if (lightHoldJob?.isActive != true) {
                _lightDeltaLux.value = sample.deltaLux
                _lightThresholdLux.value = sample.thresholdLux
            }
        }
    }

    private var fastBaseline = 0f
    private var slowBaseline = 0f

    private fun startMicrophoneMonitoring() {
        if (!soundEnabledPref) {
            microphoneJob?.cancel()
            microphoneJob = null
            _audioLevel.value = 0f
            return
        }
        microphoneJob?.cancel()
        
        microphoneJob = serviceScope.launch {
            microphoneDriver.observeNoise()
                .conflate()
                .collect { amplitude ->
                    val amp = amplitude.toFloat()
                    if (fastBaseline == 0f) {
                        fastBaseline = amp
                        slowBaseline = amp
                    }

                    // Dual EMA: Fast adapts in ~0.2s (sensitive), Slow adapts in ~1000s (stable noise floor)
                    fastBaseline = 0.5f * fastBaseline + 0.5f * amp
                    slowBaseline = 0.999f * slowBaseline + 0.001f * amp
                    _audioLevel.value = fastBaseline

                    val thresholdRms = SensorSensitivity.audioThresholdRms(slowBaseline, microphoneSensitivityPercent)
                    _audioThresholdRms.value = thresholdRms
                    val spike = fastBaseline - slowBaseline

                    // Trigger when the smoothed level crosses the noise-floor + sensitivity margin threshold.
                    if (_isMonitoring.value && fastBaseline > thresholdRms && isRecordingAudio.compareAndSet(false, true)) {
                        Log.i("MonitoringService", "AUDIO TRIGGER (SPIKE): $spike (Threshold: $thresholdRms, Fast: $fastBaseline, Slow: $slowBaseline)")
                        synchronized(recordingEventIdsLock) { recordingEventIds.clear() }
                        serviceScope.launch {
                            val eventId = handleEvent(SensorType.MICROPHONE, "Sound detected (${intensityPercent(fastBaseline, thresholdRms)}% of threshold)")
                            if (eventId > 0 && shouldRecordAudioForEvent(SensorType.MICROPHONE)) {
                                synchronized(recordingEventIdsLock) { recordingEventIds.add(eventId) }
                                startAudioRecording(eventId)
                            } else {
                                delay(microphoneEventGuardMs)
                                synchronized(recordingEventIdsLock) { recordingEventIds.clear() }
                                isRecordingAudio.set(false)
                            }
                        }
                    } else if (fastBaseline > (thresholdRms * 0.5f)) {
                        // Log near-misses to help user calibrate
                        Log.v("MonitoringService", "Near-miss spike: $spike (Threshold: $thresholdRms)")
                    }
                }
        }
    }

    private fun startAudioRecording(eventId: Long = -1) {
        // isRecordingAudio is already set to true in the trigger block
        
        val captureDuration = audioClipDurationSecondsPref * 1000L

        serviceScope.launch {
            var audioFile: File? = null
            try {
                // STOP microphone monitoring to release the AudioRecord instance
                Log.d("MonitoringService", "Stopping microphone monitoring to allow recording...")
                _soundPausedReason.value = "audio"
                _audioLevel.value = 0f
                microphoneJob?.cancel()
                microphoneJob = null
                uiSensorsJob?.cancel()
                uiSensorsJob = null
                // Wait a bit for the driver to close the AudioRecord
                delay(400)

                Log.d("MonitoringService", "Capturing ${captureDuration/1000}s audio clip of the event...")
                audioFile = audioRecorder.startRecording()
                if (audioFile == null) {
                    Log.e("MonitoringService", "Failed to start AudioRecorder")
                    return@launch
                }

                val recordingEndsAt = System.currentTimeMillis() + captureDuration
                while (isActive && System.currentTimeMillis() < recordingEndsAt) {
                    _audioLevel.value = audioRecorder.getMaxAmplitude().toFloat()
                    delay(200)
                }
            } catch (e: Exception) {
                Log.e("MonitoringService", "Audio recording failed", e)
            } finally {
                // stopRecording MUST be called to finalize the file and release MediaRecorder
                val uri = audioRecorder.stopRecording()
                val recordedEventIds = synchronized(recordingEventIdsLock) {
                    if (recordingEventIds.isEmpty() && eventId > 0) {
                        recordingEventIds.add(eventId)
                    }
                    recordingEventIds.toList().also { recordingEventIds.clear() }
                }

                // RESUME monitoring ASAP
                isRecordingAudio.set(false)
                _soundPausedReason.value = null
                Log.d("MonitoringService", "Resetting audio recording flag and restarting monitoring.")
                startMicrophoneMonitoring()

                // Process the captured file and alerts OUTSIDE the monitoring pause
                if (uri != null && audioFile != null && recordedEventIds.isNotEmpty()) {
                    Log.i("MonitoringService", "AUDIO CLIP CAPTURED: $uri. Attaching to events $recordedEventIds in background...")
                    serviceScope.launch {
                        // Clean up temp file first - the attach will copy it to captures dir
                        val tempFile = audioFile
                        attachAudioToEventUseCase.executeForEvents(recordedEventIds, tempFile, System.currentTimeMillis())
                        // Delete temp file after attach (success or failure - it's copied to permanent storage)
                        try {
                            tempFile.delete()
                            Log.d("MonitoringService", "Temp audio file deleted: ${tempFile.absolutePath}")
                        } catch (e: Exception) {
                            Log.w("MonitoringService", "Failed to delete temp audio file", e)
                        }
                        enforceStorageLimit()
                        if (alertTargetRepository.activeTarget != AlertTarget.NONE) {
                            recordedEventIds.forEach { mediaUploadRepository.enqueueUpload(it) }
                        }
                    }
                }
            }
        }
    }

    private fun intensityPercent(level: Float, threshold: Float): Int {
        if (threshold <= 0f) return 0
        return ((level / threshold) * 100f).roundToInt().coerceAtLeast(1)
    }

    private suspend fun handleEvent(
        type: SensorType,
        description: String,
        bypassCooldown: Boolean = false
    ): Long {
        println("Neruppu: handleEvent type=$type")
        val eventElapsedMs = SystemClock.elapsedRealtime()
        val now = System.currentTimeMillis()

        // Global cooldown across all sensors; suppressed detections create no event, media or alert.
        // Battery, heartbeat, Wi-Fi, charger and start/stop alerts are still delivered during a cooldown.
        if (!bypassCooldown) {
            if (!alertCooldownGate.tryAcquire(now, cooldownSecondsPref * 1000L)) {
                Log.d("MonitoringService", "Event suppressed by global cooldown: $type")
                return -1
            }
            _cooldownSource.value = type
            updateCooldownRemaining()
        }
        if (flashOnAlertPref) {
            triggerFlashOnAlert()
        }

        Log.i("MonitoringService", ">>> TRIGGERING EVENT: $type - $description")
        
        // 1. Capture photo bytes if possible
        val shouldCapturePhoto = PhotoCapturePolicy.shouldCapture(
            type,
            savePhotosPref,
            photoCaptureScopePref
        )
        val imageBytes: ByteArray? = if (shouldCapturePhoto) {
            try {
                Log.d("MonitoringService", "Attempting to capture photo for event...")
                val uri = cameraManager.capturePhoto()
                try {
                    withContext(Dispatchers.IO) {
                        uri?.let { contentResolver.openInputStream(it)?.use { stream -> stream.readBytes() } }
                    }
                } finally {
                    uri?.path?.let { path ->
                        runCatching { File(path).delete() }
                    }
                }
            } catch (e: Exception) {
                Log.e("MonitoringService", "CRITICAL FAILURE: Photo capture threw exception", e)
                null
            }
        } else null

        // 2. Prepare SensorEvent for Use Case
        val uploadStatus = if (alertTargetRepository.activeTarget == AlertTarget.NONE) {
            UploadStatus.LOCAL_ONLY
        } else {
            UploadStatus.PENDING
        }
        val sensorEvent = SensorEvent(
            sensorType = type,
            description = description,
            timestamp = now,
            imageBytes = imageBytes,
            uploadStatus = uploadStatus
        )

        // 3. Orchestrate via Use Case (saves locally + logs in DB + sends Matrix alert)
        println("Neruppu: Calling HandleSensorEventUseCase for $type")
        Log.d("MonitoringService", "Calling HandleSensorEventUseCase for $type")
        val result = handleSensorEventUseCase.execute(sensorEvent)
        println("Neruppu: UseCase result=$result")
        val id = result.getOrDefault(-1L)
        
        if (result.isFailure) {
            Log.e("MonitoringService", "UseCase failed", result.exceptionOrNull())
        }

        if (localNotificationsEnabledPref) {
            // Schedule deferred notification via WorkManager (Best Practice)
            val workData = Data.Builder()
                .putString("event_type", type.name)
                .putString("description", description)
                .build()

            val notificationWork = OneTimeWorkRequestBuilder<EventNotificationWorker>()
                .setInputData(workData)
                .build()

            WorkManager.getInstance(this).enqueueUniqueWork(
                "security_notification",
                androidx.work.ExistingWorkPolicy.REPLACE,
                notificationWork
            )
        }

        if (id > 0 && VideoCapturePolicy.shouldCapture(type, saveVideosPref, videoCaptureScopePref)) {
            captureVideoForEvent(id, eventElapsedMs)
        }

        if (id > 0) {
            enforceStorageLimit()
        }

        if (id > 0 && VideoCapturePolicy.shouldCapture(type, saveVideosPref, videoCaptureScopePref)) {
            captureVideoForEvent(id)
        }

        if (id > 0 && type != SensorType.MICROPHONE && alertTargetRepository.activeTarget != AlertTarget.NONE) {
            serviceScope.launch {
                try {
                    mediaUploadRepository.enqueueUpload(id)
                } catch (e: Exception) {
                    Log.w("MonitoringService", "Failed to enqueue media upload for event $id", e)
                }
            }
        }

        if (id > 0 && type != SensorType.MICROPHONE && shouldRecordAudioForEvent(type)) {
            if (isRecordingAudio.compareAndSet(false, true)) {
                synchronized(recordingEventIdsLock) {
                    recordingEventIds.clear()
                    recordingEventIds.add(id)
                }
                startAudioRecording(id)
            } else {
                synchronized(recordingEventIdsLock) {
                    if (recordingEventIds.none { it == id }) recordingEventIds.add(id)
                }
                Log.d("MonitoringService", "Audio recording active; adding $type event $id to the current clip")
            }
        }

        Log.i("MonitoringService", "EVENT PROCESSED: $type (Local ID: $id)")
        return id
    }

    private fun triggerFlashOnAlert() {
        flashAlertJob?.cancel()
        flashAlertJob = serviceScope.launch {
            try {
                repeat(3) { index ->
                    if (!flashOnAlertPref) return@launch
                    cameraManager.setTorch(true)
                    delay(150)
                    cameraManager.setTorch(false)
                    if (index < 2) delay(150)
                }
            } finally {
                cameraManager.setTorch(false)
            }
        }
    }

    private suspend fun captureVideoForEvent(
        eventId: Long,
        eventElapsedMs: Long = SystemClock.elapsedRealtime()
    ) {
        val durationMs = VideoDuration.durationMs(videoDurationSecondsPref)
        val usePreRoll = preRollEnabledPref && saveVideosPref
        if (usePreRoll) {
            Log.d(
                "MonitoringService",
                "Capturing 2s pre-roll + ${durationMs / 1000}s clip for event $eventId"
            )
        } else {
            Log.d(
                "MonitoringService",
                "Recording ${durationMs / 1000}s video clip for event $eventId"
            )
            // Release AudioRecord before MediaRecorder starts capturing audio for the clip.
            _soundPausedReason.value = "video"
            _audioLevel.value = 0f
            microphoneJob?.cancel()
            microphoneJob = null
        }
        try {
            delay(400)
            val videoFile = if (usePreRoll) {
                cameraManager.capturePreRollClip(
                    eventElapsedMs,
                    CameraManager.PRE_ROLL_MS,
                    durationMs
                )
            } else {
                cameraManager.recordVideo(durationMs)
            }
            if (videoFile != null) {
                sensorRepository.updateEventVideo(eventId, videoFile.absolutePath)
                Log.i("MonitoringService", "VIDEO CLIP CAPTURED: ${videoFile.absolutePath}")
            } else {
                Log.w("MonitoringService", "Video capture failed or unavailable for event $eventId")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("MonitoringService", "Video capture failed for event $eventId", e)
        } finally {
            if (!usePreRoll) {
                _soundPausedReason.value = null
                if (_isMonitoring.value) startMicrophoneMonitoring()
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Monitoring Service",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification() {
        val notification = createNotification()
        if (_isMonitoring.value) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                           ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                startForeground(NOTIFICATION_ID, notification, type)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            // Still show a simple notification if UI is active? 
            // Or just remove it. Let's remove it for now when not monitoring.
        }
    }

    private fun createNotification(): Notification {
        val stopProtected = deletePasswordRepository.hasPassword() && authProtectionRepository.protectStopping
        val stopPendingIntent = if (stopProtected) {
            val intent = Intent(this, org.havenapp.neruppu.MainActivity::class.java).apply {
                action = ACTION_STOP_GUARDING_AUTH
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            val stopIntent = Intent(this, MonitoringService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)
        }

        val contentText = if (_isMonitoring.value) {
            "System is active and monitoring sensors"
        } else {
            "System is idle. Tap START to begin monitoring."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Neruppu Security")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_stat_security)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Service", stopPendingIntent)
            .build()
    }

    override fun onDestroy() {
        Log.d("MonitoringService", "onDestroy [PID: ${Process.myPid()}]")
        super.onDestroy()
        getSharedPreferences("neruppu_prefs", MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefsListener)
        stopWakeLockIfNeeded()
        heartbeatJob?.cancel()
        keepAliveJob?.cancel()
        sensorsJob?.cancel()
        uiSensorsJob?.cancel()
        microphoneJob?.cancel()
        isRecordingAudio.set(false)
        flashAlertJob?.cancel()
        releaseExtraSensorListeners()
        cameraManager.setTorch(false)
        stopCooldownTicker()
        serviceScope.cancel()
        cameraManager.release()
    }

    companion object {
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "monitoring_channel"
        const val ACTION_STOP_SERVICE = "org.havenapp.neruppu.STOP_SERVICE"
        private const val COOLDOWN_MIN_SECONDS = 3
        private const val COOLDOWN_MAX_SECONDS = 120
        private const val BATTERY_CHECK_INTERVAL_MS = 60_000L
        private const val ACCELEROMETER_UI_UPDATE_MS = 100L
        private const val LIGHT_THRESHOLD_HOLD_MS = 1_000L
        const val ACTION_STOP_GUARDING_AUTH = "org.havenapp.neruppu.STOP_GUARDING_AUTH"
    }
}
