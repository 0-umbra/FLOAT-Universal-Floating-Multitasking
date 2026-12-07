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

    /** FLOAT's own manifest declaration is known; null means its package metadata was unavailable. */
    fun ownPipStatus(activityDeclaration: Boolean?): DiagnosticStatus = when (activityDeclaration) {
        true -> DiagnosticStatus.SUPPORTED
        false -> DiagnosticStatus.NOT_SUPPORTED
        null -> DiagnosticStatus.NOT_VERIFIED
    }

    /** Convert exceptions/unexpected null API results to unknown rather than asserting absence. */
    fun safeRead(read: () -> Boolean?): Boolean? = try {
        read()
    } catch (_: Exception) {
        null
    }
}
