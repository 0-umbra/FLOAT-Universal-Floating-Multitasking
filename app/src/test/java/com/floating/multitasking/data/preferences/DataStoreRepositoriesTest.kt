package com.floating.multitasking.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.floating.multitasking.domain.model.RecentApp
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreRepositoriesTest {
    @Test
    fun favoritesCanBeAddedRemovedAndReadFromDataStore() = runBlocking {
        val environment = TestDataStoreEnvironment.create()
        try {
            val repository = DataStoreFavoritesRepository(environment.dataStore)
            repository.setFavorite("com.example.notes", true)
            repository.setFavorite("com.example.camera", true)
            assertEquals(setOf("com.example.notes", "com.example.camera"), repository.favoritePackageNames.first())

            repository.setFavorite("com.example.notes", false)
            assertEquals(setOf("com.example.camera"), repository.favoritePackageNames.first())
        } finally {
            environment.close()
        }
    }

    @Test
    fun favoritesSurviveDataStoreRecreation() = runBlocking {
        val environment = TestDataStoreEnvironment.create()
        try {
            DataStoreFavoritesRepository(environment.dataStore)
                .setFavorite("com.example.reader", true)
            environment.restart()
            assertEquals(
                setOf("com.example.reader"),
                DataStoreFavoritesRepository(environment.dataStore).favoritePackageNames.first(),
            )
        } finally {
            environment.close()
        }
    }

    @Test
    fun recentLaunchesAreRecordedUpdatedAndCleared() = runBlocking {
        val environment = TestDataStoreEnvironment.create()
        try {
            val repository = DataStoreRecentAppsRepository(environment.dataStore)
            repository.recordLaunch(RecentApp("com.example.mail", "Mail", 100L))
            repository.recordLaunch(RecentApp("com.example.maps", "Maps", 200L))
            repository.recordLaunch(RecentApp("com.example.mail", "Mail & Notes", 300L))

            assertEquals(
                listOf(
                    RecentApp("com.example.mail", "Mail & Notes", 300L),
                    RecentApp("com.example.maps", "Maps", 200L),
                ),
                repository.recentApps.first(),
            )
            repository.clearHistory()
            assertEquals(emptyList<RecentApp>(), repository.recentApps.first())
        } finally {
            environment.close()
        }
    }
}

private class TestDataStoreEnvironment private constructor(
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
        fun create() = TestDataStoreEnvironment(Files.createTempDirectory("float-datastore-test").toFile())

        private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun newDataStore(scope: CoroutineScope, directory: File): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(directory, "test.preferences_pb") },
            )
    }
}
