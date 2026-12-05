package com.ferhat.aodeventprogress

import org.junit.Assert.assertEquals
import org.junit.Test

class BarSegmentsTest {

    @Test
    fun clampPercent_keepsValuesInsideRange() {
        assertEquals(0, clampPercent(0))
        assertEquals(1, clampPercent(1))
        assertEquals(50, clampPercent(50))
        assertEquals(100, clampPercent(100))
    }

    @Test
    fun clampPercent_clampsValuesOutsideRange() {
        assertEquals(0, clampPercent(-1))
        assertEquals(0, clampPercent(Int.MIN_VALUE))
        assertEquals(100, clampPercent(101))
        assertEquals(100, clampPercent(Int.MAX_VALUE))
    }

    @Test
    fun halfway_givesFilledThenEmptySegment() {
        assertEquals(
            listOf(BarSegment(50, FILLED_COLOR), BarSegment(50, BarTheme.GRAY.emptyColor)),
            barSegments(50, BarTheme.GRAY),
        )
    }

    @Test
    fun blackTheme_usesPureBlackForEmptyPart() {
        assertEquals(0xFF000000.toInt(), BarTheme.BLACK.emptyColor)
        assertEquals(
            listOf(BarSegment(30, FILLED_COLOR), BarSegment(70, 0xFF000000.toInt())),
            barSegments(30, BarTheme.BLACK),
        )
    }

    @Test
    fun grayTheme_isDarkGrayAndNotBlack() {
        val color = BarTheme.GRAY.emptyColor
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        assertEquals("gray must be neutral", r, g)
        assertEquals("gray must be neutral", g, b)
        assert(r in 1..0x60) { "expected a dark gray, got $r" }
    }

    @Test
    fun allColorsAreOpaqueAndMonochrome() {
        (BarTheme.entries.map { it.emptyColor } + FILLED_COLOR).forEach { color ->
            assertEquals(0xFF, (color ushr 24) and 0xFF)
            val r = (color shr 16) and 0xFF
            assertEquals(r, (color shr 8) and 0xFF)
            assertEquals(r, color and 0xFF)
        }
    }

    @Test
    fun zeroPercent_givesOnlyEmptySegment() {
        assertEquals(listOf(BarSegment(100, BarTheme.GRAY.emptyColor)), barSegments(0, BarTheme.GRAY))
    }

    @Test
    fun hundredPercent_givesOnlyFilledSegment() {
        assertEquals(listOf(BarSegment(100, FILLED_COLOR)), barSegments(100, BarTheme.BLACK))
    }

    @Test
    fun onePercent_givesOneAndNinetyNine() {
        assertEquals(
            listOf(BarSegment(1, FILLED_COLOR), BarSegment(99, BarTheme.GRAY.emptyColor)),
            barSegments(1, BarTheme.GRAY),
        )
    }

    @Test
    fun outOfRangeInput_isClampedBeforeSplitting() {
        assertEquals(barSegments(0, BarTheme.GRAY), barSegments(-20, BarTheme.GRAY))
        assertEquals(barSegments(100, BarTheme.GRAY), barSegments(250, BarTheme.GRAY))
    }

    @Test
    fun segmentLengthsAlwaysSumToMax_andNoneIsEmpty() {
        for (percent in -5..105) {
            for (theme in BarTheme.entries) {
                val segments = barSegments(percent, theme)
                assertEquals("percent=$percent", MAX_PROGRESS, segments.sumOf { it.length })
                assert(segments.all { it.length > 0 }) { "zero length segment at $percent" }
            }
        }
    }
}
