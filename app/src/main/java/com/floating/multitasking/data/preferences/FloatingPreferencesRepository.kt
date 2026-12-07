package com.floating.multitasking.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.floating.multitasking.domain.model.FloatingPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FloatingPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val preferences: Flow<FloatingPreferences> = dataStore.data.map { stored ->
        FloatingPreferences(
            bubbleSizeDp = stored[SIZE_KEY].orDefault(FloatingPreferences.DEFAULT_BUBBLE_SIZE_DP)
                .coerceIn(FloatingPreferences.MIN_BUBBLE_SIZE_DP, FloatingPreferences.MAX_BUBBLE_SIZE_DP),
            bubbleOpacity = stored[OPACITY_KEY].orDefault(FloatingPreferences.DEFAULT_BUBBLE_OPACITY)
                .validatedOpacity(),
            bubbleXRatio = stored[X_RATIO_KEY].orDefault(FloatingPreferences.UNSET_POSITION_RATIO)
                .validatedRatio(),
            bubbleYRatio = stored[Y_RATIO_KEY].orDefault(FloatingPreferences.UNSET_POSITION_RATIO)
                .validatedRatio(),
            edgeSnappingEnabled = stored[SNAP_KEY] ?: true,
            bubbleVisible = stored[VISIBLE_KEY] ?: true,
            panelWidthDp = stored[PANEL_WIDTH_KEY].orDefault(FloatingPreferences.DEFAULT_PANEL_WIDTH_DP)
                .coerceIn(FloatingPreferences.MIN_PANEL_WIDTH_DP, FloatingPreferences.MAX_PANEL_WIDTH_DP),
        )
    }

    suspend fun setBubbleSize(sizeDp: Int) {
        dataStore.edit {
            it[SIZE_KEY] = sizeDp.coerceIn(
                FloatingPreferences.MIN_BUBBLE_SIZE_DP,
                FloatingPreferences.MAX_BUBBLE_SIZE_DP,
            )
        }
    }

    suspend fun setBubbleOpacity(opacity: Float) {
        dataStore.edit {
            it[OPACITY_KEY] = opacity.validatedOpacity()
        }
    }

    suspend fun setBubblePosition(xRatio: Float, yRatio: Float) {
        dataStore.edit {
            it[X_RATIO_KEY] = xRatio.validatedRatio().coerceAtLeast(0f)
            it[Y_RATIO_KEY] = yRatio.validatedRatio().coerceAtLeast(0f)
        }
    }

    suspend fun resetBubblePosition() {
        dataStore.edit {
            it.remove(X_RATIO_KEY)
            it.remove(Y_RATIO_KEY)
        }
    }

    suspend fun setEdgeSnapping(enabled: Boolean) {
        dataStore.edit { it[SNAP_KEY] = enabled }
    }

    suspend fun setBubbleVisible(visible: Boolean) {
        dataStore.edit { it[VISIBLE_KEY] = visible }
    }

    suspend fun setPanelWidth(widthDp: Int) {
        dataStore.edit {
            it[PANEL_WIDTH_KEY] = widthDp.coerceIn(
                FloatingPreferences.MIN_PANEL_WIDTH_DP,
                FloatingPreferences.MAX_PANEL_WIDTH_DP,
            )
        }
    }

    private fun Int?.orDefault(default: Int): Int = this ?: default
    private fun Float?.orDefault(default: Float): Float = this ?: default
    private fun Float.validatedOpacity(): Float =
        if (!isFinite()) FloatingPreferences.DEFAULT_BUBBLE_OPACITY
        else coerceIn(FloatingPreferences.MIN_BUBBLE_OPACITY, FloatingPreferences.MAX_BUBBLE_OPACITY)

    private fun Float.validatedRatio(): Float = when {
        !isFinite() -> FloatingPreferences.UNSET_POSITION_RATIO
        this < 0f -> FloatingPreferences.UNSET_POSITION_RATIO
        else -> coerceIn(0f, 1f)
    }

    private companion object {
        val SIZE_KEY = intPreferencesKey("floating_bubble_size_dp")
        val OPACITY_KEY = floatPreferencesKey("floating_bubble_opacity")
        val X_RATIO_KEY = floatPreferencesKey("floating_bubble_x_ratio")
        val Y_RATIO_KEY = floatPreferencesKey("floating_bubble_y_ratio")
        val SNAP_KEY = booleanPreferencesKey("floating_edge_snap")
        val VISIBLE_KEY = booleanPreferencesKey("floating_bubble_visible")
        val PANEL_WIDTH_KEY = intPreferencesKey("floating_panel_width_dp")
    }
}
