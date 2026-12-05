package com.ferhat.aodeventprogress

import org.junit.Assert.assertEquals
import org.junit.Test

class TextBarTest {

    @Test
    fun grayTheme_halfway_isFiveFilledFiveEmpty() {
        assertEquals("▰▰▰▰▰▱▱▱▱▱", textBar(50, BarTheme.GRAY))
    }

    @Test
    fun blackTheme_leavesEmptyPartOut() {
        assertEquals("▰▰▰▰▰", textBar(50, BarTheme.BLACK))
    }

    @Test
    fun zero_isAllEmpty_orNothingInBlack() {
        assertEquals("▱".repeat(10), textBar(0, BarTheme.GRAY))
        assertEquals("", textBar(0, BarTheme.BLACK))
    }

    @Test
    fun hundred_isAllFilled() {
        assertEquals("▰".repeat(10), textBar(100, BarTheme.GRAY))
        assertEquals("▰".repeat(10), textBar(100, BarTheme.BLACK))
    }

    @Test
    fun cellsRoundDown_soOnlyHundredIsFull() {
        assertEquals(9, textBar(99, BarTheme.GRAY).count { it == BarThickness.THIN.filledChar })
        assertEquals(0, textBar(9, BarTheme.GRAY).count { it == BarThickness.THIN.filledChar })
        assertEquals(1, textBar(10, BarTheme.GRAY).count { it == BarThickness.THIN.filledChar })
    }

    @Test
    fun outOfRange_isClamped() {
        assertEquals(textBar(0, BarTheme.GRAY), textBar(-40, BarTheme.GRAY))
        assertEquals(textBar(100, BarTheme.GRAY), textBar(400, BarTheme.GRAY))
    }

    @Test
    fun grayTheme_alwaysHasCellsWidth() {
        for (percent in -5..105) {
            assertEquals("percent=$percent", TEXT_BAR_CELLS, textBar(percent, BarTheme.GRAY).length)
        }
    }

    @Test
    fun customWidth_isRespected() {
        assertEquals("▰▰▱▱", textBar(50, BarTheme.GRAY, cells = 4))
        assertEquals("▱", textBar(99, BarTheme.GRAY, cells = 1))
    }

    @Test
    fun line_detailedAddsPercent_barOnlyIsBarAlone() {
        val detailed = LiveUpdateContent("Shift", "08:00 → 11:00   50%", "50%", 50, emptyList())
        val barOnly = detailed.copy(title = BLANK_TITLE, text = null, shortCriticalText = null)

        assertEquals("▰▰▰▰▰▱▱▱▱▱  50%", textBarLine(detailed, BarTheme.GRAY))
        assertEquals("▰▰▰▰▰▱▱▱▱▱", textBarLine(barOnly, BarTheme.GRAY))
    }

    @Test
    fun line_neverEmpty_blackAtZeroFallsBackToBlank() {
        val barOnly = LiveUpdateContent(BLANK_TITLE, null, null, 0, emptyList())
        assertEquals(BLANK_TITLE, textBarLine(barOnly, BarTheme.BLACK))
    }

    @Test
    fun mediumAndThick_useHeavierCharacters() {
        assertEquals("■■■■■□□□□□", textBar(50, BarTheme.GRAY, BarThickness.MEDIUM))
        assertEquals("█████░░░░░", textBar(50, BarTheme.GRAY, BarThickness.THICK))
        assertEquals("█████", textBar(50, BarTheme.BLACK, BarThickness.THICK))
    }

    @Test
    fun everyThickness_keepsWidthAndRounding() {
        for (thickness in BarThickness.entries) {
            for (percent in listOf(-1, 0, 9, 10, 50, 99, 100, 101)) {
                val bar = textBar(percent, BarTheme.GRAY, thickness)
                val case = "$thickness $percent"
                assertEquals(case, TEXT_BAR_CELLS, bar.length)
                assertEquals(case, clampPercent(percent) / 10, bar.count { it == thickness.filledChar })
            }
        }
    }

    @Test
    fun thicknessesAreOrderedAndDistinct() {
        val heights = BarThickness.entries.map { it.viewHeightDp }
        assertEquals(heights.sorted(), heights)
        assertEquals(heights.size, heights.toSet().size)
        assertEquals(BarThickness.entries.size, BarThickness.entries.map { it.filledChar }.toSet().size)
    }

    @Test
    fun line_usesChosenThickness() {
        val detailed = LiveUpdateContent("Shift", "x", "50%", 50, emptyList())
        assertEquals("█████░░░░░  50%", textBarLine(detailed, BarTheme.GRAY, BarThickness.THICK))
    }
}
