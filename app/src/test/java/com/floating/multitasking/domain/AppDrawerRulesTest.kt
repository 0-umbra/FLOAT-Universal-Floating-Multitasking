package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppSortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class AppDrawerRulesTest {
    private val apps = listOf(
        AppInfo("com.example.zulu", "Zulu"),
        AppInfo("com.example.alpha", "Alpha"),
        AppInfo("com.example.beta", "Beta"),
    )

    @Test
    fun filtersByCaseInsensitiveAppNameAndPackageName() {
        assertEquals(
            listOf("com.example.beta"),
            AppDrawerRules.filterAndSort(
                apps, "  bEtA ", emptySet(), emptyMap(), AppSortOrder.ALPHABETICAL_ASCENDING,
            ).map(AppInfo::packageName),
        )
        assertEquals(
            listOf("com.example.zulu"),
            AppDrawerRules.filterAndSort(
                apps, "EXAMPLE.ZUL", emptySet(), emptyMap(), AppSortOrder.ALPHABETICAL_ASCENDING,
            ).map(AppInfo::packageName),
        )
    }

    @Test
    fun sortsAlphabeticallyAscendingAndDescending() {
        val ascending = AppDrawerRules.filterAndSort(
            apps, "", emptySet(), emptyMap(), AppSortOrder.ALPHABETICAL_ASCENDING,
        )
        val descending = AppDrawerRules.filterAndSort(
            apps, "", emptySet(), emptyMap(), AppSortOrder.ALPHABETICAL_DESCENDING,
        )
        assertEquals(listOf("Alpha", "Beta", "Zulu"), ascending.map(AppInfo::label))
        assertEquals(listOf("Zulu", "Beta", "Alpha"), descending.map(AppInfo::label))
    }

    @Test
    fun sortsFavoritesFirstAndMostRecentlyLaunchedFirst() {
        val favoriteFirst = AppDrawerRules.filterAndSort(
            apps,
            "",
            setOf("com.example.beta"),
            emptyMap(),
            AppSortOrder.FAVORITES_FIRST,
        )
        assertEquals("Beta", favoriteFirst.first().label)

        val recentFirst = AppDrawerRules.filterAndSort(
            apps,
            "",
            emptySet(),
            mapOf("com.example.zulu" to 10L, "com.example.beta" to 20L),
            AppSortOrder.RECENTLY_LAUNCHED,
        )
        assertEquals(listOf("Beta", "Zulu", "Alpha"), recentFirst.map(AppInfo::label))
    }
}
