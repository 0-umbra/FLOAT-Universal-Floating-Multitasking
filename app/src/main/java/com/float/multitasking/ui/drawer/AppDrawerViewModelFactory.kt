package com.float.multitasking.ui.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.float.multitasking.domain.repository.FavoritesRepository
import com.float.multitasking.domain.repository.InstalledAppsRepository
import com.float.multitasking.domain.repository.RecentAppsRepository

class AppDrawerViewModelFactory(
    private val installedAppsRepository: InstalledAppsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val recentAppsRepository: RecentAppsRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppDrawerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AppDrawerViewModel(
                installedAppsRepository,
                favoritesRepository,
                recentAppsRepository,
            ) as T
        }
        error("Unsupported ViewModel class: ${modelClass.name}")
    }
}
