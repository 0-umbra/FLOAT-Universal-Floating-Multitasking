package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppLaunchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AppLaunchCoordinatorTest {
    @Test
    fun missingLaunchIntentIsReportedAndNeverStartsAnActivity() {
        var activityStarted = false
        val coordinator = AppLaunchCoordinator<String>(
            resolveLaunchIntent = { null },
            startActivity = { activityStarted = true },
        )

        assertEquals(AppLaunchResult.MissingLaunchIntent, coordinator.launch("com.example.missing"))
        assertFalse(activityStarted)
    }

    @Test
    fun resolvedIntentUsesTheNormalActivityStarter() {
        var startedIntent: String? = null
        val coordinator = AppLaunchCoordinator(
            resolveLaunchIntent = { "launch-intent:$it" },
            startActivity = { startedIntent = it },
        )

        assertEquals(AppLaunchResult.Started, coordinator.launch("com.example.app"))
        assertEquals("launch-intent:com.example.app", startedIntent)
    }
}
