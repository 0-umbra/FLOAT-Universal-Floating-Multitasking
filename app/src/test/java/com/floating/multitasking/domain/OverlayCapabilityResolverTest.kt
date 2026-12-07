package com.floating.multitasking.domain

import com.floating.multitasking.domain.overlay.OverlayCapability
import com.floating.multitasking.domain.overlay.OverlayCapabilityResolver
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayCapabilityResolverTest {
    @Test
    fun grantedSystemAppOpMeansOverlayAvailableEvenWithoutSettingsRoute() {
        assertEquals(
            OverlayCapability.OVERLAY_AVAILABLE,
            OverlayCapabilityResolver.resolve(canDrawOverlays = true, settingsRouteAvailable = false),
        )
    }

    @Test
    fun resolvableSettingsRouteWithNoGrantRequiresPermissionButDoesNotClaimItWasGranted() {
        assertEquals(
            OverlayCapability.OVERLAY_PERMISSION_REQUIRED,
            OverlayCapabilityResolver.resolve(canDrawOverlays = false, settingsRouteAvailable = true),
        )
    }

    @Test
    fun missingSettingsRouteMeansSupportedPermissionCannotBeRequestedThroughStandardUi() {
        assertEquals(
            OverlayCapability.OVERLAY_UNAVAILABLE,
            OverlayCapabilityResolver.resolve(canDrawOverlays = false, settingsRouteAvailable = false),
        )
    }

    @Test
    fun explicitUserReportThatControlIsMissingOverridesAnUnconfirmedSettingsRoute() {
        assertEquals(
            OverlayCapability.OVERLAY_UNAVAILABLE,
            OverlayCapabilityResolver.resolve(
                canDrawOverlays = false,
                settingsRouteAvailable = true,
                userReportedMissingControl = true,
            ),
        )
    }

    @Test
    fun failedRuntimeChecksRemainUnknownRatherThanAssumingGoEditionIsUnsupported() {
        assertEquals(
            OverlayCapability.OVERLAY_UNKNOWN,
            OverlayCapabilityResolver.resolve(canDrawOverlays = null, settingsRouteAvailable = null),
        )
        assertEquals(
            OverlayCapability.OVERLAY_UNKNOWN,
            OverlayCapabilityResolver.resolve(canDrawOverlays = false, settingsRouteAvailable = null),
        )
    }

    @Test
    fun platformWithoutOverlayPermissionModelIsUnavailable() {
        assertEquals(
            OverlayCapability.OVERLAY_UNAVAILABLE,
            OverlayCapabilityResolver.resolve(
                canDrawOverlays = false,
                settingsRouteAvailable = false,
                platformSupportsOverlayPermission = false,
            ),
        )
    }
}
