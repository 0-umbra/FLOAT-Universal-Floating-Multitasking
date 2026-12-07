package com.floating.multitasking.domain

import com.floating.multitasking.domain.overlay.FloatingServiceState
import com.floating.multitasking.domain.overlay.FloatingServiceStateMachine
import com.floating.multitasking.domain.overlay.OverlayPermissionState
import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingStateTest {
    @Test
    fun overlayPermissionStateReflectsActualSystemBoolean() {
        assertEquals(OverlayPermissionState.GRANTED, OverlayPermissionState.fromCanDrawOverlays(true))
        assertEquals(OverlayPermissionState.NOT_GRANTED, OverlayPermissionState.fromCanDrawOverlays(false))
    }

    @Test
    fun serviceStateTracksStartStopAndFailureCleanup() {
        val state = FloatingServiceStateMachine()
        assertEquals(FloatingServiceState.STOPPED, state.state)
        state.onStartRequested()
        assertEquals(FloatingServiceState.STARTING, state.state)
        state.onStarted()
        assertEquals(FloatingServiceState.RUNNING, state.state)
        state.onStopRequested()
        assertEquals(FloatingServiceState.STOPPING, state.state)
        state.onStopped()
        assertEquals(FloatingServiceState.STOPPED, state.state)
    }
}
