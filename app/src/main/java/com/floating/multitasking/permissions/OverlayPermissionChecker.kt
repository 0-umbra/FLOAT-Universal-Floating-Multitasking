package com.floating.multitasking.permissions

import android.content.Context
import android.provider.Settings
import com.floating.multitasking.domain.overlay.OverlayPermissionState

object OverlayPermissionChecker {
    fun state(context: Context): OverlayPermissionState =
        OverlayPermissionState.fromCanDrawOverlays(isGranted(context))

    fun isGranted(context: Context): Boolean = try {
        Settings.canDrawOverlays(context)
    } catch (_: SecurityException) {
        false
    } catch (_: RuntimeException) {
        false
    }
}
