package com.garagesync.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.garagesync.app.ui.GarageSyncViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDashboardScreen(
    viewModel: GarageSyncViewModel,
    vehicleId: String,
    onAddFuel: (String) -> Unit,
    onEditEntry: (String, String) -> Unit,
    onOpenService: (String) -> Unit,
    onOpenPapers: (String) -> Unit,
    onOpenReminders: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onBack: () -> Unit,
) {
    val entries by viewModel.fuelEntriesFlow(vehicleId).collectAsState(initial = emptyList())
    val vehicles by viewModel.vehicles.collectAsState()
    val vehicle = vehicles.firstOrNull { it.id == vehicleId }
    var showReminderDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(vehicle?.name ?: "Vehicle", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            dashboardBody(
                vehicleName = vehicle?.name ?: "Vehicle",
                entries = entries,
                nextServiceDueKm = vehicle?.nextServiceDueKm,
                nextServiceNote = vehicle?.nextServiceNote.orEmpty(),
                onAddFuel = { onAddFuel(vehicleId) },
                onOpenService = { onOpenService(vehicleId) },
                onOpenPapers = { onOpenPapers(vehicleId) },
                onOpenReminders = { onOpenReminders(vehicleId) },
                onOpenDetails = { onOpenDetails(vehicleId) },
                onEditEntry = { entryId -> onEditEntry(vehicleId, entryId) },
                onSetReminder = { showReminderDialog = true },
            )
        }
    }

    if (showReminderDialog) {
        NextServiceDialog(
            initialDueKm = vehicle?.nextServiceDueKm,
            initialNote = vehicle?.nextServiceNote.orEmpty(),
            onDismiss = { showReminderDialog = false },
            onSave = { dueKm, note ->
                viewModel.setNextServiceReminder(vehicleId, dueKm, note) { showReminderDialog = false }
            },
        )
    }
}
