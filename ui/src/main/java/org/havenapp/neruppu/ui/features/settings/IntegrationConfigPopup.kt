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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.havenapp.neruppu.core.ui.theme.*
import org.havenapp.neruppu.domain.util.NtfyConfig

data class TestStatus(
    val success: Boolean,
    val error: String? = null
)

enum class IntegrationType {
    TELEGRAM, MATRIX, NTFY, SMS
}

data class IntegrationField(
    val label: String,
    val placeholder: String,
    val value: String,
    val onValueChange: (String) -> Unit,
    val isPassword: Boolean = false,
    val helperText: String? = null,
    val clearOnFocus: Boolean = false
)

data class MatrixPopupExtras(
    val useTokenMode: Boolean,
    val selectedRoomId: String,
    val onUseTokenModeChange: (Boolean) -> Unit,
    val loginLoading: Boolean,
    val creatingRoom: Boolean,
    val roomsLoading: Boolean,
    val roomsMessage: String?,
    val onCreateRoom: () -> Unit,
    val inviteUserId: String,
    val inviting: Boolean,
    val inviteStatus: String?,
    val onInviteUserChange: (String) -> Unit,
    val onInviteUser: () -> Unit,
    val userId: String?,
    val accessToken: String,
    val onTokenChange: (String) -> Unit,
    val homeserverUrl: String,
    val username: String,
    val password: String,
    val onHomeserverChange: (String) -> Unit,
    val onUsernameChange: (String) -> Unit,
    val onPasswordChange: (String) -> Unit,
    val onRoomIdChange: (String) -> Unit,
    val rooms: List<org.havenapp.neruppu.domain.model.MatrixRoom>,
    val error: String?,
    val onLogin: () -> Unit,
    val onRefreshRooms: () -> Unit,
    val onSelectRoom: (String) -> Unit,
    val onLogout: () -> Unit
)

data class NtfyPopupExtras(
    val attachMedia: Boolean,
    val onAttachMediaChange: (Boolean) -> Unit,
    val onGenerateTopic: () -> Unit,
    val onCopyTopic: () -> Unit,
    val canCopyTopic: Boolean
)

interface IntegrationConfigUiState {
    val isSaved: Boolean
    val isLoading: Boolean
    val testStatus: TestStatus?
}

interface IntegrationConfigActions {
    fun saveConfig(): Boolean
    fun testConnection()
    fun sendMockMessage()
}

