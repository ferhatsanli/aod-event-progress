package com.ferhat.aodeventprogress

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ferhat.aodeventprogress.ui.theme.AODEventProgressTheme
import kotlinx.coroutines.delay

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

/** Stateful wrapper that connects [TestScreenContent] to the real notifier. */
@Composable
private fun TestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notifier = remember { LiveUpdateNotifier(context) }
    var state by remember { mutableStateOf(TestScreenState()) }
    var postCount by remember { mutableIntStateOf(0) }

    fun refreshStatus() {
        state = state.copy(
            notificationsEnabled = notifier.notificationsEnabled(),
            liveUpdatesAllowed = notifier.canPostPromoted(),
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshStatus() }

    LifecycleResumeEffect(Unit) {
        refreshStatus()
        onPauseOrDispose { }
    }

    // Read back whether the system promoted the notification, shortly after posting.
    LaunchedEffect(postCount) {
        if (postCount == 0) return@LaunchedEffect
        delay(500)
        state = state.copy(lastPostPromoted = notifier.isCurrentlyPromoted())
    }

    fun post() {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        notifier.post(
            EventProgress(
                title = context.getString(R.string.test_event_title),
                timeRange = context.getString(R.string.test_event_time_range),
                percent = state.percent,
            ),
            state.theme,
            state.mode,
        )
        postCount++
    }

    TestScreenContent(
        state = state,
        callbacks = TestScreenCallbacks(
            onPercentChange = { state = state.copy(percent = clampPercent(it)) },
            // Live preview while testing: once something is posted, the slider updates it.
            onPercentChangeFinished = { if (state.lastPostPromoted != null) post() },
            onThemeSelect = { state = state.copy(theme = it) },
            onModeSelect = { state = state.copy(mode = it) },
            onPost = ::post,
            onRemove = {
                notifier.cancel()
                state = state.copy(lastPostPromoted = null)
            },
            onOpenLiveUpdateSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            },
        ),
        modifier = modifier,
    )
}
