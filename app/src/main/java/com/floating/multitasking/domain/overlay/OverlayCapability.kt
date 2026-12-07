package com.floating.multitasking.domain.overlay

/** Runtime state is based on Android's overlay app-op and standard settings route. */
enum class OverlayCapability {
    OVERLAY_AVAILABLE,
    OVERLAY_PERMISSION_REQUIRED,
    OVERLAY_UNAVAILABLE,
    OVERLAY_UNKNOWN,
}

object OverlayCapabilityResolver {
    fun resolve(
        canDrawOverlays: Boolean?,
        settingsRouteAvailable: Boolean?,
        userReportedMissingControl: Boolean = false,
        platformSupportsOverlayPermission: Boolean = true,
    ): OverlayCapability = when {
        !platformSupportsOverlayPermission -> OverlayCapability.OVERLAY_UNAVAILABLE
        canDrawOverlays == true -> OverlayCapability.OVERLAY_AVAILABLE
        userReportedMissingControl -> OverlayCapability.OVERLAY_UNAVAILABLE
        canDrawOverlays == null || settingsRouteAvailable == null -> OverlayCapability.OVERLAY_UNKNOWN
        !settingsRouteAvailable -> OverlayCapability.OVERLAY_UNAVAILABLE
        else -> OverlayCapability.OVERLAY_PERMISSION_REQUIRED
    }
}
