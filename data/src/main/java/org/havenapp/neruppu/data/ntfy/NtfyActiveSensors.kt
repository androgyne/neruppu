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

package org.havenapp.neruppu.data.ntfy

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NtfyActiveSensors @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun recordedMediaTypes(): List<String> {
        val prefs = context.getSharedPreferences("neruppu_prefs", Context.MODE_PRIVATE)
        return buildList {
            if (prefs.getBoolean("save_photos", true)) add("Photos")
            if (prefs.getBoolean("save_videos", true)) add("Videos")
            if (prefs.getBoolean("save_audio_enabled", true)) add("Audio")
        }
    }

    fun enabledLabels(): List<String> {
        val prefs = context.getSharedPreferences("neruppu_prefs", Context.MODE_PRIVATE)
        return buildList {
            if (prefs.getBoolean("motion_enabled", true)) add("Camera motion")
            if (prefs.getBoolean("sound_enabled", true)) add("Microphone")
            if (prefs.getBoolean("light_enabled", false)) add("Light")
            if (prefs.getBoolean("accelerometer_enabled", true)) add("Accelerometer")
            if (prefs.getBoolean("wifi_enabled", true)) add("Wi-Fi")
            if (prefs.getBoolean("charger_enabled", true)) add("Charger")
            if (prefs.getBoolean("low_battery_enabled", true)) add("Battery")
            if (prefs.getBoolean("heartbeat_enabled", false)) add("Heartbeat")
        }
    }
}
