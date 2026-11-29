package com.ferhat.aodeventprogress

import android.content.res.Resources

/** Color of the unfilled part of the bar. The filled part is always [FILLED_COLOR]. */
enum class BarTheme(val emptyColor: Int) {
    GRAY(0xFF3A3A3A.toInt()),
    BLACK(0xFF000000.toInt()),
}

/** What is shown next to the bar. */
enum class DisplayMode {
    /** Event title, time range and percentage. */
    DETAILED,

    /** Only the bar. A Live Update must have a title, so [BLANK_TITLE] is used. */
    BAR_ONLY,
}

/** Everything the notification needs to render one event. */
data class EventProgress(
    val title: String,
    val timeRange: String,
    val percent: Int,
)

/** One colored part of the progress bar, in percent units. */
data class BarSegment(val length: Int, val color: Int)

/** Platform independent description of the Live Update we want to post. */
data class LiveUpdateContent(
    val title: String,
    val text: String?,
    val shortCriticalText: String?,
    val progress: Int,
    val segments: List<BarSegment>,
)

const val MAX_PROGRESS = 100
val FILLED_COLOR = 0xFFE6E6E6.toInt()

/** contentTitle is required for promotion, so bar only mode uses a single space. */
const val BLANK_TITLE = " "

fun clampPercent(percent: Int): Int = percent.coerceIn(0, MAX_PROGRESS)

/**
 * Two fixed segments (filled + empty) instead of one styled segment, so both colors are ours.
 * Zero length segments are left out.
 */
fun barSegments(percent: Int, theme: BarTheme): List<BarSegment> {
    val filled = clampPercent(percent)
    return buildList {
        if (filled > 0) add(BarSegment(filled, FILLED_COLOR))
        if (filled < MAX_PROGRESS) add(BarSegment(MAX_PROGRESS - filled, theme.emptyColor))
    }
}

fun liveUpdateContent(
    event: EventProgress,
    theme: BarTheme,
    mode: DisplayMode,
    resources: Resources,
): LiveUpdateContent {
    val percent = clampPercent(event.percent)
    val segments = barSegments(percent, theme)
    return when (mode) {
        DisplayMode.DETAILED -> LiveUpdateContent(
            title = event.title,
            text = resources.getString(R.string.notification_text, event.timeRange, percent),
            shortCriticalText = resources.getString(R.string.notification_short_percent, percent),
            progress = percent,
            segments = segments,
        )

        DisplayMode.BAR_ONLY -> LiveUpdateContent(
            title = BLANK_TITLE,
            text = null,
            shortCriticalText = null,
            progress = percent,
            segments = segments,
        )
    }
}
