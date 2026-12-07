package com.floating.multitasking.domain.model

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null,
)

data class RecentApp(
    val packageName: String,
    val label: String,
    val launchedAtMillis: Long,
)

enum class AppSortOrder {
    ALPHABETICAL_ASCENDING,
    ALPHABETICAL_DESCENDING,
    RECENTLY_LAUNCHED,
    FAVORITES_FIRST,
}

enum class AppDrawerLayout {
    GRID,
    LIST,
}
