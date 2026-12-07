package com.floating.multitasking.domain.model

data class FloatingPreferences(
    val bubbleSizeDp: Int = DEFAULT_BUBBLE_SIZE_DP,
    val bubbleOpacity: Float = DEFAULT_BUBBLE_OPACITY,
    val bubbleXRatio: Float = UNSET_POSITION_RATIO,
    val bubbleYRatio: Float = UNSET_POSITION_RATIO,
    val edgeSnappingEnabled: Boolean = true,
    val bubbleVisible: Boolean = true,
    val panelWidthDp: Int = DEFAULT_PANEL_WIDTH_DP,
) {
    companion object {
        const val DEFAULT_BUBBLE_SIZE_DP = 56
        const val MIN_BUBBLE_SIZE_DP = 44
        const val MAX_BUBBLE_SIZE_DP = 76
        const val DEFAULT_BUBBLE_OPACITY = 0.92f
        const val MIN_BUBBLE_OPACITY = 0.35f
        const val MAX_BUBBLE_OPACITY = 1f
        const val UNSET_POSITION_RATIO = -1f
        const val DEFAULT_PANEL_WIDTH_DP = 320
        const val MIN_PANEL_WIDTH_DP = 260
        const val MAX_PANEL_WIDTH_DP = 360
    }
}
