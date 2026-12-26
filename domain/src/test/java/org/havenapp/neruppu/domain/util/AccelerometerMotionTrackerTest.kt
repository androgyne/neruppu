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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccelerometerMotionTrackerTest {

    @Test
    fun `TC-ACC-TRACK-01 stationary stays stable at zero level`() {
        val tracker = AccelerometerMotionTracker()

        val state = tracker.update(0f, 1_000L)

        assertFalse(state.moving)
        assertEquals(0f, state.level, 0.0001f)
    }

    @Test
    fun `TC-ACC-TRACK-02 movement raises level and reports moving`() {
        val tracker = AccelerometerMotionTracker()

        val state = tracker.update(2f, 1_000L)

        assertTrue(state.moving)
        assertTrue(state.level > 0.1f)
        assertTrue(state.level < 1f)
    }

    @Test
    fun `TC-ACC-TRACK-03 small movement below threshold keeps stable`() {
        val tracker = AccelerometerMotionTracker()

        val state = tracker.update(0.5f, 1_000L)

        assertFalse(state.moving)
        assertTrue(state.level > 0f)
    }

    @Test
    fun `TC-ACC-TRACK-04 moving is held for one second then returns stable and decays`() {
        val tracker = AccelerometerMotionTracker()
        val moving = tracker.update(2f, 1_000L)
        assertTrue(moving.moving)

        val held = tracker.update(0f, 1_200L)
        assertTrue(held.moving)

        val stopped = tracker.update(0f, 2_100L)
        assertFalse(stopped.moving)
        assertTrue(stopped.level < moving.level)
    }

    @Test
    fun `TC-ACC-TRACK-05 reset clears level and movement state`() {
        val tracker = AccelerometerMotionTracker()
        tracker.update(2f, 1_000L)

        tracker.reset()
        val state = tracker.update(0f, 1_100L)

        assertEquals(0f, state.level, 0.0001f)
        assertFalse(state.moving)
    }
}
