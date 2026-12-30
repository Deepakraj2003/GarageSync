package com.garagesync.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.FuelFillReport
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentOrange
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFuelScreen(viewModel: GarageSyncViewModel, vehicleId: String, editingEntryId: String?, onBack: () -> Unit) {
    val entries by viewModel.fuelEntriesFlow(vehicleId).collectAsState(initial = emptyList())
    val editingEntry = remember(editingEntryId, entries) { entries.firstOrNull { it.id == editingEntryId } }

    var odometer by remember(editingEntry) { mutableStateOf(editingEntry?.odometerKm?.toCleanString() ?: "") }
    var litres by remember(editingEntry) { mutableStateOf(editingEntry?.litres?.toCleanString() ?: "") }
    var amount by remember(editingEntry) { mutableStateOf(editingEntry?.amount?.toCleanString() ?: "") }
    var fuelStation by remember(editingEntry) { mutableStateOf(editingEntry?.fuelStation ?: "") }
    var dateMillis by remember(editingEntry) {
        mutableStateOf(editingEntry?.dateMillis?.takeIf { it > 0 } ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var fillReport by remember { mutableStateOf<FuelFillReport?>(null) }
    var showReport by remember { mutableStateOf(false) }

    val isSaving by viewModel.isSaving.collectAsState()
    val odometerValue = odometer.toDoubleOrNull()
    val litresValue = litres.toDoubleOrNull()
    val amountValue = amount.toDoubleOrNull()
    val canSave = odometerValue != null && litresValue != null && amountValue != null && !isSaving

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (editingEntryId != null) "Edit fuel entry" else "Add fuel entry", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AccentOrange.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(32.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            DateField(dateMillis = dateMillis, onClick = { showDatePicker = true })

            OutlinedTextField(
                value = odometer,
                onValueChange = { odometer = it },
                label = { Text("Odometer (km)") },
                leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
            OutlinedTextField(
                value = litres,
                onValueChange = { litres = it },
                label = { Text("Litres") },
                leadingIcon = { Icon(Icons.Filled.LocalGasStation, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount paid") },
                leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
            OutlinedTextField(
                value = fuelStation,
                onValueChange = { fuelStation = it },
                label = { Text("Fuel station name (optional)") },
                placeholder = { Text("e.g. Indian Oil, Shell") },
                leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )

            Button(
                onClick = {
                    if (editingEntry != null) {
                        viewModel.updateFuelEntry(
                            vehicleId = vehicleId,
                            entryId = editingEntry.id,
                            odometerKm = odometerValue!!,
                            litres = litresValue!!,
                            amount = amountValue!!,
                            fuelStation = fuelStation.trim(),
                            dateMillis = dateMillis,
                            onDone = onBack,
                        )
                    } else {
                        viewModel.addFuelEntry(
                            vehicleId = vehicleId,
                            odometerKm = odometerValue!!,
                            litres = litresValue!!,
                            amount = amountValue!!,
                            fuelStation = fuelStation.trim(),
                            dateMillis = dateMillis,
                            onDone = { report ->
                                fillReport = report
                                showReport = true
                            },
                        )
                    }
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(top = 24.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(20.dp)
                            .padding(end = 8.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                }
                Text(if (editingEntry != null) "Save changes" else "Save")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { dateMillis = it }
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

    if (showReport) {
        MileageReportDialog(
            report = fillReport,
            onDismiss = {
                showReport = false
                onBack()
            },
        )
    }
}

@Composable
private fun MileageReportDialog(report: FuelFillReport?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fill-up saved") },
        text = {
            if (report?.mileageKmPerLitre != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReportStatRow("Distance travelled", "${report.distanceKm?.roundToOneDecimal()} km")
                    ReportStatRow("Mileage", "${report.mileageKmPerLitre.roundToOneDecimal()} km/l")
                    ReportStatRow("Cost per km", "\u20B9${report.costPerKm?.roundToTwoDecimals()}")
                }
            } else {
                Text(
                    "This is your first fill-up for this vehicle. Add another one to start seeing mileage reports.",
                    color = OnSurfaceMutedDark,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
private fun ReportStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = OnSurfaceMutedDark)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

private fun Double.roundToOneDecimal(): Double = (this * 10).roundToInt() / 10.0
private fun Double.roundToTwoDecimals(): Double = (this * 100).roundToInt() / 100.0

@Composable
private fun DateField(dateMillis: Long, onClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = formatDate(dateMillis),
            onValueChange = {},
            readOnly = true,
            label = { Text("Date") },
            leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
        )
    }
}

private fun Double.toCleanString(): String =
    if (this == Math.floor(this)) this.toLong().toString() else this.toString()
