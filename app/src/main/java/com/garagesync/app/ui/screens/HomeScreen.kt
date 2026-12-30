package com.garagesync.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentBlue
import com.garagesync.app.ui.theme.AccentPink
import com.garagesync.app.ui.theme.AccentPurple
import com.garagesync.app.ui.theme.AccentTeal
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.OrangePrimaryDark
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    viewModel: GarageSyncViewModel,
    onAddFuel: (String) -> Unit,
    onEditEntry: (String, String) -> Unit,
    onOpenService: (String) -> Unit,
    onOpenPapers: (String) -> Unit,
    onOpenReminders: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val entries by viewModel.fuelEntries.collectAsState()
    val vehicleId = viewModel.vehicleId.collectAsState().value
    val vehicles by viewModel.vehicles.collectAsState()
    val vehicle = vehicles.firstOrNull { it.id == vehicleId }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showAddVehicleDialog by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "GarageSync", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = { /* notifications: coming soon */ }) {
                            Icon(Icons.Filled.NotificationsNone, contentDescription = "Notifications", tint = OnSurfaceMutedDark)
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = OnSurfaceMutedDark)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (vehicleId == null) {
            item {
                EmptyGarageCard(onAddVehicle = { showAddVehicleDialog = true })
            }
        } else {
            dashboardBody(
                vehicleName = vehicle?.name ?: "My Vehicle",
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

    if (showReminderDialog && vehicleId != null) {
        NextServiceDialog(
            initialDueKm = vehicle?.nextServiceDueKm,
            initialNote = vehicle?.nextServiceNote.orEmpty(),
            onDismiss = { showReminderDialog = false },
            onSave = { dueKm, note ->
                viewModel.setNextServiceReminder(vehicleId, dueKm, note) { showReminderDialog = false }
            },
        )
    }

    if (showAddVehicleDialog) {
        AddVehicleDialog(
            onDismiss = { showAddVehicleDialog = false },
            onSave = { name, makeModel ->
                viewModel.createVehicle(name, makeModel) { showAddVehicleDialog = false }
            },
        )
    }
}

@Composable
private fun EmptyGarageCard(onAddVehicle: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = OnSurfaceMutedDark)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("No vehicles yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Add your vehicle to start tracking fuel, service and papers.",
            style = MaterialTheme.typography.bodySmall,
            color = OnSurfaceMutedDark,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onAddVehicle, shape = RoundedCornerShape(16.dp)) {
            Text("Add your vehicle")
        }
    }
}

internal fun LazyListScope.dashboardBody(
    vehicleName: String,
    entries: List<FuelEntry>,
    nextServiceDueKm: Double?,
    nextServiceNote: String,
    onAddFuel: () -> Unit,
    onOpenService: () -> Unit,
    onOpenPapers: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenDetails: () -> Unit,
    onEditEntry: (String) -> Unit,
    onSetReminder: () -> Unit,
    onVehicleClick: (() -> Unit)? = null,
) {
    val lastOdometer = entries.firstOrNull()?.odometerKm
    val latestMileage = entries.firstOrNull { it.mileageKmPerLitre != null }?.mileageKmPerLitre
    val monthlySpend = entries.filter { it.isThisMonth() }.sumOf { it.amount }
    val totalSpend = entries.sumOf { it.amount }
    val avgMileage = entries.mapNotNull { it.mileageKmPerLitre }.takeIf { it.isNotEmpty() }?.average()
    val latestCostPerKm = entries.firstOrNull { it.costPerKm != null }?.costPerKm

    item {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            VehicleCard(vehicleName = vehicleName, lastOdometer = lastOdometer, onClick = onVehicleClick)

            Spacer(modifier = Modifier.height(16.dp))
            OverviewCard(
                lastOdometer = lastOdometer,
                latestMileage = latestMileage,
                monthlySpend = monthlySpend,
                totalSpend = totalSpend,
                avgMileage = avgMileage,
                latestCostPerKm = latestCostPerKm,
            )

            Spacer(modifier = Modifier.height(20.dp))
            QuickActionsGrid(
                onAddFuel = onAddFuel,
                onOpenService = onOpenService,
                onOpenPapers = onOpenPapers,
                onOpenReminders = onOpenReminders,
                onOpenDetails = onOpenDetails,
            )

            Spacer(modifier = Modifier.height(16.dp))
            NextServiceCard(
                currentOdometer = lastOdometer,
                dueKm = nextServiceDueKm,
                note = nextServiceNote,
                onSetReminder = onSetReminder,
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Recent fuel entries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    items(entries) { entry ->
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            FuelEntryRow(entry, onClick = { onEditEntry(entry.id) })
        }
    }

    item { Spacer(modifier = Modifier.height(24.dp)) }
}

@Composable
private fun VehicleCard(vehicleName: String, lastOdometer: Double?, onClick: (() -> Unit)?) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(vehicleName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = lastOdometer?.let { "${it.roundToInt()} km on the clock" } ?: "No entries yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceMutedDark,
                )
            }
            if (onClick != null) {
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OnSurfaceMutedDark)
            }
        }
    }
}

