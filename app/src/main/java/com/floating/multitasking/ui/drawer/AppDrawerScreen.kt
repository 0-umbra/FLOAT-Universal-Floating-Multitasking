package com.floating.multitasking.ui.drawer

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import com.floating.multitasking.domain.model.AppDrawerLayout
import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppSortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawerScreen(
    viewModel: AppDrawerViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("App drawer", fontWeight = FontWeight.SemiBold)
                        Text("${state.totalAppCount} launchable apps", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("‹  FLOAT") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            AppSearchBar(value = state.query, onValueChange = viewModel::setQuery)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SortingControl(
                    selected = state.sortOrder,
                    onSelect = viewModel::setSortOrder,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::toggleLayout) {
                    Text(if (state.layout == AppDrawerLayout.GRID) "▦ Grid" else "☷ List")
                }
                TextButton(onClick = viewModel::refreshApps) { Text("Refresh") }
            }

            state.errorMessage?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = viewModel::refreshApps) { Text("Retry") }
                    }
                }
            }

            when {
                state.isLoading && state.totalAppCount == 0 -> LoadingState(Modifier.weight(1f))
                state.totalAppCount == 0 -> EmptyState(
                    title = "No launchable apps found",
                    detail = "Apps that are disabled or do not provide a launcher activity are not shown.",
                    modifier = Modifier.weight(1f),
                )
                state.apps.isEmpty() -> EmptyState(
                    title = "No matches",
                    detail = "Try another app name or package name.",
                    modifier = Modifier.weight(1f),
                )
                state.layout == AppDrawerLayout.GRID -> AppGrid(
                    state = state,
                    onLaunch = viewModel::launch,
                    onToggleFavorite = viewModel::setFavorite,
                    onClearRecent = viewModel::clearRecentHistory,
                    modifier = Modifier.weight(1f),
                )
                else -> AppList(
                    state = state,
                    onLaunch = viewModel::launch,
                    onToggleFavorite = viewModel::setFavorite,
                    onClearRecent = viewModel::clearRecentHistory,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun AppSearchBar(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search apps") },
        leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleLarge) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Text("×", style = MaterialTheme.typography.titleLarge)
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(18.dp),
    )
}

@Composable
private fun SortingControl(
    selected: AppSortOrder,
    onSelect: (AppSortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { expanded = true }) {
            Text("Sort · ${selected.label()}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppSortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(order.label()) },
                    onClick = { onSelect(order); expanded = false },
                )
            }
        }
    }
}

private fun AppSortOrder.label(): String = when (this) {
    AppSortOrder.ALPHABETICAL_ASCENDING -> "A–Z"
    AppSortOrder.ALPHABETICAL_DESCENDING -> "Z–A"
    AppSortOrder.RECENTLY_LAUNCHED -> "Recent"
    AppSortOrder.FAVORITES_FIRST -> "Favorites first"
}

@Composable
private fun AppGrid(
    state: AppDrawerUiState,
    onLaunch: (AppInfo) -> Unit,
    onToggleFavorite: (AppInfo, Boolean) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        state = gridState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.query.isBlank() && state.favoriteApps.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeading("Favorites") }
            items(state.favoriteApps, key = { "favorite:${it.packageName}" }) { app ->
                AppItem(app, true, true, true, onLaunch, onToggleFavorite)
            }
        }
        if (state.query.isBlank() && state.recentApps.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionHeading("Recently launched", onClearRecent)
            }
            items(state.recentApps, key = { "recent:${it.packageName}" }) { app ->
                AppItem(app, app.packageName in state.favoritePackageNames, true, true, onLaunch, onToggleFavorite)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionHeading(if (state.query.isBlank()) "All apps" else "Search results")
        }
        if (state.apps.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState("No matches", "Try another app name or package name.", Modifier.fillMaxWidth())
            }
        } else {
            items(state.apps, key = AppInfo::packageName) { app ->
                AppItem(app, app.packageName in state.favoritePackageNames, true, true, onLaunch, onToggleFavorite)
            }
        }
    }
}

@Composable
private fun AppList(
    state: AppDrawerUiState,
    onLaunch: (AppInfo) -> Unit,
    onToggleFavorite: (AppInfo, Boolean) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.query.isBlank() && state.favoriteApps.isNotEmpty()) {
            item { SectionHeading("Favorites") }
            items(state.favoriteApps, key = { "favorite:${it.packageName}" }) { app ->
                AppItem(app, true, false, true, onLaunch, onToggleFavorite)
            }
        }
        if (state.query.isBlank() && state.recentApps.isNotEmpty()) {
            item { SectionHeading("Recently launched", onClearRecent) }
            items(state.recentApps, key = { "recent:${it.packageName}" }) { app ->
                AppItem(app, app.packageName in state.favoritePackageNames, false, true, onLaunch, onToggleFavorite)
            }
        }
        item { SectionHeading(if (state.query.isBlank()) "All apps" else "Search results") }
        if (state.apps.isEmpty()) {
            item { EmptyState("No matches", "Try another app name or package name.", Modifier.fillMaxWidth()) }
        } else {
            items(state.apps, key = AppInfo::packageName) { app ->
                AppItem(app, app.packageName in state.favoritePackageNames, false, true, onLaunch, onToggleFavorite)
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, onClearRecent: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.uppercase(), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        if (onClearRecent != null) TextButton(onClick = onClearRecent) { Text("Clear") }
    }
}

@Composable
fun AppItem(
    app: AppInfo,
    isFavorite: Boolean,
    grid: Boolean,
    showFavoriteAction: Boolean,
    onLaunch: (AppInfo) -> Unit,
    onToggleFavorite: (AppInfo, Boolean) -> Unit,
) {
    val iconBitmap = remember(app.packageName, app.icon) {
        app.icon?.let { runCatching { it.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    Card(
        modifier = Modifier.fillMaxWidth().then(if (grid) Modifier.height(142.dp) else Modifier),
        onClick = { onLaunch(app) },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        if (grid) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AppIcon(app, iconBitmap)
                }
                Text(
                    app.label,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                )
                if (showFavoriteAction) FavoriteButton(isFavorite) { onToggleFavorite(app, !isFavorite) }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app, iconBitmap)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(app.packageName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showFavoriteAction) FavoriteButton(isFavorite) { onToggleFavorite(app, !isFavorite) }
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppInfo, iconBitmap: androidx.compose.ui.graphics.ImageBitmap?) {
    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "${app.label} icon",
            modifier = Modifier.size(52.dp).aspectRatio(1f),
            contentScale = ContentScale.Fit,
        )
    } else {
        Surface(modifier = Modifier.size(52.dp), shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(38.dp).semantics {
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites"
        },
    ) {
        Text(if (isFavorite) "★" else "☆", color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("Loading installed apps…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
