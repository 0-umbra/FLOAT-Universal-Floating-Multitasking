package com.floating.multitasking.services

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.floating.multitasking.domain.overlay.FloatingServiceState
import com.floating.multitasking.domain.overlay.FloatingServiceStateMachine
import com.floating.multitasking.permissions.OverlayPermissionChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FloatingServiceController {
    private val stateMachine = FloatingServiceStateMachine()
    private val mutableState = MutableStateFlow(stateMachine.state)
    val state: StateFlow<FloatingServiceState> = mutableState.asStateFlow()

    fun start(context: Context): StartFloatingResult {
        if (!OverlayPermissionChecker.isGranted(context)) return StartFloatingResult.OVERLAY_PERMISSION_REQUIRED
        if (isRunning(context)) return StartFloatingResult.ALREADY_RUNNING
        stateMachine.onStartRequested()
        publishState()
        return try {
            ContextCompat.startForegroundService(
                context.applicationContext,
                Intent(context, FloatingOverlayService::class.java).setAction(FloatingOverlayService.ACTION_START),
            )
            StartFloatingResult.START_REQUESTED
        } catch (_: SecurityException) {
            stateMachine.onStopped()
            publishState()
            StartFloatingResult.START_NOT_ALLOWED
        } catch (_: IllegalStateException) {
            stateMachine.onStopped()
            publishState()
            StartFloatingResult.START_NOT_ALLOWED
        }
    }

    fun stop(context: Context) {
        if (isRunning(context)) {
            stateMachine.onStopRequested()
            publishState()
        }
        context.applicationContext.stopService(Intent(context, FloatingOverlayService::class.java))
        if (!isRunning(context)) {
            stateMachine.onStopped()
            publishState()
        }
    }

    fun hideBubble(context: Context) = sendCommand(context, FloatingOverlayService.ACTION_HIDE_BUBBLE)

    fun showBubble(context: Context) = sendCommand(context, FloatingOverlayService.ACTION_SHOW_BUBBLE)

    fun openPanel(context: Context) = sendCommand(context, FloatingOverlayService.ACTION_OPEN_PANEL)

    fun isRunning(context: Context): Boolean {
        @Suppress("DEPRECATION")
        val serviceRunning = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
            .getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == FloatingOverlayService::class.java.name }
        if (serviceRunning) stateMachine.onStarted() else stateMachine.onStopped()
        publishState()
        return serviceRunning
    }

    internal fun markStarting() {
        stateMachine.onStartRequested()
        publishState()
    }

    internal fun markRunning() {
        stateMachine.onStarted()
        publishState()
    }

    internal fun markStopping() {
        stateMachine.onStopRequested()
        publishState()
    }

    internal fun markStopped() {
        stateMachine.onStopped()
        publishState()
    }

    private fun publishState() {
        mutableState.value = stateMachine.state
    }

    private fun sendCommand(context: Context, action: String) {
        if (!isRunning(context)) return
        context.startService(Intent(context, FloatingOverlayService::class.java).setAction(action))
    }
}

enum class StartFloatingResult {
    START_REQUESTED,
    ALREADY_RUNNING,
    OVERLAY_PERMISSION_REQUIRED,
    START_NOT_ALLOWED,
}
