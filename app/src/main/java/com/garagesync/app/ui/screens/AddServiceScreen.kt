package com.garagesync.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.AccentBlue
import com.garagesync.app.util.AttachmentResult
import com.garagesync.app.util.prepareAttachment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServiceScreen(viewModel: GarageSyncViewModel, vehicleId: String, editingEntryId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val entries by viewModel.serviceEntriesFlow(vehicleId).collectAsState(initial = emptyList())
    val editingEntry = remember(editingEntryId, entries) { entries.firstOrNull { it.id == editingEntryId } }

    var odometer by remember(editingEntry) { mutableStateOf(editingEntry?.odometerKm?.toCleanString() ?: "") }
    var description by remember(editingEntry) { mutableStateOf(editingEntry?.description ?: "") }
    var cost by remember(editingEntry) { mutableStateOf(editingEntry?.cost?.toCleanString() ?: "") }
    var location by remember(editingEntry) { mutableStateOf(editingEntry?.location ?: "") }
    var dateMillis by remember(editingEntry) {
        mutableStateOf(editingEntry?.dateMillis?.takeIf { it > 0 } ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var billBase64 by remember(editingEntry) { mutableStateOf(editingEntry?.billBase64 ?: "") }
    var billMimeType by remember(editingEntry) { mutableStateOf(editingEntry?.billMimeType ?: "") }
    var billSizeBytes by remember(editingEntry) {
        mutableStateOf(editingEntry?.billBase64?.let { it.length * 3L / 4 } ?: 0L)
    }
    var isAttaching by remember { mutableStateOf(false) }

    val pickBill = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isAttaching = true
        when (val result = prepareAttachment(context, uri)) {
            is AttachmentResult.Success -> {
                billBase64 = result.base64
                billMimeType = result.mimeType
                billSizeBytes = result.sizeBytes
                isAttaching = false
            }
            AttachmentResult.TooLarge -> {
                isAttaching = false
                Toast.makeText(context, "File is too large. Try a smaller PDF or a photo instead.", Toast.LENGTH_LONG).show()
            }
            AttachmentResult.Unsupported -> {
                isAttaching = false
                Toast.makeText(context, "Only photos and PDFs are supported.", Toast.LENGTH_LONG).show()
            }
            AttachmentResult.Failed -> {
                isAttaching = false
                Toast.makeText(context, "Could not read that file.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val isSaving by viewModel.isSaving.collectAsState()
    val odometerValue = odometer.toDoubleOrNull()
    val costValue = cost.toDoubleOrNull()
    val canSave = odometerValue != null && costValue != null && description.isNotBlank() && !isSaving

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (editingEntryId != null) "Edit service entry" else "Add service entry", fontWeight = FontWeight.Bold) },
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
                    .background(AccentBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(32.dp))
            }

            Spacer(modifier = Modifier.height(20.dp))

            DateField(dateMillis = dateMillis, onClick = { showDatePicker = true })

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("What was done") },
                leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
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
                value = cost,
                onValueChange = { cost = it },
                label = { Text("Cost") },
                leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Service location (optional)") },
                leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            )

            Text(
                "Bill (optional)",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
            )
            if (billBase64.isBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isAttaching) {
                            pickBill.launch(arrayOf("image/*", "application/pdf"))
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isAttaching) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, tint = OnSurfaceMutedDark)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Add bill photo or PDF", color = OnSurfaceMutedDark)
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (billMimeType == "application/pdf") Icons.Filled.PictureAsPdf else Icons.Filled.Image,
                            contentDescription = null,
                            tint = AccentBlue,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (billMimeType == "application/pdf") "Bill PDF attached" else "Bill photo attached", fontWeight = FontWeight.Medium)
                            Text("${billSizeBytes / 1024} KB", style = MaterialTheme.typography.labelMedium, color = OnSurfaceMutedDark)
                        }
                        IconButton(onClick = { billBase64 = ""; billMimeType = ""; billSizeBytes = 0L }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove bill")
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (editingEntry != null) {
                        viewModel.updateServiceEntry(
                            vehicleId = vehicleId,
                            entryId = editingEntry.id,
                            odometerKm = odometerValue!!,
                            description = description.trim(),
                            cost = costValue!!,
                            location = location.trim(),
                            billBase64 = billBase64,
                            billMimeType = billMimeType,
                            dateMillis = dateMillis,
                            onDone = onBack,
                        )
                    } else {
                        viewModel.addServiceEntry(
                            vehicleId = vehicleId,
                            odometerKm = odometerValue!!,
                            description = description.trim(),
                            cost = costValue!!,
                            location = location.trim(),
                            billBase64 = billBase64,
                            billMimeType = billMimeType,
                            dateMillis = dateMillis,
                            onDone = onBack,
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
}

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
