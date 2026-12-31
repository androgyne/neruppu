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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.havenapp.neruppu.domain.di.MatrixTransport
import org.havenapp.neruppu.domain.repository.MatrixConfigRepository
import org.havenapp.neruppu.domain.transport.AlertTransport
import org.havenapp.neruppu.domain.model.AlertPayload
import org.havenapp.neruppu.domain.model.SensorType
import org.havenapp.neruppu.domain.model.MatrixRoom
import org.havenapp.neruppu.domain.repository.MatrixAuthRepository
import javax.inject.Inject

data class MatrixUiState(
    val homeserverUrl: String = "https://matrix.org",
    val useTokenMode: Boolean = false,
    val roomId: String = "",
    val accessToken: String = "",
    val username: String = "",
    val password: String = "",
    val userId: String? = null,
    val rooms: List<MatrixRoom> = emptyList(),
    val loginLoading: Boolean = false,
    val creatingRoom: Boolean = false,
    val roomsLoading: Boolean = false,
    val roomsMessage: String? = null,
    val inviteUserId: String = "",
    val inviting: Boolean = false,
    val inviteStatus: String? = null,
    val loginError: String? = null,
    override val isSaved: Boolean = false,
    override val isLoading: Boolean = false,
    override val testStatus: TestStatus? = null
) : IntegrationConfigUiState

@HiltViewModel
class MatrixSettingsViewModel @Inject constructor(
    private val configRepository: MatrixConfigRepository,
    @MatrixTransport private val alertTransport: AlertTransport,
    private val matrixAuthRepository: MatrixAuthRepository
) : ViewModel(), IntegrationConfigActions {

    private val _uiState = MutableStateFlow(
        MatrixUiState(
            homeserverUrl = configRepository.homeserverUrl.ifBlank { "https://matrix.org" },
            useTokenMode = configRepository.accessToken.isNotBlank() && configRepository.userId.isBlank(),
            roomId = configRepository.roomId,
            accessToken = configRepository.accessToken,
            userId = configRepository.userId.takeIf { it.isNotBlank() },
            isSaved = configRepository.isComplete
        )
    )
    val uiState: StateFlow<MatrixUiState> = _uiState.asStateFlow()

    fun onHomeserverChange(value: String) {
        _uiState.update { it.copy(homeserverUrl = value) }
    }

    fun onUseTokenModeChange(useToken: Boolean) {
        _uiState.update { it.copy(useTokenMode = useToken, loginError = null) }
    }

    fun onRoomIdChange(value: String) {
        _uiState.update { it.copy(roomId = value) }
    }

    fun onTokenChange(value: String) {
        _uiState.update { it.copy(accessToken = value) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, loginError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, loginError = null) }
    }

    fun login() {
        val state = _uiState.value
        if (state.loginLoading) return
        if (state.username.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(loginError = "Enter your Matrix username and password") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loginLoading = true, loginError = null) }
            val result = matrixAuthRepository.login(state.homeserverUrl, state.username, state.password)
            result.onSuccess { loggedIn ->
                _uiState.update {
                    it.copy(
                        accessToken = loggedIn.accessToken,
                        userId = loggedIn.userId,
                        roomId = "",
                        password = "",
                        loginLoading = false,
                        loginError = null
                    )
                }
                refreshRooms()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        loginLoading = false,
                        loginError = error.message ?: "Matrix login failed"
                    )
                }
            }
        }
    }

    fun refreshRooms() {
        val state = _uiState.value
        if (state.accessToken.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(roomsLoading = true, roomsMessage = null, loginError = null) }
            matrixAuthRepository.joinedRooms(state.homeserverUrl, state.accessToken)
                .onSuccess { rooms ->
                    _uiState.update {
                        it.copy(
                            rooms = rooms,
                            roomsLoading = false,
                            roomsMessage = if (rooms.isEmpty()) "No rooms found" else "${rooms.size} room${if (rooms.size == 1) "" else "s"} found",
                            loginError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(roomsLoading = false, loginError = error.message ?: "Unable to list rooms") }
                }
        }
    }

    fun selectRoom(roomId: String) {
        _uiState.update { it.copy(roomId = roomId, inviteStatus = null) }
    }

    fun onInviteUserChange(value: String) {
        _uiState.update { it.copy(inviteUserId = value, inviteStatus = null, loginError = null) }
    }

    fun inviteUser() {
        val state = _uiState.value
        val userId = state.inviteUserId.trim()
        if (state.inviting) return
        if (state.roomId.isBlank()) {
            _uiState.update { it.copy(loginError = "Choose or create a room first") }
            return
        }
        if (!userId.startsWith("@") || !userId.contains(":")) {
            _uiState.update { it.copy(loginError = "Enter a full Matrix user ID like @name:matrix.org") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(inviting = true, loginError = null, inviteStatus = null) }
            matrixAuthRepository.inviteUser(state.homeserverUrl, state.accessToken, state.roomId, userId)
                .onSuccess {
                    _uiState.update {
                        it.copy(inviting = false, inviteUserId = "", inviteStatus = "Invitation sent to $userId")
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(inviting = false, loginError = error.message ?: "Unable to invite user") }
                }
        }
    }

    fun createAlertsRoom() {
        val state = _uiState.value
        if (state.creatingRoom || state.accessToken.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(creatingRoom = true, loginError = null) }
            matrixAuthRepository.createRoom(state.homeserverUrl, state.accessToken, "Neruppu alerts")
                .onSuccess { room ->
                    _uiState.update {
                        it.copy(
                            rooms = (it.rooms + room).distinctBy { r -> r.roomId },
                            roomId = room.roomId,
                            creatingRoom = false,
                            roomsMessage = "Room created",
                            loginError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(creatingRoom = false, loginError = error.message ?: "Unable to create room") }
                }
        }
    }

    fun logout() {
        val state = _uiState.value
        viewModelScope.launch {
            if (state.accessToken.isNotBlank()) {
                matrixAuthRepository.logout(state.homeserverUrl, state.accessToken)
            }
            configRepository.clear()
            _uiState.update {
                it.copy(
                    accessToken = "",
                    roomId = "",
                    userId = null,
                    rooms = emptyList(),
                    isSaved = false,
                    loginError = null
                )
            }
        }
    }

    override fun saveConfig(): Boolean {
        val homeserverUrl = _uiState.value.homeserverUrl.trim()
        val roomId = _uiState.value.roomId.trim()
        val accessToken = _uiState.value.accessToken.trim()
        configRepository.homeserverUrl = homeserverUrl
        configRepository.roomId = roomId
        configRepository.accessToken = accessToken
        val complete = configRepository.isComplete
        _uiState.update {
            it.copy(
                homeserverUrl = homeserverUrl,
                roomId = roomId,
                accessToken = accessToken,
                isSaved = complete
            )
        }
        return complete
    }

    override fun testConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, testStatus = null) }
            val result = alertTransport.testConnection()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    testStatus = TestStatus(
                        success = result.isSuccess,
                        error = result.exceptionOrNull()?.message
                    )
                )
            }
        }
    }

    override fun sendMockMessage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, testStatus = null) }
            val payload = AlertPayload.TextAlert(
                sensorType = SensorType.POWER,
                message = "This is a test message from Neruppu to verify your connection.",
                timestamp = System.currentTimeMillis()
            )
            val result = alertTransport.send(payload)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    testStatus = TestStatus(
                        success = result.isSuccess,
                        error = if (result.isSuccess) "Mock message sent!" else result.exceptionOrNull()?.message
                    )
                )
            }
        }
    }
}
