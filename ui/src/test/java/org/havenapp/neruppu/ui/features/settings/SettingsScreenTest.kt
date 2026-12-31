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

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.mockk.every
import io.mockk.mockk
import io.mockk.coEvery
import kotlinx.coroutines.flow.MutableStateFlow
import org.havenapp.neruppu.domain.model.AlertTarget
import org.havenapp.neruppu.domain.model.MatrixLoginSession
import org.havenapp.neruppu.domain.model.MatrixRoom
import org.havenapp.neruppu.domain.repository.MatrixAuthRepository
import org.havenapp.neruppu.domain.repository.AlertTargetRepository
import org.havenapp.neruppu.domain.repository.AuthProtectionRepository
import org.havenapp.neruppu.domain.repository.DeletePasswordRepository
import org.havenapp.neruppu.domain.repository.MatrixConfigRepository
import org.havenapp.neruppu.domain.repository.NtfyConfigRepository
import org.havenapp.neruppu.domain.repository.TelegramConfigRepository
import org.havenapp.neruppu.domain.transport.AlertTransport
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun TC_SETTINGS_UI_01_settingsHeaderIsDisplayed() {
        composeTestRule.setContent {
            MaterialTheme {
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
                    videoDurationSeconds = 10,
                    onVideoDurationChange = {},
                    savePhotos = true,
                    onSavePhotosToggle = {},
                    telegramViewModel = TelegramSettingsViewModel(
                        configRepository = FakeTelegramConfigRepository(),
                        alertTransport = FakeAlertTransport()
                    ),
                    matrixViewModel = MatrixSettingsViewModel(
                        configRepository = FakeMatrixConfigRepository(),
                        alertTransport = FakeAlertTransport(),
                        matrixAuthRepository = SettingsFakeMatrixAuthRepository()
                    ),
                    ntfyViewModel = NtfySettingsViewModel(
                        configRepository = FakeNtfyConfigRepository(),
                        alertTargetRepository = FakeAlertTargetRepository(),
                        alertTransport = FakeAlertTransport()
                    ),
                    integrationsViewModel = IntegrationsViewModel(
                        alertTargetRepository = FakeAlertTargetRepository()
                    ),
                    deletePasswordViewModel = DeletePasswordSettingsViewModel(
                        deletePasswordRepository = FakeDeletePasswordRepository(),
                        authProtectionRepository = SettingsFakeAuthProtectionRepository()
                    )
                )
            }
        }

        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun TC_SETTINGS_UI_02_motionToggleLabelIsDisplayed() {
        composeTestRule.setContent {
            MaterialTheme {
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
                    videoDurationSeconds = 10,
                    onVideoDurationChange = {},
                    savePhotos = true,
                    onSavePhotosToggle = {},
                    telegramViewModel = TelegramSettingsViewModel(
                        configRepository = FakeTelegramConfigRepository(),
                        alertTransport = FakeAlertTransport()
                    ),
                    matrixViewModel = MatrixSettingsViewModel(
                        configRepository = FakeMatrixConfigRepository(),
                        alertTransport = FakeAlertTransport(),
                        matrixAuthRepository = SettingsFakeMatrixAuthRepository()
                    ),
                    ntfyViewModel = NtfySettingsViewModel(
                        configRepository = FakeNtfyConfigRepository(),
                        alertTargetRepository = FakeAlertTargetRepository(),
                        alertTransport = FakeAlertTransport()
                    ),
                    integrationsViewModel = IntegrationsViewModel(
                        alertTargetRepository = FakeAlertTargetRepository()
                    ),
                    deletePasswordViewModel = DeletePasswordSettingsViewModel(
                        deletePasswordRepository = FakeDeletePasswordRepository(),
                        authProtectionRepository = SettingsFakeAuthProtectionRepository()
                    )
                )
            }
        }

        composeTestRule.onNodeWithText("Motion detection").assertIsDisplayed()
    }
}

private class FakeTelegramConfigRepository : TelegramConfigRepository {
    override var botToken: String = ""
    override var chatId: String = ""
    override val isComplete: Boolean = false
    override fun clear() {}
}

private class FakeMatrixConfigRepository : MatrixConfigRepository {
    override var homeserverUrl: String = ""
    override var roomId: String = ""
    override var accessToken: String = ""
    override var userId: String = ""
    override val isComplete: Boolean = false
    override fun clear() {}
}

private class FakeNtfyConfigRepository : NtfyConfigRepository {
    override var serverUrl: String = "https://ntfy.sh"
    override var topic: String = ""
    override var accessToken: String = ""
    override var attachMedia: Boolean = false
    override val isComplete: Boolean = false
    override fun clear() {}
}

private class FakeAlertTargetRepository : AlertTargetRepository {
    override val activeTarget: AlertTarget = AlertTarget.NONE
    override fun setActiveTarget(target: AlertTarget) {}
    override fun clearActiveTarget() {}
}

private class FakeAlertTransport : AlertTransport {
    override val isConfigured: Boolean = true
    override val attachesMedia: Boolean = true
    override suspend fun send(payload: org.havenapp.neruppu.domain.model.AlertPayload): Result<Unit> = Result.success(Unit)
    override suspend fun testConnection(): Result<Unit> = Result.success(Unit)
}

private class FakeDeletePasswordRepository : DeletePasswordRepository {
    override fun hasPassword(): Boolean = false
    override fun setPassword(password: String) {}
    override fun verifyPassword(password: String): Boolean = true
    override fun removePassword(oldPassword: String): Boolean = true
    override fun clearPassword() {}
}

private class SettingsFakeMatrixAuthRepository : MatrixAuthRepository {
    override suspend fun login(homeserverUrl: String, username: String, password: String): Result<MatrixLoginSession> =
        Result.failure(UnsupportedOperationException())
    override suspend fun joinedRooms(homeserverUrl: String, accessToken: String): Result<List<MatrixRoom>> =
        Result.failure(UnsupportedOperationException())
    override suspend fun createRoom(homeserverUrl: String, accessToken: String, name: String): Result<MatrixRoom> =
        Result.failure(UnsupportedOperationException())
    override suspend fun inviteUser(homeserverUrl: String, accessToken: String, roomId: String, userId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException())
    override suspend fun logout(homeserverUrl: String, accessToken: String): Result<Unit> =
        Result.failure(UnsupportedOperationException())
}

private class SettingsFakeAuthProtectionRepository : AuthProtectionRepository {
    override var protectClearing: Boolean = true
    override var protectStopping: Boolean = false
    override var protectEvents: Boolean = false
    override fun resetProtection() {}
}
