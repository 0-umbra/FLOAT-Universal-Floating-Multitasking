package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppLaunchResult

/** Keeps a missing normal launch intent explicit and independently testable. */
class AppLaunchCoordinator<T>(
    private val resolveLaunchIntent: (String) -> T?,
    private val startActivity: (T) -> Unit,
) {
    fun launch(packageName: String): AppLaunchResult {
        val intent = resolveLaunchIntent(packageName) ?: return AppLaunchResult.MissingLaunchIntent
        return runCatching { startActivity(intent) }
            .fold(
                onSuccess = { AppLaunchResult.Started },
                onFailure = { AppLaunchResult.Unavailable },
            )
    }
}
