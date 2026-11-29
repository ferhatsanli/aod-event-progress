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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ferhat.aodeventprogress.ui.theme.AODEventProgressTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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

@Composable
private fun TestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notifier = remember { LiveUpdateNotifier(context) }

    var percent by remember { mutableFloatStateOf(50f) }
    var theme by remember { mutableStateOf(BarTheme.GRAY) }
    var mode by remember { mutableStateOf(DisplayMode.DETAILED) }

    var notificationsOn by remember { mutableStateOf(false) }
    var promotedAllowed by remember { mutableStateOf(false) }
    var promotedNow by remember { mutableStateOf<Boolean?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    fun refreshStatus() {
        notificationsOn = notifier.notificationsEnabled()
        promotedAllowed = notifier.canPostPromoted()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshStatus() }

    LifecycleResumeEffect(Unit) {
        refreshStatus()
        onPauseOrDispose { }
    }

    // Read back whether the system promoted the notification, shortly after posting.
    LaunchedEffect(refreshTick) {
        if (refreshTick == 0) return@LaunchedEffect
        delay(500)
        promotedNow = notifier.isCurrentlyPromoted()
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
                title = "Test shift",
                timeRange = "08:00 → 11:00",
                percent = percent.roundToInt(),
            ),
            theme,
            mode,
        )
        refreshTick++
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Live Update test", style = MaterialTheme.typography.headlineSmall)

        StatusLine("Notifications enabled", notificationsOn)
        StatusLine("Live Updates allowed", promotedAllowed)
        Text(
            "Last post promoted: " + when (promotedNow) {
                null -> "not posted yet"
                true -> "yes"
                false -> "no"
            }
        )

        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Open Live Updates settings") }

        HorizontalDivider()

        Text("Progress: ${percent.roundToInt()}%")
        Slider(
            value = percent,
            onValueChange = { percent = it },
            onValueChangeFinished = { if (promotedNow != null) post() },
            valueRange = 0f..100f,
        )

        Text("Theme (empty part)", style = MaterialTheme.typography.titleMedium)
        BarTheme.entries.forEach { option ->
            Choice(
                label = if (option == BarTheme.GRAY) "Dark gray" else "Pure black",
                selected = theme == option,
                onSelect = { theme = option },
            )
        }

        Text("Display mode", style = MaterialTheme.typography.titleMedium)
        DisplayMode.entries.forEach { option ->
            Choice(
                label = if (option == DisplayMode.DETAILED) "Title, time and percentage" else "Bar only",
                selected = mode == option,
                onSelect = { mode = option },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { post() }, modifier = Modifier.weight(1f)) { Text("Post / update") }
            OutlinedButton(
                onClick = {
                    notifier.cancel()
                    promotedNow = null
                },
                modifier = Modifier.weight(1f),
            ) { Text("Remove") }
        }

        Text(
            "Lock the phone after posting and check the Now Bar on the AOD.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Text("$label: ${if (ok) "yes" else "no"}")
}

@Composable
private fun Choice(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label)
    }
}