@Composable
private fun OverviewCard(
    lastOdometer: Double?,
    latestMileage: Double?,
    monthlySpend: Double,
    totalSpend: Double,
    avgMileage: Double?,
    latestCostPerKm: Double?,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                OverviewCell(modifier = Modifier.weight(1f), label = "Odometer", value = lastOdometer?.let { "${it.roundToInt()} km" } ?: "--")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                OverviewCell(modifier = Modifier.weight(1f), label = "Mileage", value = latestMileage?.let { "${(it * 10).roundToInt() / 10.0} km/l" } ?: "--")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                OverviewCell(modifier = Modifier.weight(1f), label = "Avg mileage", value = avgMileage?.let { "${(it * 10).roundToInt() / 10.0} km/l" } ?: "--")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                OverviewCell(modifier = Modifier.weight(1f), label = "This month", value = "\u20B9${monthlySpend.roundToInt()}")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                OverviewCell(modifier = Modifier.weight(1f), label = "Total spent", value = "\u20B9${totalSpend.roundToInt()}")
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                OverviewCell(modifier = Modifier.weight(1f), label = "Cost / km", value = latestCostPerKm?.let { "\u20B9${(it * 100).roundToInt() / 100.0}" } ?: "--")
            }
        }
    }
}

@Composable
private fun OverviewCell(modifier: Modifier = Modifier, label: String, value: String) {
    Column(
        modifier = modifier.padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMutedDark)
    }
}

@Composable
private fun QuickActionsGrid(
    onAddFuel: () -> Unit,
    onOpenService: () -> Unit,
    onOpenPapers: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(modifier = Modifier.weight(1f), icon = Icons.Filled.LocalGasStation, label = "Fuel Tracker", accentColor = OrangePrimaryDark, onClick = onAddFuel)
            QuickActionTile(modifier = Modifier.weight(1f), icon = Icons.Filled.Build, label = "Service", accentColor = AccentBlue, onClick = onOpenService)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(modifier = Modifier.weight(1f), icon = Icons.Filled.Lock, label = "Vault", accentColor = AccentPurple, onClick = onOpenPapers)
            QuickActionTile(modifier = Modifier.weight(1f), icon = Icons.Filled.NotificationsActive, label = "Reminders", accentColor = AccentPink, onClick = onOpenReminders)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(modifier = Modifier.weight(1f), icon = Icons.Filled.Info, label = "Details", accentColor = AccentTeal, onClick = onOpenDetails)
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NextServiceCard(currentOdometer: Double?, dueKm: Double?, note: String, onSetReminder: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Next service", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onSetReminder) {
                    Text(if (dueKm != null) "Edit" else "Set", color = OrangePrimaryDark)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            val progress = if (dueKm != null && dueKm > 0 && currentOdometer != null) {
                (currentOdometer / dueKm).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.outline),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(OrangePrimaryDark),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (dueKm != null) {
                    "Due at ${dueKm.roundToInt()} km" + if (note.isNotBlank()) " \u00B7 $note" else ""
                } else {
                    "Add a due odometer to get reminders"
                },
                style = MaterialTheme.typography.bodySmall,
                color = OnSurfaceMutedDark,
            )
        }
    }
}

@Composable
internal fun NextServiceDialog(
    initialDueKm: Double?,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (Double?, String) -> Unit,
) {
    var dueKm by remember { mutableStateOf(initialDueKm?.let { if (it == Math.floor(it)) it.toLong().toString() else it.toString() } ?: "") }
    var note by remember { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set next service") },
        text = {
            Column {
                OutlinedTextField(
                    value = dueKm,
                    onValueChange = { dueKm = it },
                    label = { Text("Due odometer (km)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(dueKm.toDoubleOrNull(), note) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
internal fun FuelEntryRow(entry: FuelEntry, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                    .background(OrangePrimaryDark.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = OrangePrimaryDark, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("${entry.odometerKm.roundToInt()} km \u00B7 ${entry.litres} L", fontWeight = FontWeight.SemiBold)
                val dateText = entry.dateMillis.takeIf { it > 0 }?.let { formatDate(it) }
                val mileageText = entry.mileageKmPerLitre?.let { "${(it * 10).roundToInt() / 10.0} km/l" } ?: "First entry"
                Text(
                    text = listOfNotNull(dateText, mileageText).joinToString(" \u00B7 "),
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceMutedDark,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("\u20B9${entry.amount.roundToInt()}", fontWeight = FontWeight.Bold)
                if (entry.isPending) {
                    Text("Syncing\u2026", style = MaterialTheme.typography.labelMedium, color = OrangePrimaryDark)
                }
            }
        }
    }
}

internal fun formatDate(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

private fun FuelEntry.isThisMonth(): Boolean {
    val entryCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
    val nowCal = Calendar.getInstance()
    return entryCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        entryCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)
}
