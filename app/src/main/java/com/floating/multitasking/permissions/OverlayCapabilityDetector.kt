package com.floating.multitasking.permissions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.floating.multitasking.domain.overlay.OverlayCapability
import com.floating.multitasking.domain.overlay.OverlayCapabilityResolver

data class OverlayCapabilitySnapshot(
    val capability: OverlayCapability,
    val canDrawOverlays: Boolean?,
    val settingsRouteAvailable: Boolean?,
    val settingsActionPreviouslyOpened: Boolean,
)

class OverlayCapabilityDetector(
    private val context: Context,
    private val userReportedMissingControl: Boolean = false,
    private val settingsActionPreviouslyOpened: Boolean = false,
) {
    fun detect(): OverlayCapability = detectSnapshot().capability

    fun detectSnapshot(): OverlayCapabilitySnapshot {
        val platformSupports = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        var canDraw: Boolean? = if (platformSupports) null else false
        var settingsRoute: Boolean? = if (platformSupports) null else false
        if (platformSupports) {
            canDraw = try {
                Settings.canDrawOverlays(context)
            } catch (_: SecurityException) {
                null
            } catch (_: RuntimeException) {
                null
            }
            settingsRoute = try {
                context.packageManager.resolveActivity(
                    overlaySettingsIntent(context),
                    PackageManager.MATCH_DEFAULT_ONLY,
                ) != null
            } catch (_: SecurityException) {
                null
            } catch (_: RuntimeException) {
                null
            }
        }
        val capability = OverlayCapabilityResolver.resolve(
            canDrawOverlays = canDraw,
            settingsRouteAvailable = if (settingsRoute == true || settingsActionPreviouslyOpened) true else settingsRoute,
            userReportedMissingControl = userReportedMissingControl,
            platformSupportsOverlayPermission = platformSupports,
        )
        return OverlayCapabilitySnapshot(capability, canDraw, settingsRoute, settingsActionPreviouslyOpened)
    }

    companion object {
        fun overlaySettingsIntent(context: Context): Intent =
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
    }
}
