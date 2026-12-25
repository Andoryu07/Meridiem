package io.github.andoryu07.meridiem.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.andoryu07.meridiem.BuildConfig
import io.github.andoryu07.meridiem.R
import io.github.andoryu07.meridiem.core.TimeBand
import io.github.andoryu07.meridiem.core.TimeText
import io.github.andoryu07.meridiem.data.Prefs
import io.github.andoryu07.meridiem.data.ThemeMode
import java.time.LocalDate

@Composable
fun SettingsScreen(
    prefs: Prefs, is24: Boolean, notificationsAllowed: Boolean, bottomInset: PaddingValues,
    onBack: () -> Unit, onChange: ((Prefs) -> Prefs) -> Unit, onExport: (android.net.Uri) -> Unit, onImport: (android.net.Uri) -> Unit,
) {
    val tones = LocalTones.current
    val context = LocalContext.current
    var pickBrief by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf<android.net.Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(onExport) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restore = it }

    Column(
        Modifier.fillMaxSize().background(tones.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottomInset),
    ) {
        Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(R.drawable.ic_left, "Back", onClick = onBack)
            Text("Settings", style = MaterialTheme.typography.displaySmall, color = tones.ink)
        }

        SectionHeader("Reminders", color = tones.ink)
        if (!notificationsAllowed) {
            Line("Notifications are off", "Reminders can't be shown until you turn them on.", warn = true) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
        Choice("New timed tasks remind me", listOf(null, 0, 5, 10, 30, 60), prefs.defaultReminder, { it?.let(TimeText::reminder) ?: "Never" }) { v ->
            onChange { it.copy(defaultReminder = v) }
        }
        Choice("Snooze for", listOf(5, 10, 15, 30, 60), prefs.snoozeMinutes, { TimeText.span(it.toLong()) }) { v -> onChange { it.copy(snoozeMinutes = v) } }
        Toggle("Morning brief", "One notification with the day ahead", prefs.briefOn) { v -> onChange { it.copy(briefOn = v) } }
        if (prefs.briefOn) Line("Brief at ${TimeText.clock(prefs.briefMinute, is24)}", "Tap to change") { pickBrief = true }

        SectionHeader("Finishing a task", color = tones.ink)
        Toggle("Chime", "Climbs a note with each task you finish that day", prefs.sound) { v -> onChange { it.copy(sound = v) } }
        Toggle("Vibration", null, prefs.haptics) { v -> onChange { it.copy(haptics = v) } }

        SectionHeader("Appearance", color = tones.ink)
        Choice("Theme", ThemeMode.entries, prefs.theme, { it.label }) { v -> onChange { it.copy(theme = v) } }

        SectionHeader("Backup", color = tones.ink)
        Line("Save a backup", "Everything in one JSON file, kept wherever you like") { export.launch("meridiem-${LocalDate.now()}.json") }
        Line("Restore a backup", "Replaces what's in the app now") { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }

        Text(
            "Meridiem ${BuildConfig.VERSION_NAME}. Works offline, with no account, ads or tracking.",
            Modifier.padding(20.dp), style = MaterialTheme.typography.bodySmall, color = tones.muted,
        )
    }

    if (pickBrief) TimeDialog(prefs.briefMinute, is24, { pickBrief = false }) { v -> onChange { it.copy(briefMinute = v) } }
    restore?.let { uri ->
        AlertDialog(
            onDismissRequest = { restore = null },
            title = { Text("Replace everything?") },
            text = { Text("The tasks and lists in the app now are removed and the backup takes their place.") },
            confirmButton = {
                TextButton({
                    onImport(uri)
                    restore = null
                }) { Text("Replace", color = tones.late) }
            },
            dismissButton = { TextButton({ restore = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Line(title: String, detail: String?, warn: Boolean = false, onClick: () -> Unit) {
    val tones = LocalTones.current
    Column(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = if (warn) tones.late else tones.ink)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = tones.muted)
    }
}

@Composable
private fun Toggle(title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    val tones = LocalTones.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tones.ink)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = tones.muted)
        }
        Switch(
            on, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = TimeBand.GOLDEN.solid, checkedThumbColor = TimeBand.GOLDEN.ink,
                uncheckedTrackColor = tones.raised, uncheckedThumbColor = tones.muted, uncheckedBorderColor = tones.raised,
            ),
        )
    }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, value: T, label: (T) -> String, onPick: (T) -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyLarge, color = LocalTones.current.ink)
        Row(
            Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { options.forEach { o -> Pill(label(o), o == value) { onPick(o) } } }
    }
}
