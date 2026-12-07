package com.floating.multitasking.domain.overlay

data class OverlayPosition(val x: Int, val y: Int)

data class OverlayBounds(
    val widthPx: Int,
    val heightPx: Int,
    val leftInsetPx: Int = 0,
    val topInsetPx: Int = 0,
    val rightInsetPx: Int = 0,
    val bottomInsetPx: Int = 0,
) {
    fun maxX(viewSizePx: Int): Int = (widthPx - rightInsetPx - viewSizePx).coerceAtLeast(leftInsetPx)
    fun maxY(viewSizePx: Int): Int = (heightPx - bottomInsetPx - viewSizePx).coerceAtLeast(topInsetPx)
}

object FloatingPositioner {
    fun clamp(position: OverlayPosition, bounds: OverlayBounds, bubbleSizePx: Int): OverlayPosition =
        OverlayPosition(
            x = position.x.coerceIn(bounds.leftInsetPx, bounds.maxX(bubbleSizePx)),
            y = position.y.coerceIn(bounds.topInsetPx, bounds.maxY(bubbleSizePx)),
        )

    fun snapToNearestEdge(
        position: OverlayPosition,
        bounds: OverlayBounds,
        bubbleSizePx: Int,
    ): OverlayPosition {
        val clamped = clamp(position, bounds, bubbleSizePx)
        val maxX = bounds.maxX(bubbleSizePx)
        val snappedX = if (clamped.x - bounds.leftInsetPx <= maxX - clamped.x) {
            bounds.leftInsetPx
        } else {
            maxX
        }
        return clamped.copy(x = snappedX)
    }

    fun defaultPosition(bounds: OverlayBounds, bubbleSizePx: Int): OverlayPosition =
        OverlayPosition(
            x = bounds.maxX(bubbleSizePx),
            y = bounds.topInsetPx + (bounds.maxY(bubbleSizePx) - bounds.topInsetPx) / 2,
        )

    fun fromRatios(
        xRatio: Float,
        yRatio: Float,
        bounds: OverlayBounds,
        bubbleSizePx: Int,
    ): OverlayPosition {
        if (xRatio < 0f || yRatio < 0f) return defaultPosition(bounds, bubbleSizePx)
        val xRange = (bounds.maxX(bubbleSizePx) - bounds.leftInsetPx).coerceAtLeast(0)
        val yRange = (bounds.maxY(bubbleSizePx) - bounds.topInsetPx).coerceAtLeast(0)
        return clamp(
            OverlayPosition(
                x = bounds.leftInsetPx + (xRange * xRatio.coerceIn(0f, 1f)).toInt(),
                y = bounds.topInsetPx + (yRange * yRatio.coerceIn(0f, 1f)).toInt(),
            ),
            bounds,
            bubbleSizePx,
        )
    }

    fun toRatios(
        position: OverlayPosition,
        bounds: OverlayBounds,
        bubbleSizePx: Int,
    ): Pair<Float, Float> {
        val valid = clamp(position, bounds, bubbleSizePx)
        val xRange = bounds.maxX(bubbleSizePx) - bounds.leftInsetPx
        val yRange = bounds.maxY(bubbleSizePx) - bounds.topInsetPx
        val xRatio = if (xRange == 0) 0f else (valid.x - bounds.leftInsetPx).toFloat() / xRange
        val yRatio = if (yRange == 0) 0f else (valid.y - bounds.topInsetPx).toFloat() / yRange
        return xRatio.coerceIn(0f, 1f) to yRatio.coerceIn(0f, 1f)
    }
}
