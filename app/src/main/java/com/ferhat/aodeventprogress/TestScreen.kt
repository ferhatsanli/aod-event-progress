package com.ferhat.aodeventprogress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import kotlin.math.roundToInt

/** Everything the main screen shows. */
data class TestScreenState(
    val percent: Int = 50,
    val theme: BarTheme = BarTheme.GRAY,
    val mode: DisplayMode = DisplayMode.DETAILED,
    val samsungMode: SamsungNowBarMode = SamsungNowBarMode.TEXT_BAR,
    val thickness: BarThickness = BarThickness.THICK,
    val notificationsEnabled: Boolean = false,
    val liveUpdatesAllowed: Boolean = false,
    /** null until something was posted. */
    val lastPostPromoted: Boolean? = null,
    val calendarAllowed: Boolean = false,
    val autoEnabled: Boolean = false,
    /** The real event shown right now, null when there is none. */
    val currentEvent: EventProgress? = null,
) {
    val display: DisplaySettings get() = DisplaySettings(theme, mode, samsungMode, thickness)
}

/** Everything the user can do on the main screen. */
data class TestScreenCallbacks(
    val onPercentChange: (Int) -> Unit = {},
    val onPercentChangeFinished: () -> Unit = {},
    val onThemeSelect: (BarTheme) -> Unit = {},
    val onModeSelect: (DisplayMode) -> Unit = {},
    val onSamsungModeSelect: (SamsungNowBarMode) -> Unit = {},
    val onThicknessSelect: (BarThickness) -> Unit = {},
    val onPost: () -> Unit = {},
    val onRemove: () -> Unit = {},
    val onOpenLiveUpdateSettings: () -> Unit = {},
    val onRequestCalendarAccess: () -> Unit = {},
    val onAutoEnabledChange: (Boolean) -> Unit = {},
)

@Composable
fun TestScreenContent(
    state: TestScreenState,
    callbacks: TestScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val yes = stringResource(R.string.status_yes)
    val no = stringResource(R.string.status_no)
    fun yesNo(value: Boolean) = if (value) yes else no

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.test_title), style = MaterialTheme.typography.headlineSmall)

        Text(stringResource(R.string.status_notifications, yesNo(state.notificationsEnabled)))
        Text(stringResource(R.string.status_live_updates, yesNo(state.liveUpdatesAllowed)))
        Text(
            stringResource(
                R.string.status_last_post,
                state.lastPostPromoted?.let(::yesNo) ?: stringResource(R.string.status_not_posted),
            )
        )

        OutlinedButton(
            onClick = callbacks.onOpenLiveUpdateSettings,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.open_live_update_settings)) }

        HorizontalDivider()

        Text(stringResource(R.string.calendar_heading), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.status_calendar, yesNo(state.calendarAllowed)))
        if (!state.calendarAllowed) {
            OutlinedButton(
                onClick = callbacks.onRequestCalendarAccess,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.allow_calendar_access)) }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = state.autoEnabled,
                    onValueChange = callbacks.onAutoEnabledChange,
                    role = Role.Switch,
                ),
        ) {
            Text(stringResource(R.string.auto_switch), modifier = Modifier.weight(1f))
            Spacer(Modifier.padding(4.dp))
            Switch(checked = state.autoEnabled, onCheckedChange = null)
        }
        if (state.autoEnabled) {
            val current = state.currentEvent
            Text(
                if (current != null) {
                    stringResource(R.string.current_event, current.title, current.percent)
                } else {
                    stringResource(R.string.no_current_event)
                }
            )
        }

        HorizontalDivider()

        Text(stringResource(R.string.preview_heading), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.progress_label, clampPercent(state.percent)))
        Slider(
            value = clampPercent(state.percent).toFloat(),
            onValueChange = { callbacks.onPercentChange(it.roundToInt()) },
            onValueChangeFinished = callbacks.onPercentChangeFinished,
            valueRange = 0f..MAX_PROGRESS.toFloat(),
        )

        Text(stringResource(R.string.theme_heading), style = MaterialTheme.typography.titleMedium)
        BarTheme.entries.forEach { option ->
            Choice(
                label = stringResource(if (option == BarTheme.GRAY) R.string.theme_gray else R.string.theme_black),
                selected = state.theme == option,
                onSelect = { callbacks.onThemeSelect(option) },
            )
        }

        Text(stringResource(R.string.mode_heading), style = MaterialTheme.typography.titleMedium)
        DisplayMode.entries.forEach { option ->
            Choice(
                label = stringResource(
                    if (option == DisplayMode.DETAILED) R.string.mode_detailed else R.string.mode_bar_only
                ),
                selected = state.mode == option,
                onSelect = { callbacks.onModeSelect(option) },
            )
        }

        Text(stringResource(R.string.samsung_heading), style = MaterialTheme.typography.titleMedium)
        SamsungNowBarMode.entries.forEach { option ->
            Choice(
                label = stringResource(
                    when (option) {
                        SamsungNowBarMode.OFF -> R.string.samsung_off
                        SamsungNowBarMode.TEXT_BAR -> R.string.samsung_text_bar
                        SamsungNowBarMode.CUSTOM_VIEW -> R.string.samsung_custom_view
                    }
                ),
                selected = state.samsungMode == option,
                onSelect = { callbacks.onSamsungModeSelect(option) },
            )
        }

        Text(stringResource(R.string.thickness_heading), style = MaterialTheme.typography.titleMedium)
        BarThickness.entries.forEach { option ->
            Choice(
                label = stringResource(
                    when (option) {
                        BarThickness.THIN -> R.string.thickness_thin
                        BarThickness.MEDIUM -> R.string.thickness_medium
                        BarThickness.THICK -> R.string.thickness_thick
                    }
                ),
                selected = state.thickness == option,
                onSelect = { callbacks.onThicknessSelect(option) },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = callbacks.onPost, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.post_update))
            }
            OutlinedButton(onClick = callbacks.onRemove, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.remove))
            }
        }

        Text(stringResource(R.string.lock_hint), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onSelect: () -> Unit) {
    // The whole row is one selectable node, so a tap on the label also selects.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label)
    }
}
