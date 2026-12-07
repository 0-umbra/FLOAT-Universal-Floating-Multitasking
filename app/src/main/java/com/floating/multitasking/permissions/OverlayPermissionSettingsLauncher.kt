package com.floating.multitasking.permissions

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager

object OverlayPermissionSettingsLauncher {
    fun open(activity: Activity): OverlaySettingsLaunchResult {
        val intent = OverlayCapabilityDetector.overlaySettingsIntent(activity)
        return try {
            // Query first for diagnostic parity with the capability detector, but still attempt the
            // package-scoped action: some OEM Settings handlers are not returned by resolution.
            activity.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            activity.startActivity(intent)
            OverlaySettingsLaunchResult.OPENED
        } catch (_: ActivityNotFoundException) {
            OverlaySettingsLaunchResult.NO_SETTINGS_ACTIVITY
        } catch (_: SecurityException) {
            OverlaySettingsLaunchResult.SECURITY_DENIED
        } catch (_: RuntimeException) {
            OverlaySettingsLaunchResult.FAILED
        }
    }
}

enum class OverlaySettingsLaunchResult {
    OPENED,
    NO_SETTINGS_ACTIVITY,
    SECURITY_DENIED,
    FAILED,
}
