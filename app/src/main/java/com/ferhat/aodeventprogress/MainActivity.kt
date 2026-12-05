package com.ferhat.aodeventprogress

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ferhat.aodeventprogress.ui.theme.AODEventProgressTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Phase 1 test screen: posts a fake event as a Live Update so we can check
 * how it looks in the Now Bar on the lock screen and the AOD.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AODEventProgressTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    TestScreen(Modifier.padding(innerPadding))
                }
            }
        }
    }
}

/** Stateful wrapper that connects [TestScreenContent] to the notifier, calendar and settings. */
@Composable
private fun TestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notifier = remember { LiveUpdateNotifier(context) }
    val store = remember { SettingsStore(context) }
    var state by remember {
        val saved = store.display
        mutableStateOf(
            TestScreenState(
                theme = saved.theme,
                mode = saved.mode,
                samsungMode = saved.samsungMode,
                thickness = saved.thickness,
                autoEnabled = store.autoEnabled,
            )
        )
    }
    var postCount by remember { mutableIntStateOf(0) }
    // Read in composition so they follow configuration changes (language, etc.).
    val eventTitle = stringResource(R.string.test_event_title)
    val eventTimeRange = stringResource(R.string.test_event_time_range)

    /**
     * Updates the status lines. Runs a real calendar update only when asked (by default when
     * automatic mode is on), so a preview is not removed while automatic mode is off.
     */
    fun refresh(runUpdate: Boolean = store.autoEnabled) {
        val result = if (runUpdate) refreshAll(context) else null
        state = state.copy(
            notificationsEnabled = notifier.notificationsEnabled(),
            liveUpdatesAllowed = notifier.canPostPromoted(),
            calendarAllowed = hasCalendarPermission(context),
            autoEnabled = store.autoEnabled,
            currentEvent = result?.shown,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh() }

    fun missingPermissions(): Array<String> =
        listOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_CALENDAR)
            .filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
            .toTypedArray()

    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }

    // Read back whether the system promoted the notification, shortly after posting.
    LaunchedEffect(postCount) {
        if (postCount == 0) return@LaunchedEffect
        delay(500.milliseconds)
        state = state.copy(lastPostPromoted = notifier.isCurrentlyPromoted())
    }

    /** Saves a style change; with automatic mode on, the real event is redrawn with it. */
    fun changeStyle(newState: TestScreenState) {
        state = newState
        store.display = newState.display
        if (store.autoEnabled) refresh()
    }

    fun post() {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            return
        }
        notifier.post(
            EventProgress(title = eventTitle, timeRange = eventTimeRange, percent = state.percent),
            state.display,
        )
        postCount++
    }

    TestScreenContent(
        state = state,
        callbacks = TestScreenCallbacks(
            onPercentChange = { state = state.copy(percent = clampPercent(it)) },
            // Live preview while testing: once something is posted, the slider updates it.
            onPercentChangeFinished = { if (state.lastPostPromoted != null) post() },
            onThemeSelect = { changeStyle(state.copy(theme = it)) },
            onModeSelect = { changeStyle(state.copy(mode = it)) },
            onSamsungModeSelect = { changeStyle(state.copy(samsungMode = it)) },
            onThicknessSelect = { changeStyle(state.copy(thickness = it)) },
            onPost = ::post,
            onRemove = {
                notifier.cancel()
                state = state.copy(lastPostPromoted = null)
            },
            onOpenLiveUpdateSettings = {
                context.startActivity(liveUpdateSettingsIntent(context.packageName))
            },
            onRequestCalendarAccess = {
                permissionLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
            },
            onAutoEnabledChange = { enabled ->
                store.autoEnabled = enabled
                val missing = missingPermissions()
                // Turning it off runs one update too, which removes the notification and alarm.
                if (enabled && missing.isNotEmpty()) permissionLauncher.launch(missing) else refresh(runUpdate = true)
            },
        ),
        modifier = modifier,
    )
}
