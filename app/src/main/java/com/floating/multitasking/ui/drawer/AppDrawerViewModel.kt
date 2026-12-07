package com.floating.multitasking.ui.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floating.multitasking.domain.AppDrawerRules
import com.floating.multitasking.domain.model.AppDrawerLayout
import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.model.AppSortOrder
import com.floating.multitasking.domain.model.RecentApp
import com.floating.multitasking.domain.repository.FavoritesRepository
import com.floating.multitasking.domain.repository.InstalledAppsRepository
import com.floating.multitasking.domain.repository.RecentAppsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class DrawerContent(
    val apps: List<AppInfo>,
    val favorites: Set<String>,
    val recentLaunches: List<RecentApp>,
)

private data class DisplayPreferences(
    val query: String,
    val sortOrder: AppSortOrder,
    val layout: AppDrawerLayout,
    val isLoading: Boolean,
    val errorMessage: String?,
)

data class AppDrawerUiState(
    val query: String = "",
    val apps: List<AppInfo> = emptyList(),
    val totalAppCount: Int = 0,
    val favoriteApps: List<AppInfo> = emptyList(),
    val recentApps: List<AppInfo> = emptyList(),
    val favoritePackageNames: Set<String> = emptySet(),
    val sortOrder: AppSortOrder = AppSortOrder.ALPHABETICAL_ASCENDING,
    val layout: AppDrawerLayout = AppDrawerLayout.GRID,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

class AppDrawerViewModel(
    private val installedAppsRepository: InstalledAppsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val recentAppsRepository: RecentAppsRepository,
) : ViewModel() {
    private val installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    private val favoritePackageNames = MutableStateFlow<Set<String>>(emptySet())
    private val recentLaunches = MutableStateFlow<List<RecentApp>>(emptyList())
    private val query = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(AppSortOrder.ALPHABETICAL_ASCENDING)
    private val layout = MutableStateFlow(AppDrawerLayout.GRID)
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val mutableMessages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages = mutableMessages.asSharedFlow()

    private val content = combine(installedApps, favoritePackageNames, recentLaunches) { apps, favorites, recents ->
        DrawerContent(apps, favorites, recents)
    }
    private val displayPreferences = combine(query, sortOrder, layout, isLoading, errorMessage) { q, sort, view, loading, error ->
        DisplayPreferences(q, sort, view, loading, error)
    }

    val uiState = combine(content, displayPreferences) { drawer, preferences ->
        val launchTimes = drawer.recentLaunches.associate { it.packageName to it.launchedAtMillis }
        AppDrawerUiState(
            query = preferences.query,
            apps = AppDrawerRules.filterAndSort(
                apps = drawer.apps,
                query = preferences.query,
                favoritePackageNames = drawer.favorites,
                launchedAtMillis = launchTimes,
                sortOrder = preferences.sortOrder,
            ),
            totalAppCount = drawer.apps.size,
            favoriteApps = drawer.apps.filter { it.packageName in drawer.favorites }
                .sortedWith(
                    compareBy<AppInfo, String>(String.CASE_INSENSITIVE_ORDER) { app -> app.label }
                        .thenBy(AppInfo::packageName),
                ),
            recentApps = drawer.recentLaunches.mapNotNull { recent ->
                drawer.apps.firstOrNull { it.packageName == recent.packageName }
            }.distinctBy(AppInfo::packageName).take(8),
            favoritePackageNames = drawer.favorites,
            sortOrder = preferences.sortOrder,
            layout = preferences.layout,
            isLoading = preferences.isLoading,
            errorMessage = preferences.errorMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppDrawerUiState())

    init {
        observeFavorites()
        observeRecentApps()
        refreshApps()
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSortOrder(value: AppSortOrder) {
        sortOrder.value = value
    }

    fun toggleLayout() {
        layout.value = if (layout.value == AppDrawerLayout.GRID) AppDrawerLayout.LIST else AppDrawerLayout.GRID
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            try {
                installedApps.value = withContext(Dispatchers.IO) {
                    installedAppsRepository.loadLaunchableApps()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                errorMessage.value = "Could not load installed apps. Check package visibility and try again."
            } finally {
                isLoading.value = false
            }
        }
    }

    fun setFavorite(app: AppInfo, favorite: Boolean) {
        viewModelScope.launch {
            try {
                favoritesRepository.setFavorite(app.packageName, favorite)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableMessages.emit("Could not save favorite. Please try again.")
            }
        }
    }

    fun launch(app: AppInfo) {
        viewModelScope.launch {
            when (installedAppsRepository.launchApp(app.packageName)) {
                AppLaunchResult.Started -> {
                    try {
                        recentAppsRepository.recordLaunch(
                            RecentApp(app.packageName, app.label, System.currentTimeMillis()),
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        mutableMessages.emit("App opened, but FLOAT could not save recent history.")
                    }
                }
                AppLaunchResult.MissingLaunchIntent -> {
                    mutableMessages.emit("No launch intent is available for ${app.label}.")
                }
                AppLaunchResult.Unavailable -> {
                    mutableMessages.emit("${app.label} is unavailable or was disabled.")
                    refreshApps()
                }
            }
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            try {
                recentAppsRepository.clearHistory()
                mutableMessages.emit("Recent launches cleared.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableMessages.emit("Could not clear recent history.")
            }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            try {
                favoritesRepository.favoritePackageNames.collect { favoritePackageNames.value = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                errorMessage.value = "Could not read saved favorites."
            }
        }
    }

    private fun observeRecentApps() {
        viewModelScope.launch {
            try {
                recentAppsRepository.recentApps.collect { recentLaunches.value = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                errorMessage.value = "Could not read recent launch history."
            }
        }
    }
}
