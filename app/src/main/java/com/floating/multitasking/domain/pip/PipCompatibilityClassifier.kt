package com.floating.multitasking.domain.pip

/** Per-app metadata finding, not a promise that FLOAT can invoke the app's PiP transition. */
enum class PipCompatibility {
    NATIVE_PIP_SUPPORTED,
    UNKNOWN,
    NATIVE_PIP_NOT_AVAILABLE,
    UNSUPPORTED_ON_DEVICE,
}

/**
 * Classifies public metadata gathered for a target app's launchable activities.
 * `null` means Android did not expose a conclusive PiP flag for that activity.
 */
object PipCompatibilityClassifier {
    const val MINIMUM_PIP_API = 26

    fun classify(deviceApi: Int, activityPipFlags: Collection<Boolean?>): PipCompatibility {
        if (deviceApi < MINIMUM_PIP_API) return PipCompatibility.UNSUPPORTED_ON_DEVICE
        if (activityPipFlags.any { it == true }) return PipCompatibility.NATIVE_PIP_SUPPORTED
        if (activityPipFlags.isNotEmpty() && activityPipFlags.all { it == false }) {
            return PipCompatibility.NATIVE_PIP_NOT_AVAILABLE
        }
        return PipCompatibility.UNKNOWN
    }
}
