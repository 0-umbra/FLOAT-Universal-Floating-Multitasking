package com.floating.multitasking.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.floating.multitasking.domain.model.FloatingPreferences
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPreferencesRepositoryTest {
    @Test
    fun writesAndReadsBubbleSettingsAndPositionAfterStoreRecreation() = runBlocking {
        val environment = PreferencesStoreTestEnvironment.create()
        try {
            var repository = FloatingPreferencesRepository(environment.dataStore)
            repository.setBubbleSize(72)
            repository.setBubbleOpacity(0.55f)
            repository.setBubblePosition(0.2f, 0.8f)
            repository.setEdgeSnapping(false)
            repository.setBubbleVisible(false)
            repository.setPanelWidth(340)

            environment.restart()
            repository = FloatingPreferencesRepository(environment.dataStore)
            val saved = repository.preferences.first()
            assertEquals(72, saved.bubbleSizeDp)
            assertEquals(0.55f, saved.bubbleOpacity, 0.001f)
            assertEquals(0.2f, saved.bubbleXRatio, 0.001f)
            assertEquals(0.8f, saved.bubbleYRatio, 0.001f)
            assertFalse(saved.edgeSnappingEnabled)
            assertFalse(saved.bubbleVisible)
            assertEquals(340, saved.panelWidthDp)
        } finally {
            environment.close()
        }
    }

    @Test
    fun clampsInvalidValuesAndResetReturnsPositionToDefault() = runBlocking {
        val environment = PreferencesStoreTestEnvironment.create()
        try {
            val repository = FloatingPreferencesRepository(environment.dataStore)
            repository.setBubbleSize(Int.MAX_VALUE)
            repository.setBubbleOpacity(-10f)
            repository.setBubblePosition(20f, -1f)
            repository.setPanelWidth(1)

            val clamped = repository.preferences.first()
            assertEquals(FloatingPreferences.MAX_BUBBLE_SIZE_DP, clamped.bubbleSizeDp)
            assertEquals(FloatingPreferences.MIN_BUBBLE_OPACITY, clamped.bubbleOpacity, 0f)
            assertEquals(1f, clamped.bubbleXRatio, 0f)
            assertEquals(0f, clamped.bubbleYRatio, 0f)
            assertEquals(FloatingPreferences.MIN_PANEL_WIDTH_DP, clamped.panelWidthDp)

            repository.resetBubblePosition()
            val reset = repository.preferences.first()
            assertTrue(reset.bubbleXRatio < 0f && reset.bubbleYRatio < 0f)
        } finally {
            environment.close()
        }
    }
}

private class PreferencesStoreTestEnvironment private constructor(
    private val directory: File,
) : AutoCloseable {
    private var scope: CoroutineScope = newScope()
    var dataStore: DataStore<Preferences> = newDataStore(scope, directory)
        private set

    fun restart() {
        scope.cancel()
        scope = newScope()
        dataStore = newDataStore(scope, directory)
    }

    override fun close() {
        scope.cancel()
        directory.deleteRecursively()
    }

    companion object {
        fun create() = PreferencesStoreTestEnvironment(Files.createTempDirectory("float-overlay-prefs").toFile())
        private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private fun newDataStore(scope: CoroutineScope, directory: File): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { File(directory, "test.preferences_pb") })
    }
}
