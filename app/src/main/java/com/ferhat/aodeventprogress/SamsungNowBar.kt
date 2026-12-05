package com.ferhat.aodeventprogress

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

/**
 * Samsung's Now Bar (also shown on the AOD) does not draw Android's ProgressStyle bar.
 * It has its own "ongoing activity" extras, which we try in two ways:
 * - [TEXT_BAR]: the standard Now Bar text, with the bar drawn as characters.
 * - [CUSTOM_VIEW]: our own RemoteViews layout with a real progress bar.
 */
enum class SamsungNowBarMode { OFF, TEXT_BAR, CUSTOM_VIEW }

const val TEXT_BAR_CELLS = 10

/**
 * How thick the bar looks. The text bar uses heavier characters, the custom view a taller bar.
 * Samsung decides the font size, so for text this is the only way to make it thicker.
 */
enum class BarThickness(val filledChar: Char, val emptyChar: Char, val viewHeightDp: Int) {
    THIN('▰', '▱', 8),
    MEDIUM('■', '□', 14),
    THICK('█', '░', 20),
}

private const val KEY = "android.ongoingActivityNoti."
const val SAMSUNG_STYLE = KEY + "style"
const val SAMSUNG_PRIMARY_INFO = KEY + "primaryInfo"
const val SAMSUNG_SECONDARY_INFO = KEY + "secondaryInfo"
const val SAMSUNG_CHIP_EXPANDED_TEXT = KEY + "chipExpandedText"
const val SAMSUNG_PROGRESS = KEY + "progress"
const val SAMSUNG_PROGRESS_MAX = KEY + "progressMax"
const val SAMSUNG_NOWBAR_PRIMARY_INFO = KEY + "nowbarPrimaryInfo"
const val SAMSUNG_NOWBAR_SECONDARY_INFO = KEY + "nowbarSecondaryInfo"
const val SAMSUNG_REMOTE_VIEW = KEY + "chronometerRemoteView"
const val SAMSUNG_REMOTE_VIEW_POSITION = KEY + "chronometerRemoteViewPosition"
const val SAMSUNG_REMOTE_VIEW_TAG = KEY + "chronometerRemoteViewTag"
const val SAMSUNG_NOWBAR_REMOTE_VIEW_POSITION = KEY + "nowbarChronometerPosition"
const val REMOTE_VIEW_TAG = "aod_event_progress"

/**
 * The bar as text, [cells] wide. Filled cells are rounded down, so the bar is only full at 100%.
 * With the black theme the empty part is left out, like a black bar on the black AOD.
 */
fun textBar(
    percent: Int,
    theme: BarTheme,
    thickness: BarThickness = BarThickness.THIN,
    cells: Int = TEXT_BAR_CELLS,
): String {
    val filled = clampPercent(percent) * cells / MAX_PROGRESS
    val empty = if (theme == BarTheme.BLACK) 0 else cells - filled
    return thickness.filledChar.toString().repeat(filled) + thickness.emptyChar.toString().repeat(empty)
}

/** The text line shown in the Now Bar: the bar, plus the percentage in detailed mode. */
fun textBarLine(
    content: LiveUpdateContent,
    theme: BarTheme,
    thickness: BarThickness = BarThickness.THIN,
): String {
    val bar = textBar(content.progress, theme, thickness)
    val line = if (content.shortCriticalText != null) "$bar  ${content.shortCriticalText}" else bar
    // Samsung needs some text; a black bar at 0% has no visible cells.
    return line.ifEmpty { BLANK_TITLE }
}

/** Samsung extras for the chosen mode. Empty for [SamsungNowBarMode.OFF]. */
fun samsungNowBarExtras(
    context: Context,
    content: LiveUpdateContent,
    theme: BarTheme,
    mode: SamsungNowBarMode,
    thickness: BarThickness = BarThickness.THIN,
): Bundle {
    val extras = Bundle()
    if (mode == SamsungNowBarMode.OFF) return extras

    val detailed = content.text != null
    val barLine = textBarLine(content, theme, thickness)

    extras.putInt(SAMSUNG_STYLE, 1)
    extras.putString(SAMSUNG_PRIMARY_INFO, if (detailed) content.title else barLine)
    extras.putString(SAMSUNG_CHIP_EXPANDED_TEXT, content.shortCriticalText ?: barLine)
    extras.putInt(SAMSUNG_PROGRESS, content.progress)
    extras.putInt(SAMSUNG_PROGRESS_MAX, MAX_PROGRESS)

    when (mode) {
        SamsungNowBarMode.TEXT_BAR -> {
            if (detailed) extras.putString(SAMSUNG_SECONDARY_INFO, barLine)
            extras.putString(SAMSUNG_NOWBAR_PRIMARY_INFO, barLine)
            if (detailed) extras.putString(SAMSUNG_NOWBAR_SECONDARY_INFO, content.title)
        }

        SamsungNowBarMode.CUSTOM_VIEW -> {
            extras.putParcelable(SAMSUNG_REMOTE_VIEW, nowBarProgressView(context, content, theme, thickness))
            extras.putInt(SAMSUNG_REMOTE_VIEW_POSITION, 1)
            extras.putString(SAMSUNG_REMOTE_VIEW_TAG, REMOTE_VIEW_TAG)
            extras.putInt(SAMSUNG_NOWBAR_REMOTE_VIEW_POSITION, 1)
        }

        SamsungNowBarMode.OFF -> Unit
    }
    return extras
}

/** Our own monochrome progress bar, for Samsung's custom ongoing activity style. */
fun nowBarProgressView(
    context: Context,
    content: LiveUpdateContent,
    theme: BarTheme,
    thickness: BarThickness = BarThickness.THIN,
): RemoteViews =
    RemoteViews(context.packageName, R.layout.now_bar_progress).apply {
        setProgressBar(R.id.now_bar_progress, MAX_PROGRESS, content.progress, false)
        setViewLayoutHeight(R.id.now_bar_progress, thickness.viewHeightDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        setColorStateList(R.id.now_bar_progress, "setProgressTintList", ColorStateList.valueOf(FILLED_COLOR))
        setColorStateList(
            R.id.now_bar_progress,
            "setProgressBackgroundTintList",
            ColorStateList.valueOf(theme.emptyColor),
        )
        val percentText = content.shortCriticalText
        if (percentText != null) {
            setTextViewText(R.id.now_bar_percent, percentText)
            setViewVisibility(R.id.now_bar_percent, View.VISIBLE)
        } else {
            setViewVisibility(R.id.now_bar_percent, View.GONE)
        }
    }
