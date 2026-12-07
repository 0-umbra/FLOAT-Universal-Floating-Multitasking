package com.floating.multitasking.domain.diagnostics

/** A conservative interpretation of information exposed by public Android APIs. */
enum class DiagnosticStatus(val label: String) {
    SUPPORTED("SUPPORTED"),
    NOT_SUPPORTED("NOT SUPPORTED"),
    CONDITIONALLY_SUPPORTED("CONDITIONALLY SUPPORTED"),
    NOT_VERIFIED("NOT VERIFIED"),
}

data class CapabilityFinding(
    val title: String,
    val status: DiagnosticStatus,
    val reportedValue: String,
    val source: String,
    val proves: String,
    val unverified: String,
    val limitations: String,
)

/** Pure classification helpers so absence, missing metadata, and probe failures stay distinct. */
object MultitaskingDiagnosticClassifier {
    /** A Boolean is conclusive only when the public API returns normally. */
    fun featureStatus(readFeature: () -> Boolean?): DiagnosticStatus = when (safeRead(readFeature)) {
        true -> DiagnosticStatus.SUPPORTED
        false -> DiagnosticStatus.NOT_SUPPORTED
        null -> DiagnosticStatus.NOT_VERIFIED
    }

    /**
     * `null` means the package/activity lookup failed or did not return usable information.
     * An empty successful query is also not evidence that no installed application supports PiP.
     */
    fun declaredPipStatus(
        activityFlags: List<Boolean?>?,
        querySucceeded: Boolean,
    ): DiagnosticStatus {
        if (!querySucceeded || activityFlags == null || activityFlags.isEmpty()) {
            return DiagnosticStatus.NOT_VERIFIED
        }
        if (activityFlags.any { it == true }) return DiagnosticStatus.CONDITIONALLY_SUPPORTED
        if (activityFlags.any { it == null }) return DiagnosticStatus.NOT_VERIFIED
        return DiagnosticStatus.NOT_SUPPORTED
    }

    /** FLOAT itself can only be classified when its own ActivityInfo was obtained. */
    fun ownPipStatus(activityFlag: Boolean?): DiagnosticStatus = when (activityFlag) {
        true -> DiagnosticStatus.SUPPORTED
        false -> DiagnosticStatus.NOT_SUPPORTED
        null -> DiagnosticStatus.NOT_VERIFIED
    }

    /** Convert an unexpected exception/null result to unknown instead of asserting absence. */
    fun safeRead(read: () -> Boolean?): Boolean? = try {
        read()
    } catch (_: Exception) {
        null
    }
}
