package com.floating.multitasking.domain.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test

class MultitaskingDiagnosticClassifierTest {
    @Test
    fun `feature flag true reports supported`() {
        assertEquals(DiagnosticStatus.SUPPORTED, MultitaskingDiagnosticClassifier.featureStatus { true })
    }

    @Test
    fun `explicitly absent feature reports not supported`() {
        assertEquals(DiagnosticStatus.NOT_SUPPORTED, MultitaskingDiagnosticClassifier.featureStatus { false })
    }

    @Test
    fun `unavailable API result remains not verified`() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, MultitaskingDiagnosticClassifier.featureStatus { null })
    }

    @Test
    fun `feature query exception remains not verified`() {
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.featureStatus { throw SecurityException("PackageManager unavailable") },
        )
    }

    @Test
    fun `missing FLOAT activity package metadata remains not verified`() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, MultitaskingDiagnosticClassifier.ownPipStatus(null))
    }

    @Test
    fun `FLOAT activity flag is classified only from returned metadata`() {
        assertEquals(DiagnosticStatus.SUPPORTED, MultitaskingDiagnosticClassifier.ownPipStatus(true))
        assertEquals(DiagnosticStatus.NOT_SUPPORTED, MultitaskingDiagnosticClassifier.ownPipStatus(false))
    }

    @Test
    fun `successful app scan finds conditional PiP declaration`() {
        assertEquals(
            DiagnosticStatus.CONDITIONALLY_SUPPORTED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(listOf(false, true), querySucceeded = true),
        )
    }

    @Test
    fun `successful complete app scan with no declarations reports not supported in scanned scope`() {
        assertEquals(
            DiagnosticStatus.NOT_SUPPORTED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(listOf(false, false), querySucceeded = true),
        )
    }

    @Test
    fun `failed package query does not infer unsupported`() {
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(listOf(false), querySucceeded = false),
        )
    }

    @Test
    fun `missing package activity information does not infer unsupported`() {
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(null, querySucceeded = true),
        )
    }

    @Test
    fun `empty or unexpected activity metadata remains not verified`() {
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(emptyList(), querySucceeded = true),
        )
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.declaredPipStatus(listOf(false, null), querySucceeded = true),
        )
    }

    @Test
    fun `safe read converts unexpected runtime exception into unavailable value`() {
        assertEquals(null, MultitaskingDiagnosticClassifier.safeRead { throw IllegalStateException("unexpected") })
    }
}
