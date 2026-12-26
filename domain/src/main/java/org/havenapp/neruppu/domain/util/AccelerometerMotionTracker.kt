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

package org.havenapp.neruppu.domain.util

import kotlin.math.exp

/**
 * Turns gravity-free acceleration samples into the live Dashboard card state.
 * The level follows acceleration amplitude and decays after movement stops;
 * the Moving state is held briefly so short movements stay visible.
 */
class AccelerometerMotionTracker(
    private val fullScaleMps2: Float = DEFAULT_FULL_SCALE_MPS2,
    private val movingThresholdMps2: Float = DEFAULT_MOVING_THRESHOLD_MPS2,
    private val holdMillis: Long = DEFAULT_HOLD_MS
) {
    data class State(val level: Float, val moving: Boolean)

    private var level = 0f
    private var lastMovementAt = -1L
    private var lastUpdateAt: Long? = null

    fun update(movementMps2: Float, nowMillis: Long): State {
        val target = (movementMps2.coerceAtLeast(0f) / fullScaleMps2).coerceIn(0f, 1f)
        val previousTime = lastUpdateAt
        val dtSeconds = if (previousTime == null) {
            DEFAULT_STEP_SECONDS
        } else {
            (nowMillis - previousTime).coerceIn(0L, MAX_STEP_MILLIS) / 1000f
        }
        lastUpdateAt = nowMillis
        if (dtSeconds > 0f) {
            val tau = if (target > level) RISE_TAU_SECONDS else FALL_TAU_SECONDS
            val alpha = 1f - exp(-dtSeconds / tau)
            level += (target - level) * alpha
        }

        if (movementMps2 >= movingThresholdMps2) {
            lastMovementAt = nowMillis
        }
        val moving = lastMovementAt >= 0L && nowMillis - lastMovementAt < holdMillis
        return State(level = level.coerceIn(0f, 1f), moving = moving)
    }

    fun reset() {
        level = 0f
        lastMovementAt = -1L
        lastUpdateAt = null
    }

    companion object {
        const val DEFAULT_FULL_SCALE_MPS2 = 4f
        const val DEFAULT_MOVING_THRESHOLD_MPS2 = 0.75f
        const val DEFAULT_HOLD_MS = 1_000L
        private const val RISE_TAU_SECONDS = 0.15f
        private const val FALL_TAU_SECONDS = 0.45f
        private const val DEFAULT_STEP_SECONDS = 0.1f
        private const val MAX_STEP_MILLIS = 500L
    }
}
