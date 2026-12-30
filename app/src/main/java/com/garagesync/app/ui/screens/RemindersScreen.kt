package com.garagesync.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentRed
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.AccentPink
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    viewModel: GarageSyncViewModel,
    vehicleId: String,
    onBack: () -> Unit,
) {
    val vehicles by viewModel.vehicles.collectAsState()
    val vehicle = vehicles.firstOrNull { it.id == vehicleId }
    val fuelEntries by viewModel.fuelEntriesFlow(vehicleId).collectAsState(initial = emptyList())
    val documents by viewModel.documentsFlow(vehicleId).collectAsState(initial = emptyList())
    val customReminders by viewModel.customRemindersFlow(vehicleId).collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }

    val lastOdometer = fuelEntries.firstOrNull()?.odometerKm
    val expiringDocs = documents.filter { doc ->
        doc.expiryMillis?.let { it - System.currentTimeMillis() <= TimeUnit.DAYS.toMillis(60) } ?: false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Reminders", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = AccentPink) {
                Icon(Icons.Filled.Add, contentDescription = "Add reminder")
            }
        },
    ) { innerPadding ->
        val hasNextService = vehicle?.nextServiceDueKm != null
        val hasAnyReminder = hasNextService || expiringDocs.isNotEmpty() || customReminders.isNotEmpty()
        if (!hasAnyReminder) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(80.dp))
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = AccentPink, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No reminders right now", color = OnSurfaceMutedDark)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Set a next-service odometer, add a document with an expiry date, or tap + to add your own",
                    color = OnSurfaceMutedDark,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
            ) {
                if (hasNextService) {
                    item {
                        val dueKm = vehicle?.nextServiceDueKm
                        ReminderRow(
                            icon = Icons.Filled.Build,
                            title = "Service due at ${dueKm?.roundToInt()} km",
                            subtitle = listOfNotNull(
                                lastOdometer?.let { "Currently at ${it.roundToInt()} km" },
                                vehicle?.nextServiceNote?.takeIf { it.isNotBlank() },
                            ).joinToString(" \u00B7 "),
                            urgent = lastOdometer != null && dueKm != null && lastOdometer >= dueKm,
                        )
                    }
                }
                items(expiringDocs) { doc ->
                    ReminderRow(
                        icon = Icons.Filled.Description,
                        title = doc.title,
                        subtitle = doc.expiryMillis?.let { "Expires ${formatDate(it)}" }.orEmpty(),
                        urgent = true,
                    )
                }
                items(customReminders) { reminder ->
                    val urgentByDate = reminder.dueAtMillis?.let { it <= System.currentTimeMillis() } ?: false
                    val urgentByKm = reminder.dueAtKm != null && lastOdometer != null && lastOdometer >= reminder.dueAtKm
                    ReminderRow(
                        icon = Icons.Filled.NotificationsActive,
                        title = reminder.title,
                        subtitle = listOfNotNull(
                            reminder.dueAtMillis?.let { "Due ${formatDate(it)}" },
                            reminder.dueAtKm?.let { "Due at ${it.roundToInt()} km" },
                            reminder.notes.takeIf { it.isNotBlank() },
                        ).joinToString(" \u00B7 "),
                        urgent = urgentByDate || urgentByKm,
                        onDelete = { viewModel.deleteCustomReminder(vehicleId, reminder.id) },
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddReminderDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, dueAtMillis, dueAtKm, notes ->
                viewModel.addCustomReminder(vehicleId, title, dueAtMillis, dueAtKm, notes) { showAddDialog = false }
            },
        )
    }
}

@Composable
private fun ReminderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    urgent: Boolean,
    onDelete: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background((if (urgent) AccentRed else AccentPink).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (urgent) AccentRed else AccentPink, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = OnSurfaceMutedDark)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = AccentRed)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, dueAtMillis: Long?, dueAtKm: Double?, notes: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var useKm by remember { mutableStateOf(false) }
    var dueDateMillis by remember { mutableStateOf(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30)) }
    var dueKmText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val canSave = title.isNotBlank() && (!useKm || dueKmText.toDoubleOrNull() != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Change tyres)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !useKm, onClick = { useKm = false }, label = { Text("By date") })
                    FilterChip(selected = useKm, onClick = { useKm = true }, label = { Text("By odometer") })
                }
                if (useKm) {
                    OutlinedTextField(
                        value = dueKmText,
                        onValueChange = { input -> dueKmText = input.filter { it.isDigit() || it == '.' } },
                        label = { Text("Due at odometer (km)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = formatDate(dueDateMillis),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Due date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showDatePicker = true },
                                ),
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(
                        title.trim(),
                        if (useKm) null else dueDateMillis,
                        if (useKm) dueKmText.toDoubleOrNull() else null,
                        notes.trim(),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { dueDateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
