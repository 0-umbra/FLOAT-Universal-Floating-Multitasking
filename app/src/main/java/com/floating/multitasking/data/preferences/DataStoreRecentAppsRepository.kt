package com.floating.multitasking.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.floating.multitasking.domain.model.RecentApp
import com.floating.multitasking.domain.repository.RecentAppsRepository
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreRecentAppsRepository(
    private val dataStore: DataStore<Preferences>,
    private val maxHistorySize: Int = 50,
) : RecentAppsRepository {
    override val recentApps: Flow<List<RecentApp>> = dataStore.data.map { preferences ->
        RecentAppsCodec.decode(preferences[RECENTS_KEY].orEmpty())
    }

    override suspend fun recordLaunch(app: RecentApp) {
        if (app.packageName.isBlank()) return
        dataStore.edit { preferences ->
            val updated = RecentAppsCodec.decode(preferences[RECENTS_KEY].orEmpty())
                .filterNot { it.packageName == app.packageName }
                .plus(app)
                .sortedByDescending(RecentApp::launchedAtMillis)
                .take(maxHistorySize.coerceAtLeast(1))
            preferences[RECENTS_KEY] = RecentAppsCodec.encode(updated)
        }
    }

    override suspend fun clearHistory() {
        dataStore.edit { it.remove(RECENTS_KEY) }
    }

    private companion object {
        val RECENTS_KEY = stringPreferencesKey("recent_launches")
    }
}

/** Small versioned-by-shape, local-only encoding that safely handles Unicode labels and delimiters. */
internal object RecentAppsCodec {
    private const val FIELD_SEPARATOR = '|'

    fun encode(apps: List<RecentApp>): String = apps.joinToString("\n") { app ->
        listOf(
            encodeField(app.packageName),
            app.launchedAtMillis.toString(),
            encodeField(app.label),
        ).joinToString(FIELD_SEPARATOR.toString())
    }

    fun decode(value: String): List<RecentApp> = value.lineSequence()
        .mapNotNull { line ->
            val fields = line.split(FIELD_SEPARATOR)
            if (fields.size != 3) return@mapNotNull null
            val timestamp = fields[1].toLongOrNull() ?: return@mapNotNull null
            val packageName = decodeField(fields[0]) ?: return@mapNotNull null
            val label = decodeField(fields[2]) ?: return@mapNotNull null
            if (packageName.isBlank()) null else RecentApp(packageName, label, timestamp)
        }
        .sortedByDescending(RecentApp::launchedAtMillis)
        .toList()

    private fun encodeField(value: String): String = Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decodeField(value: String): String? = runCatching {
        String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
    }.getOrNull()
}
