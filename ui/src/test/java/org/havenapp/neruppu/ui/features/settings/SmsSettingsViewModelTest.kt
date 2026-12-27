/*
 * Copyright (C) 2026 thamizh-root
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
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

import org.havenapp.neruppu.domain.model.AlertPayload
import org.havenapp.neruppu.domain.model.SmsAvailability
import org.havenapp.neruppu.domain.repository.SmsAvailabilityProvider
import org.havenapp.neruppu.domain.repository.SmsConfigRepository
import org.havenapp.neruppu.domain.transport.AlertTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsSettingsViewModelTest {

    @Test
    fun `TC-SMS-05 saving valid phone stores normalized number`() {
        val smsConfig = SmsTestFakeConfigRepository()
        val viewModel = buildViewModel(smsConfig)

        viewModel.onPhoneNumberChange("06 12 34 56 78")
        val saved = viewModel.saveConfig()

        assertTrue(saved)
        assertEquals("0612345678", smsConfig.phoneNumber)
        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test
    fun `TC-SMS-06 invalid phone shows error and leaves config empty`() {
        val smsConfig = SmsTestFakeConfigRepository()
        val viewModel = buildViewModel(smsConfig)

        viewModel.onPhoneNumberChange("abc")
        val saved = viewModel.saveConfig()

        assertFalse(saved)
        assertEquals("", smsConfig.phoneNumber)
        assertFalse(viewModel.uiState.value.isSaved)
        assertEquals("Enter a valid phone number", viewModel.uiState.value.testStatus?.error)
    }

    @Test
    fun `TC-SMS-07 permission denial shows error and leaves config empty`() {
        val smsConfig = SmsTestFakeConfigRepository()
        val viewModel = buildViewModel(smsConfig)

        viewModel.onPhoneNumberChange("0612345678")
        viewModel.onPermissionDenied()

        assertTrue(viewModel.uiState.value.permissionDenied)
        assertEquals("SMS permission is required to enable SMS alerts", viewModel.uiState.value.testStatus?.error)
        assertEquals("", smsConfig.phoneNumber)
    }

    @Test
    fun `TC-SMS-08 unavailable device blocks save with reason`() {
        val smsConfig = SmsTestFakeConfigRepository()
        val viewModel = buildViewModel(smsConfig, SmsTestUnavailableProvider())

        viewModel.onPhoneNumberChange("0612345678")
        val saved = viewModel.saveConfig()

        assertFalse(saved)
        assertEquals("No SIM card available. Insert a SIM card to send SMS.", viewModel.uiState.value.testStatus?.error)
        assertEquals("", smsConfig.phoneNumber)
        assertFalse(viewModel.uiState.value.isSaved)
    }

    private fun buildViewModel(
        config: SmsConfigRepository,
        availability: SmsAvailabilityProvider = SmsTestAvailableProvider()
    ) = SmsSettingsViewModel(
        configRepository = config,
        availabilityProvider = availability,
        alertTransport = SmsTestFakeAlertTransport()
    )
}

private class SmsTestFakeConfigRepository : SmsConfigRepository {
    override var phoneNumber: String = ""
    override val isComplete: Boolean get() = phoneNumber.isNotBlank()
    override fun clear() { phoneNumber = "" }
}

private class SmsTestAvailableProvider : SmsAvailabilityProvider {
    override fun check() = SmsAvailability(true)
}

private class SmsTestUnavailableProvider : SmsAvailabilityProvider {
    override fun check() = SmsAvailability(false, "No SIM card available. Insert a SIM card to send SMS.")
}

private class SmsTestFakeAlertTransport : AlertTransport {
    override val isConfigured: Boolean = true
    override val attachesMedia: Boolean = false
    override suspend fun send(payload: AlertPayload): Result<Unit> = Result.success(Unit)
    override suspend fun testConnection(): Result<Unit> = Result.success(Unit)
}
