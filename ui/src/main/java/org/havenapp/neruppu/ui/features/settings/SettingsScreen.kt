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

package org.havenapp.neruppu.ui.features.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.camera.core.Preview as CameraPreview
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import org.havenapp.neruppu.domain.model.AlertTarget
import org.havenapp.neruppu.domain.util.AudioCaptureScope
import org.havenapp.neruppu.domain.util.AudioDuration
import org.havenapp.neruppu.ui.components.CameraPreviewBox
import org.havenapp.neruppu.domain.model.CameraLensOption
import org.havenapp.neruppu.domain.model.SensorCapabilities
import org.havenapp.neruppu.domain.util.HeartbeatInterval
import org.havenapp.neruppu.domain.util.PhotoCaptureScope
import org.havenapp.neruppu.domain.util.MediaStorageLimit
import org.havenapp.neruppu.domain.util.VideoCaptureScope
import org.havenapp.neruppu.domain.util.VideoDuration
import org.havenapp.neruppu.domain.util.SensorSensitivity
import org.havenapp.neruppu.domain.util.SmsPhoneNumber
import org.havenapp.neruppu.ui.security.BiometricAuth
import org.havenapp.neruppu.domain.util.NtfyConfig
import org.havenapp.neruppu.ui.components.ScreenHeader
import org.havenapp.neruppu.ui.components.SensorCard
import kotlin.math.roundToInt
import java.util.Locale
import org.havenapp.neruppu.core.ui.theme.*

private const val AUTH_SETTINGS_UNLOCK_TIMEOUT_MS = 60_000L

