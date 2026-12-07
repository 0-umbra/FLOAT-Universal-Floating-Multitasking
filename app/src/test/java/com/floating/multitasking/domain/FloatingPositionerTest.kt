package com.floating.multitasking.domain

import com.floating.multitasking.domain.overlay.FloatingPositioner
import com.floating.multitasking.domain.overlay.OverlayBounds
import com.floating.multitasking.domain.overlay.OverlayPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPositionerTest {
    private val bounds = OverlayBounds(
        widthPx = 400,
        heightPx = 800,
        leftInsetPx = 8,
        topInsetPx = 24,
        rightInsetPx = 8,
        bottomInsetPx = 32,
    )

    @Test
    fun clampsStoredAndDraggedPositionsIntoTheVisibleArea() {
        val clamped = FloatingPositioner.clamp(OverlayPosition(900, -100), bounds, bubbleSizePx = 60)
        assertEquals(332, clamped.x)
        assertEquals(24, clamped.y)
    }

    @Test
    fun snapsToTheClosestHorizontalEdgeWithoutChangingValidHeight() {
        assertEquals(
            OverlayPosition(8, 300),
            FloatingPositioner.snapToNearestEdge(OverlayPosition(40, 300), bounds, bubbleSizePx = 60),
        )
        assertEquals(
            OverlayPosition(332, 300),
            FloatingPositioner.snapToNearestEdge(OverlayPosition(310, 300), bounds, bubbleSizePx = 60),
        )
    }

    @Test
    fun savesAndRestoresNormalizedPositionAcrossDisplayChanges() {
        val ratios = FloatingPositioner.toRatios(OverlayPosition(200, 400), bounds, bubbleSizePx = 60)
        val changedDisplay = OverlayBounds(360, 720, leftInsetPx = 10, topInsetPx = 20, bottomInsetPx = 28)
        val restored = FloatingPositioner.fromRatios(ratios.first, ratios.second, changedDisplay, 56)
        assertTrue(restored.x in changedDisplay.leftInsetPx..changedDisplay.maxX(56))
        assertTrue(restored.y in changedDisplay.topInsetPx..changedDisplay.maxY(56))
    }
}
