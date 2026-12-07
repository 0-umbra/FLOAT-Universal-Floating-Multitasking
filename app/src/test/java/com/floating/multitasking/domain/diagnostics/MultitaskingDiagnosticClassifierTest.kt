package com.floating.multitasking.domain.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test

class MultitaskingDiagnosticClassifierTest {
    @Test
    fun `supported feature reported by public API is supported`() {
        assertEquals(DiagnosticStatus.SUPPORTED, MultitaskingDiagnosticClassifier.featureStatus { true })
    }

    @Test
    fun `explicitly absent feature reported by public API is not supported`() {
        assertEquals(DiagnosticStatus.NOT_SUPPORTED, MultitaskingDiagnosticClassifier.featureStatus { false })
    }

    @Test
    fun `API unavailable result is not verified`() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, MultitaskingDiagnosticClassifier.featureStatus { null })
    }

    @Test
    fun `missing package activity metadata is not verified`() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, MultitaskingDiagnosticClassifier.ownPipStatus(null))
    }

    @Test
    fun `known FLOAT manifest declaration is classified accurately`() {
        assertEquals(DiagnosticStatus.SUPPORTED, MultitaskingDiagnosticClassifier.ownPipStatus(true))
        assertEquals(DiagnosticStatus.NOT_SUPPORTED, MultitaskingDiagnosticClassifier.ownPipStatus(false))
    }

    @Test
    fun `package manager exception is not interpreted as an absent feature`() {
        assertEquals(
            DiagnosticStatus.NOT_VERIFIED,
            MultitaskingDiagnosticClassifier.featureStatus { throw SecurityException("PackageManager unavailable") },
        )
    }

    @Test
    fun `unexpected null feature result remains not verified`() {
        assertEquals(DiagnosticStatus.NOT_VERIFIED, MultitaskingDiagnosticClassifier.featureStatus { null })
    }

    @Test
    fun `safe read converts unexpected runtime exception into unavailable value`() {
        assertEquals(null, MultitaskingDiagnosticClassifier.safeRead { throw IllegalStateException("unexpected") })
    }
}
