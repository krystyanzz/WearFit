package com.wearfit.watch

import com.wearfit.protocol.*
import org.junit.Assert.*
import org.junit.Test

class WatchWorkoutPayloadTest {
    @Test fun preservesUtf8AndLongTimestamps() {
        val state = WatchWorkoutState(true, "A • B", "Elevação \"Y\"", 1, 3, 2.5, 12,
            1800000000123, 2, 5, "a")
        assertEquals(state, WatchWorkoutState.decode(state.encode()))
        assertEquals(WatchWorkoutState(), WatchWorkoutState.decode("""{"isActive":false}""".encodeToByteArray()))
    }

    @Test fun rejectsInvalidData() {
        for (json in listOf("", "bad", "{}", """{"isActive":true}""")) {
            assertNull(WatchWorkoutState.decode(json.encodeToByteArray()))
        }
        assertNull(WatchWorkoutState.decode(WatchWorkoutState(true, weightKg = -1.0).encode()))
        assertNull(WatchWorkoutState.decode(WatchWorkoutState(true, completedSets = 1).encode()))
        assertNull(WatchAction.decode("""{"action":"UNKNOWN"}""".encodeToByteArray()))
        assertNull(WatchAction.decode(WatchAction(Action.LIVE_BPM, bpm = 0).encode()))
    }

    @Test fun actionRoundTrips() {
        for (action in Action.entries) {
            val message = WatchAction(action, "abc", if (action == Action.LIVE_BPM) 120 else 0)
            assertEquals(message, WatchAction.decode(message.encode()))
        }
    }
}
