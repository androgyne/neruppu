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

package org.havenapp.neruppu.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.havenapp.neruppu.data.matrix.MatrixAlertTransport
import org.havenapp.neruppu.data.matrix.MatrixAuthRepositoryImpl
import org.havenapp.neruppu.data.matrix.MatrixConfigStore
import org.havenapp.neruppu.data.ntfy.NtfyAlertTransport
import org.havenapp.neruppu.data.ntfy.NtfyConfigStore
import org.havenapp.neruppu.data.sms.AndroidSmsSender
import org.havenapp.neruppu.data.sms.SmsAlertTransport
import org.havenapp.neruppu.data.sms.SmsAvailabilityChecker
import org.havenapp.neruppu.data.sms.SmsConfigStore
import org.havenapp.neruppu.data.sms.SmsSender
import org.havenapp.neruppu.data.storage.MediaExportRepositoryImpl
import org.havenapp.neruppu.data.storage.MediaStorageRepositoryImpl
import org.havenapp.neruppu.data.telegram.TelegramAlertTransport
import org.havenapp.neruppu.data.telegram.TelegramConfigStore
import org.havenapp.neruppu.domain.di.MatrixTransport
import org.havenapp.neruppu.domain.di.NtfyTransport
import org.havenapp.neruppu.domain.di.SmsTransport
import org.havenapp.neruppu.domain.di.TelegramTransport
import org.havenapp.neruppu.domain.repository.MatrixAuthRepository
import org.havenapp.neruppu.domain.repository.MatrixConfigRepository
import org.havenapp.neruppu.domain.repository.MediaExportRepository
import org.havenapp.neruppu.domain.repository.MediaStorageRepository
import org.havenapp.neruppu.domain.repository.NtfyConfigRepository
import org.havenapp.neruppu.domain.repository.SmsAvailabilityProvider
import org.havenapp.neruppu.domain.repository.SmsConfigRepository
import org.havenapp.neruppu.domain.repository.TelegramConfigRepository
import org.havenapp.neruppu.domain.transport.AlertTransport
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TransportModule {

    @Binds
    @Singleton
    abstract fun bindMatrixConfig(impl: MatrixConfigStore): MatrixConfigRepository

    @Binds
    @Singleton
    abstract fun bindMatrixAuth(
        impl: MatrixAuthRepositoryImpl
    ): MatrixAuthRepository

    @Binds
    @Singleton
    abstract fun bindTelegramConfig(impl: TelegramConfigStore): TelegramConfigRepository

    @Binds
    @Singleton
    abstract fun bindNtfyConfig(impl: NtfyConfigStore): NtfyConfigRepository

    @Binds
    @Singleton
    @MatrixTransport
    abstract fun bindMatrixTransport(impl: MatrixAlertTransport): AlertTransport

    @Binds
    @Singleton
    @TelegramTransport
    abstract fun bindTelegramTransport(impl: TelegramAlertTransport): AlertTransport

    @Binds
    @Singleton
    @NtfyTransport
    abstract fun bindNtfyTransport(impl: NtfyAlertTransport): AlertTransport

    @Binds
    @Singleton
    abstract fun bindSmsAvailability(impl: SmsAvailabilityChecker): SmsAvailabilityProvider

    @Binds
    @Singleton
    abstract fun bindSmsConfig(impl: SmsConfigStore): SmsConfigRepository

    @Binds
    @Singleton
    abstract fun bindSmsSender(impl: AndroidSmsSender): SmsSender

    @Binds
    @Singleton
    @SmsTransport
    abstract fun bindSmsTransport(impl: SmsAlertTransport): AlertTransport

    @Binds
    @Singleton
    abstract fun bindMediaStorage(impl: MediaStorageRepositoryImpl): MediaStorageRepository

    @Binds
    @Singleton
    abstract fun bindMediaExport(impl: MediaExportRepositoryImpl): MediaExportRepository
}
