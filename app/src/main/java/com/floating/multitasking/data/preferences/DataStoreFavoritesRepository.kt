package com.floating.multitasking.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.floating.multitasking.domain.repository.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreFavoritesRepository(
    private val dataStore: DataStore<Preferences>,
) : FavoritesRepository {
    override val favoritePackageNames: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[FAVORITES_KEY].orEmpty()
    }

    override suspend fun setFavorite(packageName: String, favorite: Boolean) {
        if (packageName.isBlank()) return
        dataStore.edit { preferences ->
            val favorites = preferences[FAVORITES_KEY].orEmpty().toMutableSet()
            if (favorite) favorites.add(packageName) else favorites.remove(packageName)
            if (favorites.isEmpty()) preferences.remove(FAVORITES_KEY)
            else preferences[FAVORITES_KEY] = favorites
        }
    }

    private companion object {
        val FAVORITES_KEY = stringSetPreferencesKey("favorite_package_names")
    }
}
