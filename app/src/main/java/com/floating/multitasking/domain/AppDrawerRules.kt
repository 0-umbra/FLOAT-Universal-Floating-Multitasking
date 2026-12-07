package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppSortOrder
import java.util.Locale

object AppDrawerRules {
    private val alphabetical = compareBy<AppInfo, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
        .thenBy { it.packageName }

    fun filterAndSort(
        apps: List<AppInfo>,
        query: String,
        favoritePackageNames: Set<String>,
        launchedAtMillis: Map<String, Long>,
        sortOrder: AppSortOrder,
    ): List<AppInfo> {
        val needle = query.trim().lowercase(Locale.ROOT)
        val matching = if (needle.isEmpty()) apps else apps.filter { app ->
            app.label.lowercase(Locale.ROOT).contains(needle) ||
                app.packageName.lowercase(Locale.ROOT).contains(needle)
        }

        return when (sortOrder) {
            AppSortOrder.ALPHABETICAL_ASCENDING -> matching.sortedWith(alphabetical)
            AppSortOrder.ALPHABETICAL_DESCENDING -> matching.sortedWith(alphabetical.reversed())
            AppSortOrder.RECENTLY_LAUNCHED -> matching.sortedWith(
                compareByDescending<AppInfo> { launchedAtMillis[it.packageName] ?: Long.MIN_VALUE }
                    .then(alphabetical),
            )
            AppSortOrder.FAVORITES_FIRST -> matching.sortedWith(
                compareByDescending<AppInfo> { it.packageName in favoritePackageNames }
                    .then(alphabetical),
            )
        }
    }
}
