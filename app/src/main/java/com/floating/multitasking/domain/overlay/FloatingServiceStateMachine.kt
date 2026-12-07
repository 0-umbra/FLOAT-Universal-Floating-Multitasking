package com.floating.multitasking.domain.overlay

enum class FloatingServiceState {
    STOPPED,
    STARTING,
    RUNNING,
    STOPPING,
}

/** Small lifecycle state model shared by the service and dashboard; it is not a persisted claim. */
class FloatingServiceStateMachine(initial: FloatingServiceState = FloatingServiceState.STOPPED) {
    var state: FloatingServiceState = initial
        private set

    fun onStartRequested() {
        if (state == FloatingServiceState.STOPPED || state == FloatingServiceState.STOPPING) {
            state = FloatingServiceState.STARTING
        }
    }

    fun onStarted() {
        state = FloatingServiceState.RUNNING
    }

    fun onStopRequested() {
        if (state != FloatingServiceState.STOPPED) state = FloatingServiceState.STOPPING
    }

    fun onStopped() {
        state = FloatingServiceState.STOPPED
    }
}
