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
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

private fun Vehicle.kind() = "$fuelType ${type.lowercase()}"

@Composable
fun GarageScreen(viewModel: GarageSyncViewModel, garage: List<VehicleData>, selectedId: String?, onBack: () -> Unit, go: (String) -> Unit) {
    var joining by rememberSaveable { mutableStateOf(false) }
    Page("Garage", onBack) {
        garage.sortedByDescending { it.vehicle.id == selectedId }.forEach { VehicleCard(it, it.vehicle.id == selectedId) { viewModel.selectVehicle(it.vehicle.id); onBack() } }
        val spent = garage.map { it to it.months(1).single() }
        val total = spent.sumOf { it.second.total }
        if (garage.isNotEmpty()) {
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionTitle("Spent in ${spent.first().second.month.longName()}")
                    Label(money(total), size = 18f, weight = 600)
                }
                val palette = listOf(colors.strong, Amber, Periwinkle, colors.slate)
                if (total > 0) SplitBar(spent.mapIndexed { i, s -> s.second.total to palette[i % palette.size] }) else Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    spent.withIndex().chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            row.forEach { (i, s) -> Legend(palette[i % palette.size], s.first.vehicle.name, money(s.second.total)) }
                        }
                    }
                }
            }
        }
        OutlineButton("Add vehicle", Glyph.Plus, { go("vehicle") })
        TextTap("Join with an invite code", { joining = true }, Modifier.fillMaxWidth())
    }
    if (joining) JoinDialog(viewModel) { joining = false }
}

@Composable
private fun VehicleCard(data: VehicleData, showing: Boolean, onClick: () -> Unit) {
    val muted = if (showing) colors.heroMuted else colors.muted
    val body: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Figure(data.vehicle.name, 34)
                Label(data.vehicle.kind(), color = muted)
            }
            val left = data.kmToService
            val days = data.vehicle.nextServiceDueMillis?.let { daysUntil(it) }
            when {
                showing -> Pill("Showing now", Amber, Navy)
                (left != null && left < 0) || (days != null && days < 0) -> Pill("Service overdue", colors.warn, colors.onWarn)
                (left != null && left <= 1000) || (days != null && days <= 30) -> Pill("Service soon", colors.amberSoft, colors.onAmberSoft)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat(km(data.odometer), "Odometer", muted)
            Stat(data.average?.let { "${oneDecimal(it)} ${data.vehicle.mileageUnit}" } ?: "\u2013", "Average", muted)
            Stat(data.kmToService?.let(::km) ?: "\u2013", "To service", muted)
        }
    }
    if (showing) Hero(onClick = onClick, content = body) else Panel(padding = PaddingValues(22.dp), radius = 30.dp, onClick = onClick, content = body)
}

