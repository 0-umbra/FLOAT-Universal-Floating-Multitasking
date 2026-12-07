package com.floating.multitasking.permissions

import android.content.Context
import android.provider.Settings
import com.floating.multitasking.domain.overlay.OverlayPermissionState

object OverlayPermissionChecker {
    fun state(context: Context): OverlayPermissionState =
        OverlayPermissionState.fromCanDrawOverlays(Settings.canDrawOverlays(context))

    fun isGranted(context: Context): Boolean = state(context) == OverlayPermissionState.GRANTED
}