@Composable
fun SettingsScreen(
    motionEnabled: Boolean,
    onMotionToggle: (Boolean) -> Unit,
    soundEnabled: Boolean,
    onSoundToggle: (Boolean) -> Unit,
    lightEnabled: Boolean,
    onLightToggle: (Boolean) -> Unit,
    accelerometerEnabled: Boolean = true,
    onAccelerometerToggle: (Boolean) -> Unit = {},
    cameraSensitivityPercent: Int,
    onCameraSensitivityChange: (Int) -> Unit,
    microphoneSensitivityPercent: Int,
    onMicrophoneSensitivityChange: (Int) -> Unit,
    localNotifications: Boolean,
    onLocalNotificationsToggle: (Boolean) -> Unit,
    lightSensitivityPercent: Int = SensorSensitivity.DEFAULT_SENSITIVITY_PERCENT,
    onLightSensitivityChange: (Int) -> Unit = {},
    savePhotos: Boolean,
    onSavePhotosToggle: (Boolean) -> Unit,
    saveAudioEnabled: Boolean = true,
    onSaveAudioToggle: (Boolean) -> Unit = {},
    audioCaptureScope: String = AudioCaptureScope.SOUND_ONLY,
    onAudioCaptureScopeChange: (String) -> Unit = {},
    audioClipDurationSeconds: Int = AudioDuration.DEFAULT_SECONDS,
    onAudioClipDurationChange: (Int) -> Unit = {},
    photoCaptureScope: String = PhotoCaptureScope.MOTION_ONLY,
    onPhotoCaptureScopeChange: (String) -> Unit = {},
    cameraLensOptions: List<CameraLensOption> = emptyList(),
    cameraLensMode: String = CameraLensOption.MODE_AUTO,
    onCameraLensModeChange: (String) -> Unit = {},
    saveVideos: Boolean = true,
    onSaveVideosToggle: (Boolean) -> Unit = {},
    videoCaptureScope: String = VideoCaptureScope.MOTION_ONLY,
    onVideoCaptureScopeChange: (String) -> Unit = {},
    videoDurationSeconds: Int = VideoDuration.DEFAULT_SECONDS,
    onVideoDurationChange: (Int) -> Unit = {},
    preRollEnabled: Boolean = false,
    onPreRollToggle: (Boolean) -> Unit = {},
    flashOnAlert: Boolean = false,
    onFlashOnAlertToggle: (Boolean) -> Unit = {},
    wifiEnabled: Boolean = true,
    onWifiToggle: (Boolean) -> Unit = {},
    chargerEnabled: Boolean = true,
    onChargerToggle: (Boolean) -> Unit = {},
    lowBatteryEnabled: Boolean = true,
    onLowBatteryToggle: (Boolean) -> Unit = {},
    heartbeatEnabled: Boolean = false,
    onHeartbeatToggle: (Boolean) -> Unit = {},
    heartbeatIntervalMinutes: Int = HeartbeatInterval.DEFAULT_MINUTES,
    onHeartbeatIntervalChange: (Int) -> Unit = {},
    monitoringEventsEnabled: Boolean = true,
    onMonitoringEventsToggle: (Boolean) -> Unit = {},
    alertCooldownSeconds: Int = 30,
    onAlertCooldownChange: (Int) -> Unit = {},
    capabilities: SensorCapabilities = SensorCapabilities(),
    calibrationAvailable: Boolean = false,
    calibrationActive: Boolean = false,
    onCalibrationToggle: (Boolean) -> Unit = {},
    isMonitoring: Boolean = false,
    motionLevel: Double = 0.0,
    audioLevel: Float = 0f,
    motionThresholdPercent: Float = 15f,
    audioThresholdRms: Float = 200f,
    lightLevel: Float = 0f,
    lightDeltaLux: Float = 0f,
    lightThresholdLux: Float = SensorSensitivity.MIN_LIGHT_CHANGE_LUX,
    autoDeleteEnabled: Boolean = MediaStorageLimit.DEFAULT_AUTO_DELETE,
    onAutoDeleteToggle: (Boolean) -> Unit = {},
    storageLimitMb: Int = MediaStorageLimit.DEFAULT_MB,
    onStorageLimitChange: (Int) -> Unit = {},
    storageUsedBytes: Long = 0L,
    cameraPreviewActive: Boolean = false,
    onCameraPreviewToggle: () -> Unit = {},
    onCameraPreviewProviderChanged: (CameraPreview.SurfaceProvider?) -> Unit = {},
    telegramViewModel: TelegramSettingsViewModel = hiltViewModel(),
    matrixViewModel: MatrixSettingsViewModel = hiltViewModel(),
    ntfyViewModel: NtfySettingsViewModel = hiltViewModel(),
    smsViewModel: SmsSettingsViewModel = hiltViewModel(),
    integrationsViewModel: IntegrationsViewModel = hiltViewModel(),
    deletePasswordViewModel: DeletePasswordSettingsViewModel = hiltViewModel()
) {

    val telegramUiState by telegramViewModel.uiState.collectAsState()
    val matrixUiState by matrixViewModel.uiState.collectAsState()
    val ntfyUiState by ntfyViewModel.uiState.collectAsState()
    val smsUiState by smsViewModel.uiState.collectAsState()
    val activeTarget by integrationsViewModel.activeTarget.collectAsState()
    val deletePasswordUiState by deletePasswordViewModel.uiState.collectAsState()
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    val hasTelephony = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    var showTelegramConfig by remember { mutableStateOf(false) }
    var showMatrixConfig by remember { mutableStateOf(false) }
    var showNtfyConfig by remember { mutableStateOf(false) }
    var showSmsConfig by remember { mutableStateOf(false) }
    var pendingSmsAction by remember { mutableStateOf<String?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingSmsAction
        pendingSmsAction = null
        if (!granted) {
            smsViewModel.onPermissionDenied()
            showSmsConfig = true
        } else if (action == "activate") {
            smsViewModel.availabilityError()?.let { reason ->
                smsViewModel.showAvailabilityError(reason)
                showSmsConfig = true
            } ?: integrationsViewModel.setIntegrationActive(AlertTarget.SMS, true)
        } else if (action == "test") {
            smsViewModel.testConnection()
        }
    }

    val smsActions = object : IntegrationConfigActions {
        override fun saveConfig(): Boolean = smsViewModel.saveConfig()

        override fun testConnection() {
            smsViewModel.availabilityError()?.let { reason ->
                smsViewModel.showAvailabilityError(reason)
                return
            }
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                smsViewModel.testConnection()
            } else {
                pendingSmsAction = "test"
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        }

        override fun sendMockMessage() = smsViewModel.sendMockMessage()
    }
    var showSetupPasswordDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showRemovePasswordDialog by remember { mutableStateOf(false) }
    var showLensDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(cameraPreviewActive) {
        if (cameraPreviewActive) {
            delay(150)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val availableLenses = cameraLensOptions.ifEmpty {
        listOf(CameraLensOption(CameraLensOption.MODE_AUTO, "Rear — Auto (widest available)"))
    }
    val currentLensLabel = availableLenses.firstOrNull { it.mode == cameraLensMode }?.label
        ?: availableLenses.first().label

    var setupNewPassword by remember { mutableStateOf("") }
    var setupConfirmPassword by remember { mutableStateOf("") }
    var changeCurrentPassword by remember { mutableStateOf("") }
    var changeNewPassword by remember { mutableStateOf("") }
    var changeConfirmPassword by remember { mutableStateOf("") }
    var removeCurrentPassword by remember { mutableStateOf("") }

    var authSectionExpanded by remember { mutableStateOf(false) }
    var authSectionUnlockedUntil by remember { mutableLongStateOf(0L) }
    var authLockRemainingSeconds by remember { mutableIntStateOf(0) }
    var showAuthCodeDialog by remember { mutableStateOf(false) }
    var authCode by remember { mutableStateOf("") }

    val lockAuthSection: () -> Unit = {
        authSectionExpanded = false
        authSectionUnlockedUntil = 0L
        authLockRemainingSeconds = 0
        showAuthCodeDialog = false
        authCode = ""
        showSetupPasswordDialog = false
        showChangePasswordDialog = false
        showRemovePasswordDialog = false
        setupNewPassword = ""
        setupConfirmPassword = ""
        changeCurrentPassword = ""
        changeNewPassword = ""
        changeConfirmPassword = ""
        removeCurrentPassword = ""
    }
    val unlockAuthSection: () -> Unit = {
        authSectionUnlockedUntil = System.currentTimeMillis() + AUTH_SETTINGS_UNLOCK_TIMEOUT_MS
        authSectionExpanded = true
        showAuthCodeDialog = false
        authCode = ""
    }
    val isAuthUnlocked: () -> Boolean = {
        System.currentTimeMillis() < authSectionUnlockedUntil
    }
    val requestAuthSectionAccess: () -> Unit = {
        if (!deletePasswordUiState.hasPassword) {
            authSectionExpanded = true
        } else {
            val activity = context as? FragmentActivity
            if (activity != null && BiometricAuth.isAvailable(context)) {
                BiometricAuth.authenticate(
                    activity = activity,
                    title = "Verify to change authentication",
                    subtitle = "Confirm your fingerprint to change protected settings"
                ) { result ->
                    when (result) {
                        BiometricAuth.Result.Authenticated -> unlockAuthSection()
                        BiometricAuth.Result.UseCode -> {
                            authCode = ""
                            showAuthCodeDialog = true
                        }
                        BiometricAuth.Result.Cancelled -> Unit
                    }
                }
            } else {
                authCode = ""
                showAuthCodeDialog = true
            }
        }
    }

    LaunchedEffect(authSectionExpanded, authSectionUnlockedUntil) {
        if (authSectionExpanded && authSectionUnlockedUntil > 0L) {
            while (true) {
                val remaining = authSectionUnlockedUntil - System.currentTimeMillis()
                if (remaining <= 0L) {
                    lockAuthSection()
                    break
                }
                authLockRemainingSeconds = ((remaining + 999L) / 1000L).toInt()
                delay(500)
            }
        } else {
            authLockRemainingSeconds = 0
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && authSectionExpanded) {
                lockAuthSection()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(deletePasswordUiState.successMessage, deletePasswordUiState.errorMessage) {
        val message = deletePasswordUiState.successMessage ?: deletePasswordUiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short
        )
        deletePasswordViewModel.clearMessages()
    }

    val telegramFields = listOf(
        IntegrationField(
            label = "Bot Token",
            placeholder = "123456:ABC-DEF...",
            value = telegramUiState.botToken,
            onValueChange = telegramViewModel::onTokenChange,
            isPassword = true
        ),
        IntegrationField(
            label = "Chat ID",
            placeholder = "123456789",
            value = telegramUiState.chatId,
            onValueChange = telegramViewModel::onChatIdChange
        )
    )

    val matrixFields = buildList {
        add(
            IntegrationField(
                label = "Server URL",
                placeholder = "https://matrix.org",
                value = matrixUiState.homeserverUrl,
                onValueChange = matrixViewModel::onHomeserverChange,
                clearOnFocus = matrixUiState.homeserverUrl == "https://matrix.org"
            )
        )
        if (matrixUiState.useTokenMode) {
            add(
                IntegrationField(
                    label = "Access Token",
                    placeholder = "syt_...",
                    value = matrixUiState.accessToken,
                    onValueChange = matrixViewModel::onTokenChange,
                    isPassword = true
                )
            )
        } else if (matrixUiState.userId == null) {
            add(
                IntegrationField(
                    label = "Username",
                    placeholder = "@neruppu-bot:matrix.org",
                    value = matrixUiState.username,
                    onValueChange = matrixViewModel::onUsernameChange
                )
            )
            add(
                IntegrationField(
                    label = "Password",
                    placeholder = "Matrix password",
                    value = matrixUiState.password,
                    onValueChange = matrixViewModel::onPasswordChange,
                    isPassword = true
                )
            )
        }
        add(
            IntegrationField(
                label = "Room ID",
                placeholder = "!abc123:matrix.org",
                value = matrixUiState.roomId,
                onValueChange = matrixViewModel::onRoomIdChange,
                helperText = if (matrixUiState.useTokenMode) {
                    "Paste the room ID, or use the room list after connecting."
                } else {
                    "Filled automatically when you choose or create a room below, or you can paste it manually."
                }
            )
        )
    }

    val ntfyFields = listOf(
        IntegrationField(
            label = "Server URL",
            placeholder = "https://ntfy.sh",
            value = ntfyUiState.serverUrl,
            onValueChange = ntfyViewModel::onServerUrlChange
        ),
        IntegrationField(
            label = "Access token (optional)",
            placeholder = "tk_...",
            value = ntfyUiState.accessToken,
            onValueChange = ntfyViewModel::onTokenChange,
            isPassword = true,
            helperText = NtfyConfig.TOKEN_HELP
        ),
        IntegrationField(
            label = "Topic",
            placeholder = "my-topic",
            value = ntfyUiState.topic,
            onValueChange = ntfyViewModel::onTopicChange
        )
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Neruppu.colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScreenHeader(title = "Settings")

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            ) {
                SectionTitle("Sensors")
                SettingsList {
                    if (capabilities.hasCamera) {
                        SettingRow(
                            icon = Icons.Default.CameraAlt,
                            label = "Motion detection",
                            subLabel = "Detects movement in camera view",
                            checked = motionEnabled,
                            onCheckedChange = onMotionToggle
                        )
                    }
                    if (capabilities.hasMicrophone) {
                        SettingRow(
                            icon = Icons.Default.Mic,
                            label = "Acoustic monitor",
                            subLabel = "Mic level tracking",
                            checked = soundEnabled,
                            onCheckedChange = onSoundToggle
                        )
                    }
                    if (capabilities.hasLight) {
                        SettingRow(
                            icon = Icons.Default.WbSunny,
                            label = "Luminosity",
                            subLabel = "Ambient light sensor",
                            checked = lightEnabled,
                            onCheckedChange = onLightToggle
                        )
                    }
                }

                val showCameraSensitivity = capabilities.hasCamera && motionEnabled
                val showMicrophoneSensitivity = capabilities.hasMicrophone && soundEnabled
                val showLightSensitivity = capabilities.hasLight && lightEnabled
                if (showCameraSensitivity || showMicrophoneSensitivity || showLightSensitivity) {
                    SectionTitle("Sensitivity")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        if (showCameraSensitivity) {
                            SliderWrap(
                                label = "Camera: higher = more sensitive",
                                value = cameraSensitivityPercent / 100f,
                                onValueChange = { onCameraSensitivityChange((it * 100).roundToInt().coerceIn(0, 100)) },
                                displayValue = "$cameraSensitivityPercent %",
                                color = Neruppu.colors.orange
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SensitivityPresets(
                                currentPercent = cameraSensitivityPercent,
                                onValueChange = onCameraSensitivityChange
                            )
                        }
                        if (showCameraSensitivity && showMicrophoneSensitivity) {
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                        if (showMicrophoneSensitivity) {
                            SliderWrap(
                                label = "Microphone: higher = more sensitive",
                                value = microphoneSensitivityPercent / 100f,
                                onValueChange = { onMicrophoneSensitivityChange((it * 100).roundToInt().coerceIn(0, 100)) },
                                displayValue = "$microphoneSensitivityPercent %",
                                color = Neruppu.colors.blue
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SensitivityPresets(
                                currentPercent = microphoneSensitivityPercent,
                                onValueChange = onMicrophoneSensitivityChange
                            )
                        }
                        if (showLightSensitivity) {
                            if (showCameraSensitivity || showMicrophoneSensitivity) {
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            SliderWrap(
                                label = "Light: higher = more sensitive",
                                value = lightSensitivityPercent / 100f,
                                onValueChange = { onLightSensitivityChange((it * 100).roundToInt().coerceIn(0, 100)) },
                                displayValue = "$lightSensitivityPercent %",
                                color = Neruppu.colors.amber
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SensitivityPresets(
                                currentPercent = lightSensitivityPercent,
                                onValueChange = onLightSensitivityChange
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { onCalibrationToggle(!calibrationActive) },
                            enabled = calibrationAvailable,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (calibrationAvailable) Neruppu.colors.orange else Neruppu.colors.border
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.orange)
                        ) {
                            Icon(
                                imageVector = if (calibrationActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (calibrationActive) "Stop test" else "Test sensitivity",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (calibrationActive) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val calibrationCards = buildList {
                                if (capabilities.hasCamera && motionEnabled) {
                                    val ratio = if (motionThresholdPercent > 0f) {
                                        motionLevel.toFloat() / motionThresholdPercent
                                    } else 0f
                                    add(
                                        CalibrationCardData(
                                            icon = Icons.Default.CameraAlt,
                                            name = "Motion",
                                            value = calibrationThresholdText(ratio),
                                            progress = (ratio / 2f).coerceIn(0f, 1f),
                                            color = Neruppu.colors.orange
                                        )
                                    )
                                }
                                if (capabilities.hasMicrophone && soundEnabled) {
                                    val ratio = if (audioThresholdRms > 0f) {
                                        audioLevel / audioThresholdRms
                                    } else 0f
                                    add(
                                        CalibrationCardData(
                                            icon = Icons.Default.Mic,
                                            name = "Sound",
                                            value = calibrationThresholdText(ratio),
                                            progress = (ratio / 2f).coerceIn(0f, 1f),
                                            color = Neruppu.colors.blue
                                        )
                                    )
                                }
                                if (capabilities.hasLight && lightEnabled) {
                                    val ratio = if (lightThresholdLux > 0f) {
                                        lightDeltaLux / lightThresholdLux
                                    } else 0f
                                    add(
                                        CalibrationCardData(
                                            icon = Icons.Default.WbSunny,
                                            name = "Luminosity",
                                            value = when {
                                                ratio >= 1f -> "Threshold reached"
                                                ratio <= 0.01f -> "Stable"
                                                else -> "${(ratio * 100f).roundToInt()}% of threshold"
                                            },
                                            progress = (ratio / 2f).coerceIn(0f, 1f),
                                            color = Neruppu.colors.amber
                                        )
                                    )
                                }
                            }
                            if (calibrationCards.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    calibrationCards.chunked(2).forEach { rowCards ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowCards.forEach { card ->
                                                SensorCard(
                                                    icon = card.icon,
                                                    name = card.name,
                                                    value = card.value,
                                                    progress = card.progress,
                                                    color = card.color,
                                                    thresholdFraction = 0.5f,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (rowCards.size == 1 && calibrationCards.size > 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                            if (capabilities.hasLight && lightEnabled) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Current light: ${lightLevel.roundToInt()} lx",
                                    color = Neruppu.colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Triggers after a ${lightThresholdLux.roundToInt()} lx change",
                                    color = Neruppu.colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                SectionTitle("Notifications")
                SettingsList {
                    SettingRow(
                        icon = Icons.Default.Notifications,
                        label = "Local notifications",
                        subLabel = if (localNotifications) "Notify this phone for every event" else "Local notifications off",
                        checked = localNotifications,
                        onCheckedChange = onLocalNotificationsToggle
                    )
                    SettingRow(
                        icon = Icons.Default.Photo,
                        label = "Save photos",
                        subLabel = when {
                            !savePhotos -> "Save photos off"
                            photoCaptureScope == PhotoCaptureScope.ALL_EVENTS -> "All sensor events"
                            else -> "Motion detection only"
                        },
                        checked = savePhotos,
                        onCheckedChange = onSavePhotosToggle
                    )
                if (savePhotos) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Save photos for",
                            color = Neruppu.colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Choose which events include a captured photo",
                            color = Neruppu.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                PhotoCaptureScope.MOTION_ONLY to "Motion detection only",
                                PhotoCaptureScope.ALL_EVENTS to "All sensor events"
                            ).forEach { (value, label) ->
                                val selected = photoCaptureScope == value
                                Surface(
                                    onClick = { onPhotoCaptureScopeChange(value) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                    border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                    SettingRow(
                        icon = Icons.Default.Mic,
                        label = "Save audio",
                        subLabel = when {
                            !saveAudioEnabled -> "Save audio off"
                            audioCaptureScope == AudioCaptureScope.ALL_EVENTS ->
                                "${AudioDuration.label(audioClipDurationSeconds)} clip · all sensor events"
                            else -> "${AudioDuration.label(audioClipDurationSeconds)} clip · sound events only"
                        },
                        checked = saveAudioEnabled,
                        onCheckedChange = onSaveAudioToggle
                    )
                    if (saveAudioEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                                .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Save audio for",
                                color = Neruppu.colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Choose which events record an audio clip",
                                color = Neruppu.colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    AudioCaptureScope.SOUND_ONLY to "Sound events only",
                                    AudioCaptureScope.ALL_EVENTS to "All sensor events"
                                ).forEach { (value, label) ->
                                    val selected = audioCaptureScope == value
                                    Surface(
                                        onClick = { onAudioCaptureScopeChange(value) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                            style = MaterialTheme.typography.labelMedium,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Audio clip length",
                                    color = Neruppu.colors.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Estimated size: ${AudioDuration.estimatedSizeLabel(audioClipDurationSeconds)}",
                                    color = Neruppu.colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioDuration.PRESETS_SECONDS.forEach { seconds ->
                                    val selected = audioClipDurationSeconds == seconds
                                    Surface(
                                        onClick = { onAudioClipDurationChange(seconds) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = AudioDuration.label(seconds),
                                            color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingRow(
                        icon = Icons.Default.Videocam,
                        label = "Save videos",
                        subLabel = when {
                            !saveVideos -> "Save videos off"
                            preRollEnabled -> "${VideoDuration.label(videoDurationSeconds)} video clip · ${if (videoCaptureScope == VideoCaptureScope.ALL_SENSOR_EVENTS) "all sensor events" else "motion detection only"} · pre-record adds 2 s before"
                            videoCaptureScope == VideoCaptureScope.ALL_SENSOR_EVENTS ->
                                "${VideoDuration.label(videoDurationSeconds)} video clip · all sensor events"
                            else -> "${VideoDuration.label(videoDurationSeconds)} video clip · motion detection only"
                        },
                        checked = saveVideos,
                        onCheckedChange = onSaveVideosToggle
                    )
                }

                if (saveVideos) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Save videos for",
                            color = Neruppu.colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Choose which events record a video clip",
                            color = Neruppu.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                VideoCaptureScope.MOTION_ONLY to "Motion detection only",
                                VideoCaptureScope.ALL_SENSOR_EVENTS to "All sensor events"
                            ).forEach { (value, label) ->
                                val selected = videoCaptureScope == value
                                Surface(
                                    onClick = { onVideoCaptureScopeChange(value) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                    border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Video clip length",
                                color = Neruppu.colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Estimated size: ${VideoDuration.estimatedSizeLabel(videoDurationSeconds)}",
                                color = Neruppu.colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoDuration.PRESETS_SECONDS.forEach { seconds ->
                                val selected = videoDurationSeconds == seconds
                                Surface(
                                    onClick = { onVideoDurationChange(seconds) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                    border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = VideoDuration.label(seconds),
                                        color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                        .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Alert cooldown",
                        color = Neruppu.colors.textPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${cooldownLabel(alertCooldownSeconds)} between alerts, all sensors combined",
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3 to "3 s", 15 to "15 s", 30 to "30 s", 60 to "1 min", 120 to "2 min").forEach { (value, label) ->
                            val selected = alertCooldownSeconds == value
                            Surface(
                                onClick = { onAlertCooldownChange(value) },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                SectionTitle("Security")
                AuthenticationSection(
                    hasCode = deletePasswordUiState.hasPassword,
                    protectClearing = deletePasswordUiState.protectClearing,
                    protectStopping = deletePasswordUiState.protectStopping,
                    protectEvents = deletePasswordUiState.protectEvents,
                    expanded = authSectionExpanded,
                    unlockedSecondsRemaining = authLockRemainingSeconds,
                    onToggleExpanded = {
                        if (authSectionExpanded) lockAuthSection() else requestAuthSectionAccess()
                    },
                    onSetCode = { showSetupPasswordDialog = true },
                    onChangeCode = {
                        if (isAuthUnlocked()) showChangePasswordDialog = true else lockAuthSection()
                    },
                    onRemoveCode = {
                        if (isAuthUnlocked()) showRemovePasswordDialog = true else lockAuthSection()
                    },
                    onProtectClearingChange = { enabled ->
                        if (isAuthUnlocked()) deletePasswordViewModel.setProtectClearing(enabled) else lockAuthSection()
                    },
                    onProtectStoppingChange = { enabled ->
                        if (isAuthUnlocked()) deletePasswordViewModel.setProtectStopping(enabled) else lockAuthSection()
                    },
                    onProtectEventsChange = { enabled ->
                        if (isAuthUnlocked()) deletePasswordViewModel.setProtectEvents(enabled) else lockAuthSection()
                    }
                )

                SectionTitle("Integrations")
                SettingsList {
                    IntegrationSettingRow(
                        icon = Icons.Default.Send,
                        label = "Telegram alerts",
                        isConfigured = telegramUiState.isSaved,
                        isActive = activeTarget == AlertTarget.TELEGRAM,
                        onActiveChange = { integrationsViewModel.setIntegrationActive(AlertTarget.TELEGRAM, it) },
                        onClick = { showTelegramConfig = true }
                    )
                    IntegrationSettingRow(
                        icon = Icons.Default.Message,
                        label = "Matrix alerts",
                        isConfigured = matrixUiState.isSaved,
                        isActive = activeTarget == AlertTarget.MATRIX,
                        onActiveChange = { integrationsViewModel.setIntegrationActive(AlertTarget.MATRIX, it) },
                        onClick = { showMatrixConfig = true }
                    )
                    IntegrationSettingRow(
                        icon = Icons.Default.Notifications,
                        label = "ntfy alerts",
                        isConfigured = ntfyUiState.isSaved,
                        isActive = activeTarget == AlertTarget.NTFY,
                        onActiveChange = { integrationsViewModel.setIntegrationActive(AlertTarget.NTFY, it) },
                        onClick = { showNtfyConfig = true }
                    )
                    IntegrationSettingRow(
                        icon = Icons.Default.Sms,
                        label = "SMS Alerts",
                        isConfigured = smsUiState.isSaved,
                        isActive = activeTarget == AlertTarget.SMS,
                        enabled = hasTelephony,
                        statusText = if (!hasTelephony) "Unavailable on this device" else null,
                        onActiveChange = { active ->
                            if (!active) {
                                integrationsViewModel.setIntegrationActive(AlertTarget.SMS, false)
                            } else {
                                smsViewModel.availabilityError()?.let { reason ->
                                    smsViewModel.showAvailabilityError(reason)
                                    showSmsConfig = true
                                } ?: if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                                    integrationsViewModel.setIntegrationActive(AlertTarget.SMS, true)
                                } else {
                                    pendingSmsAction = "activate"
                                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                                }
                            }
                        },
                        onClick = { if (hasTelephony) showSmsConfig = true }
                    )
                }

                SectionTitle("Storage")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                        .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Storage,
                            contentDescription = null,
                            tint = Neruppu.colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (autoDeleteEnabled) "Automatic deletion" else "Automatic deletion off",
                                color = Neruppu.colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (autoDeleteEnabled) {
                                    "Delete oldest media when the storage limit is reached"
                                } else {
                                    "Media is kept until you clear it manually · ${formatStorageUsage(storageUsedBytes)} used"
                                },
                                color = Neruppu.colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = autoDeleteEnabled,
                            onCheckedChange = onAutoDeleteToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Neruppu.colors.onOrange,
                                checkedTrackColor = Neruppu.colors.orange,
                                uncheckedThumbColor = Neruppu.colors.textSecondary,
                                uncheckedTrackColor = Neruppu.colors.surface,
                                uncheckedBorderColor = Neruppu.colors.border
                            )
                        )
                    }
                    if (autoDeleteEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "${formatStorageUsage(storageUsedBytes)} of ${MediaStorageLimit.label(storageLimitMb)} used · Storage limit",
                            color = Neruppu.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MediaStorageLimit.PRESETS_MB.forEach { value ->
                                val selected = storageLimitMb == value
                                Surface(
                                    onClick = { onStorageLimitChange(value) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) Neruppu.colors.orange else Color.Transparent,
                                    border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = MediaStorageLimit.label(value),
                                        color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Maximum space for local media files. Oldest media is removed first; event logs are kept.",
                            color = Neruppu.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                SectionTitle("Advanced options")
                SettingsList {
                    SettingValueRow(
                        icon = Icons.Default.CameraAlt,
                        label = "Camera",
                        value = currentLensLabel,
                        onClick = { showLensDialog = true }
                    )
                    SettingRow(
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        label = "Accelerometer",
                        subLabel = "Detects when the phone is moved",
                        checked = accelerometerEnabled,
                        onCheckedChange = onAccelerometerToggle
                    )
                    SettingRow(
                        icon = Icons.Default.WifiOff,
                        label = "Wi-Fi disconnection",
                        subLabel = "Alert when Wi-Fi connection is lost",
                        checked = wifiEnabled,
                        onCheckedChange = onWifiToggle
                    )
                    SettingRow(
                        icon = Icons.Default.PowerOff,
                        label = "Charger disconnection",
                        subLabel = "Alert when charger is unplugged",
                        checked = chargerEnabled,
                        onCheckedChange = onChargerToggle
                    )
                    SettingRow(
                        icon = Icons.Default.BatteryAlert,
                        label = "Low battery",
                        subLabel = "Alert at 20%, 10% and 5%",
                        checked = lowBatteryEnabled,
                        onCheckedChange = onLowBatteryToggle
                    )
                    SettingRow(
                        icon = Icons.Default.NotificationsActive,
                        label = "Start/stop alerts",
                        subLabel = "Notify when monitoring starts and stops",
                        checked = monitoringEventsEnabled,
                        onCheckedChange = onMonitoringEventsToggle
                    )
                    SettingRow(
                        icon = Icons.Default.FlashOn,
                        label = "Flash on alert",
                        subLabel = "3 flashes in 1 s on every alert",
                        checked = flashOnAlert,
                        onCheckedChange = onFlashOnAlertToggle
                    )
                    SettingRow(
                        icon = Icons.Default.Videocam,
                        label = "Video pre-record",
                        subLabel = "Record 2s before event. Increase battery consumption",
                        checked = preRollEnabled,
                        onCheckedChange = onPreRollToggle
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                HeartbeatSettingRow(
                    icon = Icons.Default.Favorite,
                    label = "Heartbeat",
                    subLabel = "Periodic alert while monitoring",
                    checked = heartbeatEnabled,
                    onCheckedChange = onHeartbeatToggle,
                    intervalMinutes = heartbeatIntervalMinutes,
                    onIntervalChange = onHeartbeatIntervalChange
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCameraPreviewToggle,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.orange),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.orange)
                ) {
                    Text(
                        text = if (cameraPreviewActive) "Hide camera preview" else "Show camera preview",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (cameraPreviewActive) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CameraPreviewBox(
                        onProvider = onCameraPreviewProviderChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                    )
                    Text(
                        text = "Live preview · $currentLensLabel",
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }

    if (showLensDialog) {
        AlertDialog(
            onDismissRequest = { showLensDialog = false },
            title = { Text("Camera") },
            text = {
                Column {
                    availableLenses.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCameraLensModeChange(option.mode)
                                    showLensDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = cameraLensMode == option.mode,
                                onClick = {
                                    onCameraLensModeChange(option.mode)
                                    showLensDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(option.label, color = Neruppu.colors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLensDialog = false }) {
                    Text("Close")
                }
            },
            containerColor = Neruppu.colors.surfaceElevated
        )
    }

    PasswordManagementDialog(
        title = "Set code",
        description = "Use a numeric code to prevent unauthorized access.",
        fields = listOf(
            PasswordField(
                label = "New code",
                value = setupNewPassword,
                onValueChange = { setupNewPassword = it },
                isPassword = true,
                digitsOnly = true
            ),
            PasswordField(
                label = "Confirm code",
                value = setupConfirmPassword,
                onValueChange = { setupConfirmPassword = it },
                isPassword = true,
                digitsOnly = true
            )
        ),
        confirmText = "Set code",
        isVisible = showSetupPasswordDialog,
        onConfirm = {
            deletePasswordViewModel.setPassword(setupNewPassword, setupConfirmPassword) { success ->
                showSetupPasswordDialog = false
                setupNewPassword = ""
                setupConfirmPassword = ""
                if (success) unlockAuthSection()
            }
        },
        onDismiss = {
            showSetupPasswordDialog = false
            setupNewPassword = ""
            setupConfirmPassword = ""
        }
    )

    PasswordManagementDialog(
        title = "Change code",
        description = "Choose a new numeric code.",
        fields = listOf(
            PasswordField(
                label = "New code",
                value = changeNewPassword,
                onValueChange = { changeNewPassword = it },
                isPassword = true,
                digitsOnly = true
            ),
            PasswordField(
                label = "Confirm code",
                value = changeConfirmPassword,
                onValueChange = { changeConfirmPassword = it },
                isPassword = true,
                digitsOnly = true
            )
        ),
        confirmText = "Change code",
        isVisible = showChangePasswordDialog,
        onConfirm = {
            deletePasswordViewModel.changePasswordAuthenticated(changeNewPassword, changeConfirmPassword) { success ->
                showChangePasswordDialog = false
                changeNewPassword = ""
                changeConfirmPassword = ""
                if (success) unlockAuthSection()
            }
        },
        onDismiss = {
            showChangePasswordDialog = false
            changeNewPassword = ""
            changeConfirmPassword = ""
        }
    )

    PasswordManagementDialog(
        title = "Remove code",
        description = "Removing your code will turn off clearing, stopping and past events protection.",
        fields = emptyList(),
        confirmText = "Remove code",
        isVisible = showRemovePasswordDialog,
        onConfirm = {
            deletePasswordViewModel.removePasswordAuthenticated { success ->
                showRemovePasswordDialog = false
                if (success) lockAuthSection()
            }
        },
        onDismiss = {
            showRemovePasswordDialog = false
        }
    )

    PasswordManagementDialog(
        title = "Verify code",
        description = "Enter your code to change authentication settings.",
        fields = listOf(
            PasswordField(
                label = "Code",
                value = authCode,
                onValueChange = { authCode = it.filter(Char::isDigit) },
                isPassword = true,
                digitsOnly = true
            )
        ),
        confirmText = "Verify",
        isVisible = showAuthCodeDialog,
        onConfirm = {
            if (deletePasswordViewModel.verifyCode(authCode)) {
                unlockAuthSection()
            } else {
                authCode = ""
                android.widget.Toast.makeText(
                    context,
                    "Code is incorrect.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        },
        onDismiss = {
            showAuthCodeDialog = false
            authCode = ""
        }
    )

    IntegrationConfigPopup(
        integrationType = IntegrationType.TELEGRAM,
        isVisible = showTelegramConfig,
        onDismiss = { showTelegramConfig = false },
        uiState = telegramUiState,
        actions = telegramViewModel,
        fields = telegramFields,
        descriptionText = "Provide Telegram bot credentials to receive real-time alerts. Use @BotFather to create a bot.",
        warningText = "No end-to-end encryption: Telegram's servers, Telegram staff and members of the chat can read bot messages and attachments; secret chats do not support bots."
    )

    IntegrationConfigPopup(
        integrationType = IntegrationType.MATRIX,
        isVisible = showMatrixConfig,
        onDismiss = { showMatrixConfig = false },
        uiState = matrixUiState,
        actions = matrixViewModel,
        fields = matrixFields,
        descriptionText = "Log in with your Matrix account or paste an access token. The password is only used to request a token and is not stored.",
        warningText = "No end-to-end encryption: the Matrix server administrator, room members and anyone invited to the room can read alerts and attachments. Use an unencrypted private room for alerts; encrypted rooms show 'unencrypted message' warnings in Element.",
        matrixExtras = MatrixPopupExtras(
            useTokenMode = matrixUiState.useTokenMode,
            selectedRoomId = matrixUiState.roomId,
            onUseTokenModeChange = matrixViewModel::onUseTokenModeChange,
            loginLoading = matrixUiState.loginLoading,
            creatingRoom = matrixUiState.creatingRoom,
            roomsLoading = matrixUiState.roomsLoading,
            roomsMessage = matrixUiState.roomsMessage,
            onCreateRoom = matrixViewModel::createAlertsRoom,
            inviteUserId = matrixUiState.inviteUserId,
            inviting = matrixUiState.inviting,
            inviteStatus = matrixUiState.inviteStatus,
            onInviteUserChange = matrixViewModel::onInviteUserChange,
            onInviteUser = matrixViewModel::inviteUser,
            userId = matrixUiState.userId,
            accessToken = matrixUiState.accessToken,
            rooms = matrixUiState.rooms,
            error = matrixUiState.loginError,
            onLogin = matrixViewModel::login,
            onRefreshRooms = matrixViewModel::refreshRooms,
            onSelectRoom = matrixViewModel::selectRoom,
            onLogout = matrixViewModel::logout
        )
    )

    IntegrationConfigPopup(
        integrationType = IntegrationType.NTFY,
        isVisible = showNtfyConfig,
        onDismiss = { showNtfyConfig = false },
        uiState = ntfyUiState,
        actions = ntfyViewModel,
        fields = ntfyFields,
        descriptionText = "Configure an ntfy server and topic to receive alerts. Subscribe to the same topic in the ntfy app or any compatible client. An access token is optional and only needed for private topics on an ntfy account.",
        ntfyExtras = NtfyPopupExtras(
            attachMedia = ntfyUiState.attachMedia,
            onAttachMediaChange = ntfyViewModel::onAttachMediaChange,
            onGenerateTopic = ntfyViewModel::generateTopic,
            onCopyTopic = {
                val topic = ntfyUiState.topic.trim()
                if (topic.isNotEmpty()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("ntfy topic", topic))
                    Toast.makeText(context, "Topic copied", Toast.LENGTH_SHORT).show()
                }
            },
            canCopyTopic = ntfyUiState.topic.isNotBlank()
        ),
        showMockMessage = false
    )

    IntegrationConfigPopup(
        integrationType = IntegrationType.SMS,
        isVisible = showSmsConfig,
        onDismiss = { showSmsConfig = false },
        uiState = smsUiState,
        actions = smsActions,
        fields = listOf(
            IntegrationField(
                label = "Phone number",
                placeholder = "+33 6 12 34 56 78",
                value = smsUiState.phoneNumber,
                onValueChange = smsViewModel::onPhoneNumberChange
            )
        ),
        descriptionText = "Provide a phone number to receive SMS alerts. SMS alerts are text only; photos, videos, and audio stay on this device.",
        warningText = "SMS is not a secure means of communication. Messages are not encrypted and their metadata are retained for long periods. They can be accessed by mobile carriers, as well as law enforcement and intelligence agencies, depending on the jurisdiction.",
        showMockMessage = false,
        onOpenSettings = if (smsUiState.permissionDenied) {
            {
                val intent = android.content.Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", context.packageName, null)
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        } else null
    )
}

@Composable
fun AuthenticationSection(
    hasCode: Boolean,
    protectClearing: Boolean,
    protectStopping: Boolean,
    protectEvents: Boolean,
    expanded: Boolean,
    unlockedSecondsRemaining: Int,
    onToggleExpanded: () -> Unit,
    onSetCode: () -> Unit,
    onChangeCode: () -> Unit,
    onRemoveCode: () -> Unit,
    onProtectClearingChange: (Boolean) -> Unit,
    onProtectStoppingChange: (Boolean) -> Unit,
    onProtectEventsChange: (Boolean) -> Unit
) {
    val protectedAreas = buildList {
        if (protectClearing) add("clearing")
        if (protectStopping) add("stopping")
        if (protectEvents) add("past events")
    }
    val summary = when {
        !hasCode -> "Prevent unauthorized access with a code"
        protectedAreas.isEmpty() -> "Code set · No protection"
        protectedAreas.size == 1 -> "Protects ${protectedAreas.first()}"
        else -> "Protects " +
            protectedAreas.dropLast(1).joinToString(", ") +
            " and " + protectedAreas.last()
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpanded() }
                .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = if (hasCode) Neruppu.colors.green else Neruppu.colors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Authentication",
                    color = Neruppu.colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    summary,
                    color = Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse authentication" else "Expand authentication",
                tint = Neruppu.colors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
                    .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "USE FOR",
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    if (unlockedSecondsRemaining > 0) {
                        Text(
                            "Locks in ${unlockedSecondsRemaining}s",
                            color = Neruppu.colors.orange,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                AuthScopeRow(
                    icon = Icons.Default.DeleteSweep,
                    title = "Clearing logs and media",
                    hint = "Prevent unauthorized clearing of logs and media",
                    checked = protectClearing,
                    enabled = hasCode,
                    onCheckedChange = onProtectClearingChange
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Neruppu.colors.border)
                )
                AuthScopeRow(
                    icon = Icons.Default.Stop,
                    title = "Stopping guarding",
                    hint = "Prevent unauthorized stopping of guarding",
                    checked = protectStopping,
                    enabled = hasCode,
                    onCheckedChange = onProtectStoppingChange
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Neruppu.colors.border)
                )
                AuthScopeRow(
                    icon = Icons.Default.Visibility,
                    title = "Accessing past events",
                    hint = "Prevent unauthorized access to past events",
                    checked = protectEvents,
                    enabled = hasCode,
                    onCheckedChange = onProtectEventsChange
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(0.5.dp)
                        .background(Neruppu.colors.border)
                )
                if (hasCode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = Neruppu.colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Code",
                                color = Neruppu.colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onChangeCode,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
                        ) {
                            Text("Change code", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onRemoveCode,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.red),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.red)
                        ) {
                            Text("Remove code", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Button(
                        onClick = onSetCode,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
                    ) {
                        Text("Set code", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFF3EC), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = Neruppu.colors.orange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (hasCode) {
                            "Fingerprint is used first when available. If not, enter your code instead."
                        } else {
                            "Set a code first to choose what to protect. Then fingerprint is used first when available."
                        },
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthScopeRow(
    icon: ImageVector,
    title: String,
    hint: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.55f)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Neruppu.colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = Neruppu.colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                hint,
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.scale(0.8f),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Neruppu.colors.orange,
                uncheckedThumbColor = Neruppu.colors.textSecondary,
                uncheckedTrackColor = Neruppu.colors.surface,
                uncheckedBorderColor = Neruppu.colors.border
            )
        )
    }
}

@Composable
fun DeletePasswordManagementRow(
    hasPassword: Boolean,
    onSetClick: () -> Unit,
    onChangeClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Shield,
            contentDescription = null,
            tint = if (hasPassword) Neruppu.colors.green else Neruppu.colors.textSecondary,
            modifier = Modifier.size(24.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Delete password",
                color = Neruppu.colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                if (hasPassword) "Required before clearing events and media" else "Set a password to prevent unauthorized clearing of events",
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onSetClick,
            enabled = !hasPassword,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
        ) {
            Text("Set", fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onChangeClick,
            enabled = hasPassword,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.blue)
        ) {
            Text("Change", fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = onRemoveClick,
            enabled = hasPassword,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.red),
            border = androidx.compose.foundation.BorderStroke(1.dp, if (hasPassword) Neruppu.colors.red else Neruppu.colors.border)
        ) {
            Text("Remove", fontWeight = FontWeight.SemiBold)
        }
    }
}

data class PasswordField(
    val label: String,
    val value: String,
    val onValueChange: (String) -> Unit,
    val isPassword: Boolean = true,
    val digitsOnly: Boolean = false
)

@Composable
private fun PasswordFieldInput(
    field: PasswordField,
    focusRequester: FocusRequester? = null
) {
    var passwordVisible by remember(field.label) { mutableStateOf(false) }

    OutlinedTextField(
        value = field.value,
        onValueChange = { newValue ->
            field.onValueChange(if (field.digitsOnly) newValue.filter(Char::isDigit) else newValue)
        },
        label = { Text(field.label, color = Neruppu.colors.textSecondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (field.digitsOnly) KeyboardType.NumberPassword else KeyboardType.Password
        ),
        visualTransformation = if (field.isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = if (field.isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = Neruppu.colors.textSecondary
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Neruppu.colors.textPrimary,
            unfocusedTextColor = Neruppu.colors.textPrimary,
            cursorColor = Neruppu.colors.orange,
            focusedBorderColor = Neruppu.colors.orange,
            unfocusedBorderColor = Neruppu.colors.border,
            unfocusedContainerColor = Neruppu.colors.surfaceElevated,
            focusedContainerColor = Neruppu.colors.surfaceElevated
        )
    )
}

@Composable
fun PasswordManagementDialog(
    title: String,
    description: String,
    fields: List<PasswordField>,
    confirmText: String,
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val firstFieldFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(150)
        runCatching { firstFieldFocusRequester.requestFocus() }
        keyboardController?.show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Neruppu.colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Neruppu.colors.textSecondary
                )
                fields.forEachIndexed { index, field ->
                    PasswordFieldInput(
                        field = field,
                        focusRequester = if (index == 0) firstFieldFocusRequester else null
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = fields.all { it.value.isNotBlank() },
                shape = RoundedCornerShape(8.dp),
                colors = if (confirmText.startsWith("Remove")) {
                    ButtonDefaults.buttonColors(containerColor = Neruppu.colors.red)
                } else {
                    ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
                }
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Neruppu.colors.textSecondary)
            }
        },
        containerColor = Neruppu.colors.surfaceElevated,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun SettingValueRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Neruppu.colors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(value, color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Neruppu.colors.textSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun IntegrationSettingRow(
    icon: ImageVector,
    label: String,
    isConfigured: Boolean,
    isActive: Boolean = false,
    enabled: Boolean = true,
    statusText: String? = null,
    onActiveChange: (Boolean) -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.55f)
            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (isConfigured) Neruppu.colors.green else Neruppu.colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                statusText ?: when {
                    !isConfigured -> "Not configured · Tap to set up"
                    isActive -> "Active"
                    else -> "Configured · Inactive"
                },
                color = if (isActive && statusText == null) Neruppu.colors.green else Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = isActive,
            enabled = enabled,
            onCheckedChange = { checked ->
                if (isConfigured) onActiveChange(checked) else onClick()
            },
            modifier = Modifier.scale(0.8f),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Neruppu.colors.surfaceElevated,
                checkedTrackColor = Neruppu.colors.orange,
                uncheckedThumbColor = Neruppu.colors.textSecondary,
                uncheckedTrackColor = Neruppu.colors.surface,
                uncheckedBorderColor = Neruppu.colors.border,
                disabledCheckedTrackColor = Neruppu.colors.orange.copy(alpha = 0.4f)
            )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Neruppu.colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        color = Neruppu.colors.textSecondary,
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsList(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
fun SettingRow(
    icon: ImageVector,
    label: String,
    subLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Neruppu.colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subLabel, color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Neruppu.colors.surfaceElevated,
                checkedTrackColor = Neruppu.colors.orange,
                uncheckedThumbColor = Neruppu.colors.textSecondary,
                uncheckedTrackColor = Neruppu.colors.surface,
                uncheckedBorderColor = Neruppu.colors.border
            ),
            modifier = Modifier.scale(0.8f)
        )
    }
}

internal fun formatStorageUsage(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.1f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

@Composable
fun HeartbeatSettingRow(
    icon: ImageVector,
    label: String,
    subLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    intervalMinutes: Int,
    onIntervalChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Neruppu.colors.surface, RoundedCornerShape(12.dp))
            .border(0.5.dp, Neruppu.colors.border, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Neruppu.colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(subLabel, color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            androidx.compose.material3.Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = Neruppu.colors.surfaceElevated,
                    checkedTrackColor = Neruppu.colors.orange,
                    uncheckedThumbColor = Neruppu.colors.textSecondary,
                    uncheckedTrackColor = Neruppu.colors.surface,
                    uncheckedBorderColor = Neruppu.colors.border
                ),
                modifier = Modifier.scale(0.8f)
            )
        }
        if (checked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            ) {
                Text(
                    text = "Interval",
                    color = Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeartbeatInterval.OPTIONS_MINUTES.forEach { value ->
                        val selected = intervalMinutes == value
                        Surface(
                            onClick = { onIntervalChange(value) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) Neruppu.colors.orange else Color.Transparent,
                            border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = HeartbeatInterval.label(value),
                                color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensitivityPresets(
    currentPercent: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(25 to "Low", 50 to "Balanced", 75 to "High").forEach { (value, label) ->
            val selected = currentPercent == value
            Surface(
                onClick = { onValueChange(value) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) Neruppu.colors.orange else Color.Transparent,
                border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Neruppu.colors.border),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    color = if (selected) Neruppu.colors.onOrange else Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
        TextButton(
            onClick = { onValueChange(50) },
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Reset",
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private data class CalibrationCardData(
    val icon: ImageVector,
    val name: String,
    val value: String,
    val progress: Float,
    val color: Color
)

private fun calibrationThresholdText(ratio: Float): String =
    if (ratio >= 1f) "Threshold reached" else "${(ratio * 100f).roundToInt()}% of threshold"

@Composable
fun SliderWrap(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    displayValue: String,
    color: Color
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(displayValue, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = onValueChange,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Neruppu.colors.surfaceElevated,
                activeTrackColor = color,
                inactiveTrackColor = Neruppu.colors.border
            ),
            modifier = Modifier.height(24.dp)
        )
    }
}

private fun cooldownLabel(seconds: Int): String = when (seconds) {
    3 -> "3 s"
    15 -> "15 s"
    30 -> "30 s"
    60 -> "1 min"
    120 -> "2 min"
    else -> "$seconds s"
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    NeruppuTheme {
        SettingsScreen(
            motionEnabled = true,
            onMotionToggle = {},
            soundEnabled = true,
            onSoundToggle = {},
            lightEnabled = false,
            onLightToggle = {},
            cameraSensitivityPercent = 50,
            onCameraSensitivityChange = {},
            microphoneSensitivityPercent = 50,
            onMicrophoneSensitivityChange = {},
            localNotifications = true,
            onLocalNotificationsToggle = {},
            savePhotos = true,
            onSavePhotosToggle = {}
        )
    }
}
