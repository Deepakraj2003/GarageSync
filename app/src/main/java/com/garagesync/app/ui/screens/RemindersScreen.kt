package com.garagesync.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import com.garagesync.app.data.logic.*
import com.garagesync.app.data.model.*
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.components.*
import com.garagesync.app.ui.theme.*
import com.garagesync.app.util.*
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.garagesync.app.work.ReminderWorker
import java.time.LocalDate

/** Asks once there is something to be reminded about. Android ignores repeat requests after a refusal. */
@Composable
fun NotificationPermission(needed: Boolean) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(needed) {
        if (needed && !asked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderWorker.canNotify(context)) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
fun RemindersScreen(viewModel: GarageSyncViewModel, data: VehicleData, onBack: () -> Unit, go: (String) -> Unit) {
    val documents by viewModel.documents.collectAsState()
    val custom by viewModel.reminders.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val items = remember(data.vehicle, documents, custom) { reminderItems(data.vehicle, documents, custom) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var renewing by remember { mutableStateOf<ReminderItem?>(null) }
    var opened by remember { mutableStateOf<ReminderItem?>(null) }
    NotificationPermission(needed = items.isNotEmpty())

    fun finish(item: ReminderItem) {
        when (item.kind) {
            ReminderKind.DOCUMENT -> renewing = item
            ReminderKind.SERVICE -> go("new/service?done=true")
            ReminderKind.CUSTOM -> viewModel.deleteReminder(data.vehicle.id, item.id)
        }
    }

    Page("Reminders", onBack) {
        val first = items.firstOrNull { it.dueMillis != null }
        if (first != null) {
            val days = daysUntil(first.dueMillis!!)
            Hero(gap = 18.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Label(first.title, size = 16f, weight = 500, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        val plural = if (kotlin.math.abs(days) == 1) "day" else "days"
                        if (days == 0) Figure("Due today", 44)
                        else FigureWithUnit(number(kotlin.math.abs(days).toDouble()), "$plural ${if (days > 0) "left" else "overdue"}", 54, 22)
                    }
                    Label(fullDate(first.dueMillis), color = colors.heroMuted)
                }
                FilledButton(if (first.kind == ReminderKind.DOCUMENT) "Mark as renewed" else "Mark as done", { finish(first) })
            }
        } else {
            Hero {
                Label("Nothing due soon", size = 22f, weight = 600)
                Label(
                    "Add an expiry date to insurance or PUC in the Vault, or add your own reminder below.",
                    Modifier.padding(top = 4.dp), color = colors.heroMuted,
                )
            }
        }
        val soon = items.filter { it.dueMillis != null && daysUntil(it.dueMillis) in 0..60 }
        if (soon.isNotEmpty()) {
            Panel(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp)) {
                SectionTitle("Next 60 days")
                Timeline(soon)
            }
        }
        val rest = items.filter { it !== first }
        if (rest.isNotEmpty()) {
            Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 2.dp)) {
                rest.forEachIndexed { i, item ->
                    if (i > 0) Divider()
                    val left = item.dueKm?.let { it - data.odometer }
                    val (value, note) = item.dueMillis?.let(::daysLeftText)
                        ?: (km(kotlin.math.abs(left ?: 0.0)) to if ((left ?: 0.0) < 0) "over" else "left")
                    EntryRow(
                        item.title, item.dueMillis?.let(::fullDate) ?: "at ${km(item.dueKm ?: 0.0)}", value, note,
                        when (item.kind) {
                            ReminderKind.DOCUMENT -> Glyph.File
                            ReminderKind.SERVICE -> Glyph.Wrench
                            ReminderKind.CUSTOM -> Glyph.Bell
                        },
                    ) { opened = item }
                }
            }
        }
        Panel {
            SectionTitle("Remind me")
            val chosen = listOf(30, 7, 1).filter { it in prefs.reminderDays }
            Label(
                if (chosen.isEmpty() || !prefs.remindersOn) "Reminders are off"
                else joinWords(chosen.map { it.toString() }) + (if (chosen == listOf(1)) " day" else " days") + " before each due date",
                size = 14f, color = colors.muted,
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 7, 1).forEach { d ->
                    val on = prefs.remindersOn && d in prefs.reminderDays
                    Choice(if (d == 1) "1 day" else "$d days", on, {
                        viewModel.updatePrefs {
                            val base = if (it.remindersOn) it.reminderDays else emptySet()
                            it.copy(remindersOn = true, reminderDays = if (d in base) base - d else base + d)
                        }
                    }, Modifier.weight(1f), offBackground = colors.field, size = 15f)
                }
            }
        }
        OutlineButton("Add reminder", Glyph.Plus, { adding = true })
    }

    if (adding) AddReminderDialog(data.odometer, { viewModel.addReminder(data.vehicle.id, it); adding = false }) { adding = false }
    renewing?.let { item ->
        val base = maxOf(item.dueMillis!!.toLocalDate(), LocalDate.now())
        DateDialog(base.plusYears(1).toMillis(), { viewModel.setDocumentExpiry(data.vehicle.id, item.id, it) }) { renewing = null }
    }
    opened?.let { item ->
        AlertDialog(
            onDismissRequest = { opened = null },
            title = { Text(item.title) },
            text = {
                Column {
                    item.dueMillis?.let { Label("Due ${fullDate(it)}", size = 16f) }
                    item.dueKm?.let { Label("Due at ${km(it)}", size = 16f) }
                    if (item.notes.isNotBlank()) Label(item.notes, Modifier.padding(top = 8.dp), size = 16f, color = colors.muted)
                }
            },
            confirmButton = {
                TextButton(onClick = { opened = null; finish(item) }) {
                    Text(if (item.kind == ReminderKind.DOCUMENT) "Mark as renewed" else "Mark as done")
                }
            },
            dismissButton = { TextButton(onClick = { opened = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun Timeline(items: List<ReminderItem>) {
    val today = LocalDate.now()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp).height(82.dp)) {
        val width = maxWidth
        fun at(item: ReminderItem) = daysUntil(item.dueMillis!!) / 60f
        val labelWidth = 84.dp
        fun labelX(fraction: Float) = (width * fraction - labelWidth / 2).coerceIn(0.dp, width - labelWidth)
        @Composable
        fun Caption(text: String, fraction: Float, y: Dp, strong: Boolean) {
            val x = width * fraction
            val align = when {
                x < labelWidth / 2 -> androidx.compose.ui.text.style.TextAlign.Start
                x > width - labelWidth / 2 -> androidx.compose.ui.text.style.TextAlign.End
                else -> androidx.compose.ui.text.style.TextAlign.Center
            }
            Label(text, Modifier.offset(x = labelX(fraction), y = y).width(labelWidth), size = 14f, weight = if (strong) 600 else 400, color = if (strong) colors.ink else colors.muted, align = align, maxLines = 1)
        }
        Box(Modifier.offset(y = 40.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.line))
        Box(Modifier.offset(y = 40.dp).fillMaxWidth(at(items.first())).height(6.dp).clip(CircleShape).background(Amber))
        var lastLabelled = -1f
        val captions = mutableListOf<Float>()
        items.forEachIndexed { i, item ->
            val f = at(item)
            Box(
                Modifier.offset(x = width * f - 10.dp, y = 33.dp).size(20.dp).clip(CircleShape).background(if (i == 0) Amber else colors.card)
                    .border(3.dp, if (i == 0) Navy else colors.ink, CircleShape),
            )
            // Skip captions that would sit on top of the one before.
            if (lastLabelled < 0 || width * (f - lastLabelled) >= labelWidth) {
                Caption(item.shortTitle, f, 6.dp, strong = true)
                Caption(shortDate(item.dueMillis!!), f, 62.dp, strong = false)
                lastLabelled = f
                captions += f
            }
        }
        if (width * captions.first() >= labelWidth) Caption("Today", 0f, 62.dp, strong = false)
        if (width * (1f - captions.last()) >= labelWidth) Caption(shortDate(today.plusDays(60)), 1f, 62.dp, strong = false)
    }
}

@Composable
private fun AddReminderDialog(odometer: Double, onSave: (CustomReminder) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var byKm by rememberSaveable { mutableStateOf(false) }
    var dueMillis by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(30).toMillis()) }
    var dueKm by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val kmValue = parseNumber(dueKm)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("What for", title, { title = it }, placeholder = "Change tyres", onPanel = true)
                Segments(listOf("By date", "By km"), if (byKm) 1 else 0, { byKm = it == 1 }, height = 44.dp)
                if (byKm) {
                    Field("Due at", dueKm, { dueKm = it }, unit = "km", helper = "Now at ${km(odometer)}", onPanel = true, keyboard = KeyboardType.Decimal)
                } else {
                    OutlineButton(fullDate(dueMillis), Glyph.Bell, { pickingDate = true })
                }
                Field("Notes (optional)", notes, { notes = it }, onPanel = true)
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && (!byKm || kmValue != null),
                onClick = {
                    onSave(CustomReminder(title = title.trim(), dueAtMillis = dueMillis.takeIf { !byKm }, dueAtKm = kmValue.takeIf { byKm }, notes = notes.trim()))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (pickingDate) DateDialog(dueMillis, { dueMillis = it }) { pickingDate = false }
}
