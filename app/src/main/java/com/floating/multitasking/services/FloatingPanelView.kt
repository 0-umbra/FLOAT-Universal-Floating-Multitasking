package com.floating.multitasking.services

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout.LayoutParams
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.setPadding
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.domain.FloatingPanelApps
import com.floating.multitasking.domain.FloatingPanelLauncher
import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.model.RecentApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FloatingPanelView(
    context: Context,
    serviceScope: CoroutineScope,
    private val installedAppsRepository: AndroidInstalledAppsRepository,
    private val favoritesRepository: DataStoreFavoritesRepository,
    private val recentAppsRepository: DataStoreRecentAppsRepository,
    private val onClose: () -> Unit,
    private val onHideBubble: () -> Unit,
    private val onStopService: () -> Unit,
    private val onReturnToFloat: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val darkTheme = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    private val surfaceColor = if (darkTheme) 0xFF20232B.toInt() else 0xFFF5F4F8.toInt()
    private val raisedSurfaceColor = if (darkTheme) 0xFF2B2F39.toInt() else 0xFFFFFFFF.toInt()
    private val textColor = if (darkTheme) 0xFFF0F0F2.toInt() else 0xFF1A1A20.toInt()
    private val mutedColor = if (darkTheme) 0xFFB5B8C2.toInt() else 0xFF5D626F.toInt()
    private val accentColor = if (darkTheme) 0xFFA99AE8.toInt() else 0xFF6955A8.toInt()
    private val scope = CoroutineScope(serviceScope.coroutineContext + SupervisorJob(serviceScope.coroutineContext[Job]))

    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14))
        background = rounded(surfaceColor, dp(24))
        elevation = dp(14).toFloat()
        clipToOutline = true
    }
    val view: View get() = root

    private val searchField = EditText(context).apply {
        hint = "Search apps"
        setHintTextColor(mutedColor)
        setTextColor(textColor)
        textSize = 14f
        isSingleLine = true
        background = rounded(raisedSurfaceColor, dp(14))
        setPadding(dp(12), dp(6), dp(12), dp(6))
    }
    private val rowsAdapter = AppRowsAdapter()
    private val panelLauncher = FloatingPanelLauncher(installedAppsRepository, recentAppsRepository)
    private val listView = ListView(context).apply {
        adapter = rowsAdapter
        divider = null
        dividerHeight = 0
        cacheColorHint = surfaceColor
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        setBackgroundColor(surfaceColor)
    }
    private val emptyView = TextView(context).apply {
        textSize = 14f
        setTextColor(mutedColor)
        gravity = Gravity.CENTER
        setPadding(dp(18))
    }
    private var installedApps = emptyList<AppInfo>()
    private var favoritePackages = emptySet<String>()
    private var recents = emptyList<RecentApp>()
    private var currentTab = PanelTab.APPS
    private var searchQuery = ""
    private var loadingApps = true
    private var loadError: String? = null
    private val tabButtons = mutableMapOf<PanelTab, TextView>()

    init {
        root.addView(buildHeader(), matchWrap())
        root.addView(buildTabs(), matchWrap().apply { topMargin = dp(10); bottomMargin = dp(8) })
        root.addView(searchField, matchWrap().apply { bottomMargin = dp(8) })
        val listContainer = FrameLayout(context).apply {
            addView(listView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(emptyView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        root.addView(listContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(buildFooter(), matchWrap().apply { topMargin = dp(8) })
        listView.emptyView = emptyView
        searchField.visibility = if (currentTab == PanelTab.APPS) View.VISIBLE else View.GONE
        searchField.addTextChangedListener(SimpleTextWatcher { value ->
            searchQuery = value
            renderRows()
        })
        listView.setOnItemClickListener { _, _, position, _ ->
            rowsAdapter.rows.getOrNull(position)?.let { launch(it.app) }
        }
        scope.launch {
            favoritesRepository.favoritePackageNames.collect { favoritePackages = it; renderRows() }
        }
        scope.launch {
            recentAppsRepository.recentApps.collect { recents = it; renderRows() }
        }
        loadApps()
        renderRows()
    }

    fun dispose() {
        scope.cancel()
    }

    private fun buildHeader(): View = LinearLayout(appContext).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val title = TextView(appContext).apply {
            text = "FLOAT"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            contentDescription = "FLOAT controls"
        }
        addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        addView(actionButton("−", "Minimize panel") { onClose() }, LinearLayout.LayoutParams(dp(42), dp(42)))
        addView(actionButton("×", "Close panel") { onClose() }, LinearLayout.LayoutParams(dp(42), dp(42)))
    }

    private fun buildTabs(): View = LinearLayout(appContext).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        PanelTab.entries.forEach { tab ->
            val button = TextView(appContext).apply {
                text = tab.title
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(7), dp(10), dp(7), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener { selectTab(tab) }
            }
            tabButtons[tab] = button
            addView(button, LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                marginEnd = dp(4)
            })
        }
        refreshTabStyles()
    }

    private fun buildFooter(): View = LinearLayout(appContext).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(footerButton("FLOAT", "Return to FLOAT dashboard", onReturnToFloat), footerLayout())
        addView(footerButton("Hide", "Hide bubble temporarily", onHideBubble), footerLayout())
        addView(footerButton("Stop", "Stop FLOAT service", onStopService), footerLayout())
    }

    private fun selectTab(tab: PanelTab) {
        currentTab = tab
        searchQuery = ""
        searchField.setText("")
        searchField.visibility = if (tab == PanelTab.APPS) View.VISIBLE else View.GONE
        refreshTabStyles()
        renderRows()
    }

    private fun refreshTabStyles() {
        tabButtons.forEach { (tab, button) ->
            button.background = rounded(if (tab == currentTab) accentColor else raisedSurfaceColor, dp(12))
            button.setTextColor(if (tab == currentTab) 0xFFFFFFFF.toInt() else textColor)
        }
    }

    private fun renderRows() {
        val rows = when (currentTab) {
            PanelTab.FAVORITES -> FloatingPanelApps.favorites(installedApps, favoritePackages)
                .map { AppRow(it, true, "Favorite") }
            PanelTab.RECENT -> FloatingPanelApps.recents(installedApps, recents).map { app ->
                val recent = recents.first { it.packageName == app.packageName }
                AppRow(app, app.packageName in favoritePackages, timeLabel(recent.launchedAtMillis))
            }
            PanelTab.APPS -> FloatingPanelApps.search(installedApps, searchQuery)
                .map { AppRow(it, it.packageName in favoritePackages, it.packageName) }
        }
        rowsAdapter.rows = rows
        rowsAdapter.notifyDataSetChanged()
        emptyView.text = when {
            loadError != null -> loadError
            loadingApps -> "Loading installed apps…"
            currentTab == PanelTab.FAVORITES -> "No favorites yet. Mark apps with ☆ in the Apps tab."
            currentTab == PanelTab.RECENT -> "Apps launched through FLOAT appear here."
            searchQuery.isNotBlank() -> "No apps match “$searchQuery”."
            else -> "No launchable apps found."
        }
    }

    private fun loadApps() {
        loadingApps = true
        scope.launch {
            try {
                installedApps = withContext(Dispatchers.IO) { installedAppsRepository.loadLaunchableApps() }
                loadError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                loadError = "Could not load apps. Return to FLOAT and retry the drawer."
            } finally {
                loadingApps = false
                renderRows()
            }
        }
    }

    private fun launch(app: AppInfo) {
        scope.launch {
            try {
                when (panelLauncher.launch(app)) {
                    AppLaunchResult.Started -> onClose()
                    AppLaunchResult.MissingLaunchIntent -> Toast.makeText(appContext, "No launch intent for ${app.label}.", Toast.LENGTH_SHORT).show()
                    AppLaunchResult.Unavailable -> {
                        Toast.makeText(appContext, "${app.label} is unavailable or disabled.", Toast.LENGTH_SHORT).show()
                        loadApps()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(appContext, "${app.label} opened, but FLOAT could not save recent history.", Toast.LENGTH_SHORT).show()
                onClose()
            }
        }
    }

    private inner class AppRowsAdapter : BaseAdapter() {
        var rows: List<AppRow> = emptyList()

        override fun getCount(): Int = rows.size
        override fun getItem(position: Int): AppRow = rows[position]
        override fun getItemId(position: Int): Long = getItem(position).app.packageName.hashCode().toLong()

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val row = getItem(position)
            val holder = (recycled?.tag as? RowHolder) ?: createRow(parent)
            holder.icon.setImageDrawable(row.app.icon)
            holder.title.text = row.app.label
            holder.subtitle.text = row.subtitle
            holder.favorite.text = if (row.favorite) "★" else "☆"
            holder.favorite.contentDescription = if (row.favorite) "Remove from favorites" else "Add to favorites"
            holder.favorite.setOnClickListener {
                scope.launch {
                    try {
                        favoritesRepository.setFavorite(row.app.packageName, !row.favorite)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        Toast.makeText(appContext, "Could not save favorite. Try again.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            holder.container.setOnClickListener { launch(row.app) }
            return holder.container
        }

        private fun createRow(parent: ViewGroup): RowHolder {
            val row = LinearLayout(appContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(7), dp(5), dp(7))
                background = rounded(raisedSurfaceColor, dp(14))
            }
            val icon = ImageView(appContext).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
            val textColumn = LinearLayout(appContext).apply { orientation = LinearLayout.VERTICAL }
            val title = TextView(appContext).apply {
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val subtitle = TextView(appContext).apply {
                textSize = 11f
                setTextColor(mutedColor)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            textColumn.addView(title, matchWrap())
            textColumn.addView(subtitle, matchWrap())
            row.addView(textColumn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
            })
            val favorite = TextView(appContext).apply {
                textSize = 20f
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                setTextColor(accentColor)
            }
            row.addView(favorite, LinearLayout.LayoutParams(dp(42), dp(48)))
            return RowHolder(row, icon, title, subtitle, favorite).also { row.tag = it }
        }
    }

    private fun actionButton(glyph: String, description: String, action: () -> Unit) = TextView(appContext).apply {
        text = glyph
        textSize = 22f
        gravity = Gravity.CENTER
        contentDescription = description
        setTextColor(textColor)
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
        background = rounded(raisedSurfaceColor, dp(12))
    }

    private fun footerButton(text: String, description: String, action: () -> Unit) = TextView(appContext).apply {
        this.text = text
        textSize = 12f
        gravity = Gravity.CENTER
        contentDescription = description
        setTextColor(textColor)
        isClickable = true
        isFocusable = true
        setPadding(dp(5), dp(10), dp(5), dp(10))
        background = rounded(raisedSurfaceColor, dp(12))
        setOnClickListener { action() }
    }

    private fun footerLayout() = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(value: Int) = (value * appContext.resources.displayMetrics.density).toInt()

    private fun timeLabel(timestamp: Long): String {
        val elapsed = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
        return when {
            elapsed < 60_000L -> "Opened just now"
            elapsed < 3_600_000L -> "Opened ${elapsed / 60_000L} min ago"
            elapsed < 86_400_000L -> "Opened ${elapsed / 3_600_000L} hr ago"
            else -> "Opened ${elapsed / 86_400_000L} days ago"
        }
    }

    private data class AppRow(val app: AppInfo, val favorite: Boolean, val subtitle: String)

    private data class RowHolder(
        val container: LinearLayout,
        val icon: ImageView,
        val title: TextView,
        val subtitle: TextView,
        val favorite: TextView,
    )

    private enum class PanelTab(val title: String) {
        FAVORITES("Favorites"),
        RECENT("Recent"),
        APPS("Apps"),
    }
}

private class SimpleTextWatcher(private val onChanged: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = onChanged(s?.toString().orEmpty())
    override fun afterTextChanged(s: android.text.Editable?) = Unit
}
