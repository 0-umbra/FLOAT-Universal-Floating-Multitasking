package com.floating.multitasking.domain.overlay

enum class OverlayPermissionState {
    GRANTED,
    NOT_GRANTED;

    companion object {
        fun fromCanDrawOverlays(granted: Boolean): OverlayPermissionState =
            if (granted) GRANTED else NOT_GRANTED
    }
}
