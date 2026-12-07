package com.floating.multitasking.domain.repository

import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.model.RecentApp
import kotlinx.coroutines.flow.Flow

interface InstalledAppsRepository {
    suspend fun loadLaunchableApps(): List<AppInfo>
    suspend fun launchApp(packageName: String): AppLaunchResult
}

interface FavoritesRepository {
    val favoritePackageNames: Flow<Set<String>>
    suspend fun setFavorite(packageName: String, favorite: Boolean)
}

interface RecentAppsRepository {
    val recentApps: Flow<List<RecentApp>>
    suspend fun recordLaunch(app: RecentApp)
    suspend fun clearHistory()
}
