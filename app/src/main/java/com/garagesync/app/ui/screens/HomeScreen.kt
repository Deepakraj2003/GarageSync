package com.garagesync.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentOrange
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: GarageSyncViewModel,
    onAddFuel: () -> Unit,
    onSignOut: () -> Unit,
) {
    val entries by viewModel.fuelEntries.collectAsState()

    val latestMileage = entries.firstOrNull { it.mileageKmPerLitre != null }?.mileageKmPerLitre
    val monthlySpend = entries.filter { it.isThisMonth() }.sumOf { it.amount }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("GarageSync") },
            actions = {
                IconButton(onClick = onSignOut) {
                    Icon(Icons.Filled.Logout, contentDescription = "Sign out")
                }
            },
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Mileage",
                    value = latestMileage?.let { "${(it * 10).roundToInt() / 10.0} km/l" } ?: "--",
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "This month",
                    value = "\u20B9${monthlySpend.roundToInt()}",
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Next service",
                    value = "Not set",
                    highlighted = true,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onAddFuel,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.LocalGasStation, contentDescription = null)
                    Spacer(modifier = Modifier.height(0.dp))
                    Text(" Fuel")
                }
                OutlinedButton(
                    onClick = { /* Add Service: coming soon */ },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null)
                    Text(" Service")
                }
                OutlinedButton(
                    onClick = { /* Papers & reminders: coming soon */ },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null)
                    Text(" Papers")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Recent fuel entries", style = MaterialTheme.typography.titleMedium)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            items(entries) { entry ->
                FuelEntryRow(entry)
            }
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    highlighted: Boolean = false,
) {
    Card(
        modifier = modifier,
        colors = if (highlighted) {
            CardDefaults.cardColors(containerColor = AccentOrange.copy(alpha = 0.15f))
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = if (highlighted) AccentOrange else Color.Unspecified,
            )
        }
    }
}

@Composable
private fun FuelEntryRow(entry: FuelEntry) {
    Card(modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("${entry.odometerKm.roundToInt()} km \u00B7 ${entry.litres} L")
                Text(
                    text = entry.mileageKmPerLitre?.let { "${(it * 10).roundToInt() / 10.0} km/l" } ?: "First entry",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text("\u20B9${entry.amount.roundToInt()}")
                if (entry.isPending) {
                    Text("Syncing\u2026", style = MaterialTheme.typography.labelMedium, color = AccentOrange)
                }
            }
        }
    }
}

private fun FuelEntry.isThisMonth(): Boolean {
    val entryCal = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
    val nowCal = Calendar.getInstance()
    return entryCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        entryCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)
}