@Composable
fun IntegrationConfigPopup(
    integrationType: IntegrationType,
    isVisible: Boolean,
    onDismiss: () -> Unit,
    uiState: IntegrationConfigUiState,
    actions: IntegrationConfigActions,
    fields: List<IntegrationField>,
    descriptionText: String,
    ntfyExtras: NtfyPopupExtras? = null,
    matrixExtras: MatrixPopupExtras? = null,
    showMockMessage: Boolean = true,
    testButtonLabel: String = "Test connection",
    mockButtonLabel: String = "Send mock alert",
    warningText: String? = null,
    onOpenSettings: (() -> Unit)? = null
) {
    if (!isVisible) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (integrationType) {
                    IntegrationType.TELEGRAM -> "Telegram alerts"
                    IntegrationType.MATRIX -> "Matrix alerts"
                    IntegrationType.NTFY -> "ntfy alerts"
                    IntegrationType.SMS -> "SMS Alerts"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = Neruppu.colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (integrationType == IntegrationType.MATRIX && matrixExtras != null) {
                    MatrixConfigContent(
                        extras = matrixExtras,
                        descriptionText = descriptionText,
                        warningText = warningText
                    )
                } else {
                    fields.forEach { field ->
                        IntegrationFieldInput(field)
                    }
                }

                if (integrationType == IntegrationType.NTFY && ntfyExtras != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = ntfyExtras.onGenerateTopic,
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Neruppu.colors.orange),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.orange)
                        ) {
                            Text("Generate random topic", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = ntfyExtras.onCopyTopic,
                            enabled = ntfyExtras.canCopyTopic,
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Neruppu.colors.orange),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.orange)
                        ) {
                            Text("Copy topic", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        text = NtfyConfig.TOPIC_HELP,
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Attach media",
                                color = Neruppu.colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Photo, video clip and audio",
                                color = Neruppu.colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = ntfyExtras.attachMedia,
                            onCheckedChange = ntfyExtras.onAttachMediaChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Neruppu.colors.surfaceElevated,
                                checkedTrackColor = Neruppu.colors.orange,
                                uncheckedThumbColor = Neruppu.colors.textSecondary,
                                uncheckedTrackColor = Neruppu.colors.surface,
                                uncheckedBorderColor = Neruppu.colors.border
                            )
                        )
                    }
                    Text(
                        text = NtfyConfig.MEDIA_WARNING,
                        color = Neruppu.colors.orange,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp
                    )
                    Text(
                        text = NtfyConfig.SERVER_LIMITS_HELP,
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { if (actions.saveConfig()) onDismiss() },
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
                    ) {
                        Text(
                            if (integrationType == IntegrationType.SMS) "Save config" else "Save Config",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = { actions.testConnection() },
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                        enabled = uiState.isSaved && !uiState.isLoading,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Neruppu.colors.orange),
                        border = BorderStroke(1.dp, if (uiState.isSaved && !uiState.isLoading) Neruppu.colors.orange else Neruppu.colors.border)
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Neruppu.colors.orange,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                if (integrationType == IntegrationType.SMS) "Test SMS" else testButtonLabel,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (uiState.isSaved && showMockMessage && integrationType != IntegrationType.SMS) {
                    Button(
                        onClick = { actions.sendMockMessage() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        enabled = !uiState.isLoading,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.green)
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Neruppu.colors.onGreen,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(mockButtonLabel, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                uiState.testStatus?.let { status ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (status.success) Neruppu.colors.green.copy(alpha = 0.1f) else Neruppu.colors.red.copy(alpha = 0.1f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (status.success) Icons.Default.CheckCircle else Icons.Default.Error,
                            contentDescription = null,
                            tint = if (status.success) Neruppu.colors.green else Neruppu.colors.red,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (status.success) {
                                if (integrationType == IntegrationType.SMS) "Test SMS sent!" else "Connection successful"
                            } else {
                                status.error ?: "Connection failed"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (status.success) Neruppu.colors.green else Neruppu.colors.red,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (!status.success && onOpenSettings != null) {
                        TextButton(
                            onClick = onOpenSettings,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                "Open app settings",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (integrationType != IntegrationType.MATRIX && (!uiState.isSaved || integrationType == IntegrationType.SMS)) {
                    Text(
                        text = descriptionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Neruppu.colors.textSecondary,
                        lineHeight = 16.sp
                    )
                }

                if (warningText != null && integrationType != IntegrationType.MATRIX) {
                    Text(
                        text = warningText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Neruppu.colors.red,
                        lineHeight = 16.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Neruppu.colors.red.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Neruppu.colors.textSecondary)
            }
        },
        containerColor = Neruppu.colors.surfaceElevated,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun MatrixConfigContent(
    extras: MatrixPopupExtras,
    descriptionText: String,
    warningText: String?
) {
    var showServerEditor by remember { mutableStateOf(false) }
    var showManualRoom by remember { mutableStateOf(false) }
    var showInvite by remember { mutableStateOf(false) }
    val hasToken = extras.accessToken.isNotBlank()
    val serverLabel = extras.homeserverUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .trimEnd('/')
        .ifBlank { "matrix.org" }
    val useTokenMode = extras.useTokenMode
    val selectedRoomId = extras.selectedRoomId
    val roomInList = extras.rooms.any { it.roomId == selectedRoomId }

    if (warningText != null) {
        Text(
            text = warningText,
            style = MaterialTheme.typography.bodySmall,
            color = Neruppu.colors.red,
            lineHeight = 16.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Neruppu.colors.red.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                .padding(10.dp)
        )
    }

    if (useTokenMode || !hasToken) {
        if (!hasToken) {
            Text(
                text = descriptionText,
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 16.sp
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val loginSelected = !useTokenMode
            OutlinedButton(
                onClick = { extras.onUseTokenModeChange(false) },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (loginSelected) Neruppu.colors.orange else Neruppu.colors.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (loginSelected) Neruppu.colors.orange.copy(alpha = 0.14f) else Color.Transparent,
                    contentColor = if (loginSelected) Neruppu.colors.orange else Neruppu.colors.textSecondary
                )
            ) {
                Text("Login", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { extras.onUseTokenModeChange(true) },
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (useTokenMode) Neruppu.colors.orange else Neruppu.colors.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (useTokenMode) Neruppu.colors.orange.copy(alpha = 0.14f) else Color.Transparent,
                    contentColor = if (useTokenMode) Neruppu.colors.orange else Neruppu.colors.textSecondary
                )
            ) {
                Text("Access token", fontWeight = FontWeight.SemiBold)
            }
        }
        if (!hasToken) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showServerEditor = !showServerEditor }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Server: $serverLabel",
                    color = Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = if (showServerEditor) "Hide" else "Change",
                    color = Neruppu.colors.orange,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (showServerEditor) {
                IntegrationFieldInput(
                    IntegrationField(
                        label = "Server URL",
                        placeholder = "https://matrix.org",
                        value = extras.homeserverUrl,
                        onValueChange = extras.onHomeserverChange,
                        clearOnFocus = extras.homeserverUrl == "https://matrix.org"
                    )
                )
            }
        }
        if (useTokenMode) {
            IntegrationFieldInput(
                IntegrationField(
                    label = "Access Token",
                    placeholder = "syt_...",
                    value = extras.accessToken,
                    onValueChange = extras.onTokenChange,
                    isPassword = true
                )
            )
            if (hasToken) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = extras.onLogout,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text("Log out", color = Neruppu.colors.red, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            IntegrationFieldInput(
                IntegrationField(
                    label = "Username",
                    placeholder = "@neruppu-bot:matrix.org",
                    value = extras.username,
                    onValueChange = extras.onUsernameChange
                )
            )
            IntegrationFieldInput(
                IntegrationField(
                    label = "Password",
                    placeholder = "Matrix password",
                    value = extras.password,
                    onValueChange = extras.onPasswordChange,
                    isPassword = true
                )
            )
            Button(
                onClick = extras.onLogin,
                enabled = !extras.loginLoading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Neruppu.colors.orange)
            ) {
                Text(if (extras.loginLoading) "Logging in…" else "Log in", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (hasToken) {
        if (!useTokenMode) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Neruppu.colors.green.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Neruppu.colors.green.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Neruppu.colors.green, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (!extras.userId.isNullOrBlank()) "Connected as ${extras.userId}" else "Access token saved",
                            color = Neruppu.colors.green,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = serverLabel,
                            color = Neruppu.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(
                        onClick = extras.onLogout,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Log out", color = Neruppu.colors.red, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Alerts room",
                color = Neruppu.colors.textPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = extras.onRefreshRooms,
                enabled = !extras.roomsLoading,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (extras.roomsLoading) "Refreshing…" else "Refresh",
                    color = if (extras.roomsLoading) Neruppu.colors.textSecondary else Neruppu.colors.orange,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        extras.roomsMessage?.let { message ->
            Text(message, color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        if (extras.rooms.isNotEmpty()) {
            extras.rooms.forEach { room ->
                val selected = selectedRoomId == room.roomId
                Surface(
                    onClick = { extras.onSelectRoom(room.roomId) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) Neruppu.colors.orange.copy(alpha = 0.12f) else Color.Transparent,
                    border = BorderStroke(1.dp, if (selected) Neruppu.colors.orange else Neruppu.colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(room.displayName, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            if (room.displayName != room.roomId) {
                                Text(room.roomId, color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        if (selectedRoomId.isNotBlank() && !roomInList) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Neruppu.colors.orange.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Neruppu.colors.orange),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text("Selected room", color = Neruppu.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text(selectedRoomId, color = Neruppu.colors.textPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (extras.rooms.isEmpty() && selectedRoomId.isBlank() && !extras.roomsLoading) {
            Text(
                text = "No alerts room yet? Create one, or invite this account to your room in Element, then tap Refresh.",
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 16.sp
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = extras.onCreateRoom,
                enabled = !extras.creatingRoom,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (extras.creatingRoom) "Creating room…" else "Create private room",
                    color = if (extras.creatingRoom) Neruppu.colors.textSecondary else Neruppu.colors.orange,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            TextButton(
                onClick = { showManualRoom = !showManualRoom },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (showManualRoom) "Hide room ID" else "Enter room ID manually",
                    color = Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (showManualRoom) {
            IntegrationFieldInput(
                IntegrationField(
                    label = "Room ID",
                    placeholder = "!abc123:matrix.org",
                    value = selectedRoomId,
                    onValueChange = extras.onRoomIdChange
                )
            )
        }
        if (selectedRoomId.isNotBlank()) {
            Surface(
                onClick = { showInvite = !showInvite },
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, Neruppu.colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Invite someone to this room",
                        color = Neruppu.colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (showInvite) "▴" else "▾",
                        color = Neruppu.colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (showInvite) {
                IntegrationFieldInput(
                    IntegrationField(
                        label = "Matrix user ID",
                        placeholder = "@your-other-account:matrix.org",
                        value = extras.inviteUserId,
                        onValueChange = extras.onInviteUserChange
                    )
                )
                OutlinedButton(
                    onClick = extras.onInviteUser,
                    enabled = !extras.inviting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (extras.inviting) "Sending invite…" else "Send invite", fontWeight = FontWeight.SemiBold)
                }
                extras.inviteStatus?.let { status ->
                    Text(status, color = Neruppu.colors.green, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = "Optional. They accept the invitation in Element to receive alerts here.",
                    color = Neruppu.colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 16.sp
                )
            }
        }
    }

    extras.error?.let { error ->
        Text(error, color = Neruppu.colors.red, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun IntegrationFieldInput(field: IntegrationField) {
    val isVisibleState = remember(field.label) { mutableStateOf(false) }
    val isVisible = if (field.isPassword) isVisibleState.value else true
    val interactionSource = remember(field.label) { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(focused, field.clearOnFocus) {
        if (focused && field.clearOnFocus && field.value.isNotBlank()) {
            field.onValueChange("")
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = field.value,
            onValueChange = field.onValueChange,
            label = { Text(field.label, color = Neruppu.colors.textSecondary) },
            placeholder = { Text(field.placeholder) },
            singleLine = true,
            visualTransformation = if (field.isPassword && !isVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            trailingIcon = if (field.isPassword) {
                {
                    IconButton(onClick = { isVisibleState.value = !isVisibleState.value }) {
                        Icon(
                            imageVector = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (isVisible) "Hide token" else "Show token",
                            tint = Neruppu.colors.textSecondary
                        )
                    }
                }
            } else {
                null
            },
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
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
        field.helperText?.let { helper ->
            Text(
                text = helper,
                color = Neruppu.colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
    }
}
