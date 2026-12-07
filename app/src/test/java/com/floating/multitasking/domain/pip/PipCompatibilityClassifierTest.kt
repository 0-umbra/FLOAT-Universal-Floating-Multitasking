package com.floating.multitasking.domain.pip

import org.junit.Assert.assertEquals
import org.junit.Test

class PipCompatibilityClassifierTest {
    @Test
    fun reportsUnsupportedBelowAndroidO() {
        assertEquals(
            PipCompatibility.UNSUPPORTED_ON_DEVICE,
            PipCompatibilityClassifier.classify(25, listOf(true)),
        )
    }

    @Test
    fun reportsSupportedWhenAnyLaunchableActivityDeclaresPip() {
        assertEquals(
            PipCompatibility.NATIVE_PIP_SUPPORTED,
            PipCompatibilityClassifier.classify(33, listOf(false, true)),
        )
    }

    @Test
    fun reportsUnavailableOnlyWhenAllInspectedActivitiesAreNegative() {
        assertEquals(
            PipCompatibility.NATIVE_PIP_NOT_AVAILABLE,
            PipCompatibilityClassifier.classify(33, listOf(false, false)),
        )
    }

    @Test
    fun keepsMissingOrInconclusiveMetadataUnknown() {
        assertEquals(
            PipCompatibility.UNKNOWN,
            PipCompatibilityClassifier.classify(33, emptyList()),
        )
        assertEquals(
            PipCompatibility.UNKNOWN,
            PipCompatibilityClassifier.classify(33, listOf(false, null)),
        )
    }
}
