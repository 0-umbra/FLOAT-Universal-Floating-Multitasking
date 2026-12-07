package com.float.multitasking.domain.model

sealed interface AppLaunchResult {
    data object Started : AppLaunchResult
    data object MissingLaunchIntent : AppLaunchResult
    data object Unavailable : AppLaunchResult
}