@Composable
fun JoinDialog(viewModel: GarageSyncViewModel, onDismiss: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val busy by viewModel.isBusy.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join a vehicle") },
        text = {
            Field("Invite code", code, { code = it.uppercase().filter(Char::isLetterOrDigit).take(10) }, onPanel = true, capitals = KeyboardCapitalization.Characters, helper = "Ask the owner to send you one.")
        },
        confirmButton = { TextButton(enabled = code.length == 10 && !busy, onClick = { viewModel.joinWithInvite(code, onDismiss) }) { Text("Join") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun VehicleFormScreen(viewModel: GarageSyncViewModel, editing: VehicleData?, onBack: () -> Unit) {
    val old = editing?.vehicle ?: Vehicle()
    var type by rememberSaveable { mutableStateOf(old.type) }
    var name by rememberSaveable { mutableStateOf(old.name) }
    var registration by rememberSaveable { mutableStateOf(old.registration) }
    var fuel by rememberSaveable { mutableStateOf(old.fuelType) }
    var odometer by rememberSaveable { mutableStateOf(editing?.odometer?.takeIf { it > 0 }?.let(::quantity).orEmpty()) }
    var nextService by rememberSaveable { mutableStateOf(old.nextServiceDueKm?.let(::quantity).orEmpty()) }
    var model by rememberSaveable { mutableStateOf(old.makeModel) }
    var year by rememberSaveable { mutableStateOf(old.year?.toString().orEmpty()) }
    var tank by rememberSaveable { mutableStateOf(old.tankSize?.let(::quantity).orEmpty()) }
    var saved by remember { mutableStateOf(false) }
    fun ok(text: String) = text.isBlank() || (parseNumber(text) ?: -1.0) >= 0
    val yearOk = year.isBlank() || year.toIntOrNull() in 1900..2100
    val valid = name.isNotBlank() && ok(odometer) && ok(nextService) && ok(tank) && yearOk

    Page(
        if (editing == null) "Add vehicle" else "Edit vehicle", onBack,
        bottom = {
            SaveButton(if (editing == null) "Save vehicle" else "Save changes", valid) {
                if (saved) return@SaveButton
                saved = true
                val due = parseNumber(nextService)?.takeIf { it > 0 }
                viewModel.saveVehicle(
                    old.copy(
                        type = type, name = name.trim(), registration = registration.trim().uppercase(), fuelType = fuel, makeModel = model.trim(),
                        odometerKm = parseNumber(odometer) ?: old.odometerKm, nextServiceDueKm = due, year = year.toIntOrNull(), tankSize = parseNumber(tank),
                        nextServiceFromKm = if (due == old.nextServiceDueKm) old.nextServiceFromKm else null,
                    ),
                )
                onBack()
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Car", "Bike", "Scooter").forEach { Choice(it, type == it, { type = it }, Modifier.weight(1f)) }
        }
        Field("Name", name, { name = it }, placeholder = "Swift", capitals = KeyboardCapitalization.Words)
        Field("Registration number", registration, { registration = it }, placeholder = "TN 00 AA 0000", capitals = KeyboardCapitalization.Characters)
        Panel(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp)) {
            Label("Fuel type", color = colors.muted)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Petrol", "Diesel", "CNG", "Electric").forEach { Choice(it, fuel == it, { fuel = it }, Modifier.weight(1f), offBackground = colors.field, size = 15f) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Odometer now", odometer, { odometer = it }, Modifier.weight(1f), unit = "km", placeholder = "0", keyboard = KeyboardType.Decimal)
            Field("Next service at", nextService, { nextService = it }, Modifier.weight(1f), unit = "km", placeholder = "10000", keyboard = KeyboardType.Decimal)
        }
        val unit = Vehicle(fuelType = fuel)
        if (editing != null) {
            Field("Make and model", model, { model = it }, placeholder = "Maruti Suzuki Swift", capitals = KeyboardCapitalization.Words)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Year", year, { year = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), placeholder = "2024", keyboard = KeyboardType.Number)
                Field(if (fuel == "Electric") "Battery size" else "Tank size", tank, { tank = it }, Modifier.weight(1f), unit = unit.fuelUnit, placeholder = "37", keyboard = KeyboardType.Decimal)
            }
        }
        Label("Mileage will be shown in km per ${unit.fuelUnitWord}.", Modifier.padding(horizontal = 4.dp), color = colors.muted)
    }
}

@Composable
fun DetailsScreen(viewModel: GarageSyncViewModel, data: VehicleData, onBack: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val documents by viewModel.documents.collectAsState()
    val details by viewModel.details.collectAsState()
    val user by viewModel.currentUser.collectAsState()
    val name by viewModel.displayName.collectAsState()
    val busy by viewModel.isBusy.collectAsState()
    var addingDetail by rememberSaveable { mutableStateOf(false) }
    var openDetail by remember { mutableStateOf<VehicleDetailField?>(null) }
    var removing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val vehicle = data.vehicle
    val uid = user?.uid
    fun until(type: String) = documents.filter { it.type == type }.mapNotNull { it.expiryMillis }.maxOrNull()?.let(::fullDate) ?: "Not added"

    Page("Details", onBack, trailing = { TextTap("Edit", { go("vehicle?id=${vehicle.id}") }) }) {
        Hero {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Figure(vehicle.name, if (vehicle.name.length > 10) 28 else 36)
                    Label(listOfNotNull(vehicle.makeModel.ifBlank { vehicle.kind() }, vehicle.year?.toString()).joinToString(", "), Modifier.padding(top = 4.dp), color = colors.heroMuted)
                }
                if (vehicle.registration.isNotBlank()) {
                    Label(
                        vehicle.registration, Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 13.dp, vertical = 6.dp),
                        size = 18f, weight = 700, color = Navy, maxLines = 1,
                    )
                }
            }
        }
        Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            listOf(
                "Odometer" to km(data.odometer),
                (if (vehicle.fuelType == "Electric") "Battery size" else "Tank size") to (vehicle.tankSize?.let { "${quantity(it)} ${vehicle.fuelUnit}" } ?: "Not added"),
                "Average mileage" to (data.average?.let { "${oneDecimal(it)} ${vehicle.mileageUnit}" } ?: "After two full tanks"),
                "Insurance until" to until("Insurance"),
                "PUC until" to until("PUC"),
            ).forEachIndexed { i, (label, value) ->
                if (i > 0) Divider()
                FactRow(label, value)
            }
            details.forEach { detail ->
                Divider()
                FactRow(detail.label, detail.value) { openDetail = detail }
            }
            Divider()
            TextTap("Add your own detail", { addingDetail = true }, Modifier.fillMaxWidth())
        }
        Panel(padding = PaddingValues(horizontal = 20.dp), onClick = { go("vault") }) {
            Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GlyphIcon(Glyph.Lock)
                Column(Modifier.weight(1f)) {
                    Label("Documents", size = 16f, weight = 600)
                    Label("RC, insurance, PUC and licence", size = 14f, color = colors.muted)
                }
                GlyphIcon(Glyph.ChevronRight, size = 22, stroke = 2f)
            }
        }
        Panel(padding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)) {
            SectionTitle("Shared with")
            val people = vehicle.members.sortedByDescending { it == uid }
            people.forEachIndexed { i, member ->
                if (i > 0) Divider()
                val shown = if (member == uid) name.ifBlank { user.contact() } else vehicle.memberNames[member] ?: "Member"
                Row(Modifier.fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Initial(shown, 40.dp, 15f)
                    Label(if (member == uid) "You" else shown, Modifier.weight(1f), size = 16f, weight = 600, maxLines = 1)
                    if (uid == vehicle.ownerId && member != uid) {
                        TextTap("Remove", { if (!busy) removing = member to shown }, color = colors.danger)
                    } else {
                        Label(if (member == vehicle.ownerId) "Owner" else "Member", size = 14f, color = colors.muted)
                    }
                }
            }
            if (uid == vehicle.ownerId) {
                Divider()
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !busy) {
                        viewModel.createInvite(vehicle.id) { code ->
                            val text = "Join my ${vehicle.name} on GarageSync. Open Garage, tap \"Join with an invite code\" and enter $code. It works for 6 days."
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send invite"))
                        }
                    }.height(60.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(colors.field), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.Plus, size = 22, stroke = 2f) }
                    Label("Invite someone", size = 16f, weight = 600)
                }
            }
        }
        OutlineButton("Add another vehicle", Glyph.Plus, { go("vehicle") })
        if (uid != null && uid != vehicle.ownerId) {
            TextTap("Leave vehicle", { if (!busy) leaving = true }, Modifier.fillMaxWidth(), colors.danger)
        }
    }
    if (addingDetail) {
        var label by rememberSaveable { mutableStateOf("") }
        var value by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingDetail = false },
            title = { Text("Add a detail") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Name", label, { label = it }, placeholder = "Chassis number", onPanel = true)
                    Field("Value", value, { value = it }, onPanel = true)
                }
            },
            confirmButton = {
                TextButton(enabled = label.isNotBlank() && value.isNotBlank(), onClick = { viewModel.addDetail(vehicle.id, label.trim(), value.trim()); addingDetail = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { addingDetail = false }) { Text("Cancel") } },
        )
    }
    removing?.let { (member, shown) ->
        ConfirmDialog(
            "Remove $shown?", "They will no longer see ${vehicle.name}. What they added stays. Invite codes you've already sent will stop working.",
            "Remove", { viewModel.removeMember(vehicle, member, shown); removing = null }, { removing = null },
        )
    }
    if (leaving) {
        ConfirmDialog(
            "Leave ${vehicle.name}?", "You will no longer see it. What you added stays for the others. To come back, you'll need a new invite code.",
            "Leave", { leaving = false; viewModel.leaveVehicle(vehicle, onBack) }, { leaving = false },
        )
    }
    openDetail?.let { d ->
        ConfirmDialog(d.label, d.value, "Delete", { viewModel.deleteDetail(vehicle.id, d.id); openDetail = null }) { openDetail = null }
    }
}
