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
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Holds a picked file in memory; it is too large for saved instance state. */
class FileState(initial: Attachment?) {
    var file by mutableStateOf(initial)
    var busy by mutableStateOf(false)
}

@Composable
fun FilePicker(state: FileState, addText: String, onView: ((Attachment) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        state.busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { prepareAttachment(context, uri) }.getOrDefault(AttachmentResult.Failed) }
            state.busy = false
            val problem = when (result) {
                is AttachmentResult.Success -> {
                    state.file = Attachment(result.base64, result.mimeType, "Bill")
                    null
                }
                AttachmentResult.TooLarge -> "That file is too large. Try a smaller PDF or a photo."
                AttachmentResult.Unsupported -> "Only photos and PDFs are supported."
                AttachmentResult.Failed -> "Couldn't read that file."
            }
            if (problem != null) Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
        }
    }
    val file = state.file
    if (file == null) {
        OutlineButton(addText, Glyph.Clip, { launcher.launch(arrayOf("image/*", "application/pdf")) }, busy = state.busy)
    } else {
        Panel(padding = PaddingValues(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), onClick = onView?.let { { it(file) } }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlyphIcon(Glyph.File)
                Column(Modifier.weight(1f)) {
                    Label(if (file.isPdf) "PDF attached" else "Photo attached", size = 16f, weight = 600)
                    Label("${file.base64.length * 3L / 4 / 1024} KB", size = 14f, color = colors.muted)
                }
                IconTap(Glyph.Close, "Remove file", { state.file = null }, size = 20)
            }
        }
    }
}

@Composable
fun NewEntryScreen(
    viewModel: GarageSyncViewModel,
    data: VehicleData,
    startWithService: Boolean,
    editId: String?,
    markDone: Boolean,
    onBack: () -> Unit,
) {
    val editingFuel = remember { data.fuel.firstOrNull { it.id == editId } }
    val editingService = remember { data.service.firstOrNull { it.id == editId } }
    var service by rememberSaveable { mutableStateOf(startWithService) }
    var dateMillis by rememberSaveable { mutableLongStateOf(editingFuel?.dateMillis ?: editingService?.dateMillis ?: System.currentTimeMillis()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var odometer by rememberSaveable { mutableStateOf((editingFuel?.odometerKm ?: editingService?.odometerKm)?.let(::quantity).orEmpty()) }
    val fuelForm = rememberFuelForm(editingFuel)
    val serviceForm = rememberServiceForm(editingService, data, markDone)
    val bill = remember {
        FileState(
            editingFuel?.takeIf { it.billBase64.isNotBlank() }?.let { Attachment(it.billBase64, it.billMimeType, "Bill") }
                ?: editingService?.takeIf { it.billBase64.isNotBlank() }?.let { Attachment(it.billBase64, it.billMimeType, "Bill") },
        )
    }
    val odo = parseNumber(odometer)?.takeIf { it > 0 }
    // Compared by date, so logging an older entry late isn't flagged as a wrong reading.
    val lastReading = remember(data, dateMillis) {
        val day = dateMillis.toLocalDate()
        (data.fuel.filter { it.id != editId }.map { it.dateMillis to it.odometerKm } + data.service.filter { it.id != editId }.map { it.dateMillis to it.odometerKm })
            .filter { it.first.toLocalDate() <= day }.maxOfOrNull { it.second } ?: data.vehicle.odometerKm.takeIf { it > 0 }
    }
    val preview = fuelPreview(data, editingFuel, odo, fuelForm, dateMillis, lastReading)
    val canSave = !bill.busy && odo != null && if (service) serviceForm.isValid else fuelForm.isValid
    var saved by remember { mutableStateOf(false) }

    fun save() {
        if (saved || odo == null) return
        saved = true
        val file = bill.file
        if (service) {
            viewModel.saveService(
                data.vehicle.id,
                (editingService ?: ServiceEntry()).copy(
                    odometerKm = odo, description = serviceForm.work.trim(), cost = parseNumber(serviceForm.amount)!!,
                    labourCost = parseNumber(serviceForm.labour), location = serviceForm.workshop.trim(),
                    nextCheckKm = parseNumber(serviceForm.nextCheck), note = serviceForm.note.trim(),
                    billBase64 = file?.base64.orEmpty(), billMimeType = file?.mimeType.orEmpty(), dateMillis = dateMillis,
                ),
            )
            if (markDone) {
                viewModel.saveVehicle(
                    data.vehicle.copy(nextServiceDueKm = parseNumber(serviceForm.nextCheck), nextServiceDueMillis = null, nextServiceFromKm = odo),
                )
            }
        } else {
            viewModel.saveFuel(
                data.vehicle.id,
                (editingFuel ?: FuelEntry()).copy(
                    odometerKm = odo, litres = parseNumber(fuelForm.litres)!!, amount = fuelForm.total(editingFuel),
                    filledToTop = fuelForm.full, fuelStation = fuelForm.station.trim(),
                    billBase64 = file?.base64.orEmpty(), billMimeType = file?.mimeType.orEmpty(), dateMillis = dateMillis,
                ),
            )
        }
        onBack()
    }

    Page(
        if (editId == null) "New entry" else if (service) "Edit service" else "Edit fill-up", onBack, close = true, gap = 12.dp,
        trailing = {
            val today = dateMillis.toLocalDate() == LocalDate.now()
            TextTap(if (today) "Today, ${shortDate(dateMillis)}" else fullDate(dateMillis), { pickingDate = true })
        },
        bottom = {
            SaveButton(
                when {
                    editId != null -> "Save changes"
                    service -> "Save service"
                    preview.warning -> "Save anyway"
                    else -> "Save fill-up"
                },
                canSave, ::save,
            )
        },
    ) {
        if (editId == null && !markDone) Segments(listOf("Fuel", "Service"), if (service) 1 else 0, { service = it == 1 })
        Field(
            "Odometer", odometer, { odometer = it }, unit = "km", big = true, keyboard = KeyboardType.Decimal,
            helper = lastReading?.let { "Last reading ${km(it)}" }.orEmpty(),
        )
        if (service) ServiceFields(serviceForm, odo) else FuelFields(fuelForm, data.vehicle, preview)
        FilePicker(bill, "Add bill photo")
    }
    if (pickingDate) DateDialog(dateMillis, { dateMillis = it }) { pickingDate = false }
}

private class FuelForm(litres: MutableState<String>, price: MutableState<String>, full: MutableState<Boolean>, station: MutableState<String>) {
    var litres by litres
    var price by price
    var full by full
    var station by station
    val isValid get() = (parseNumber(litres) ?: 0.0) > 0 && (parseNumber(price) ?: 0.0) > 0

    /** Keeps the stored amount if neither input changed, since the shown price is rounded. */
    fun total(original: FuelEntry?): Double {
        val l = parseNumber(litres) ?: 0.0
        val p = parseNumber(price) ?: 0.0
        if (original != null && litres == quantity(original.litres) && price == originalPrice(original)) return original.amount
        return Math.round(l * p * 100) / 100.0
    }
}

private fun originalPrice(entry: FuelEntry) = if (entry.litres > 0) quantity(entry.amount / entry.litres) else ""

@Composable
private fun rememberFuelForm(entry: FuelEntry?): FuelForm {
    val litres = rememberSaveable { mutableStateOf(entry?.litres?.let(::quantity).orEmpty()) }
    val price = rememberSaveable { mutableStateOf(entry?.let(::originalPrice).orEmpty()) }
    val full = rememberSaveable { mutableStateOf(entry?.filledToTop ?: true) }
    val station = rememberSaveable { mutableStateOf(entry?.fuelStation.orEmpty()) }
    return remember { FuelForm(litres, price, full, station) }
}

private class FuelPreview(val headline: String, val message: String, val total: Double, val warning: Boolean, val marker: Float?)

private fun fuelPreview(
    data: VehicleData, editing: FuelEntry?, odo: Double?, form: FuelForm, dateMillis: Long, lastReading: Double?,
): FuelPreview {
    val unit = data.vehicle.mileageUnit
    val others = data.fuel.filter { it.id != editing?.id }
    val usual = averageMileage(others)
    val litres = parseNumber(form.litres)?.takeIf { it > 0 }
    val total = form.total(editing)
    if (odo == null || litres == null) {
        val what = if (data.vehicle.fuelUnit == "L") "litres" else data.vehicle.fuelUnit
        return FuelPreview("\u2013 $unit", "Enter the odometer and $what to see your mileage.", total, false, null)
    }
    if (lastReading != null && odo < lastReading) {
        return FuelPreview("Check odometer", "This is lower than your last reading of ${km(lastReading)}.", total, true, null)
    }
    if (!form.full) return FuelPreview("Part fill", "Mileage will be worked out at your next full tank.", total, false, null)
    val candidate = FuelEntry(id = "preview", odometerKm = odo, litres = litres, amount = total, dateMillis = dateMillis)
    val mileage = withMileage(others + candidate).first { it.id == "preview" }.mileageKmPerLitre
        ?: return FuelPreview("\u2013 $unit", "Your mileage starts from the next full tank.", total, false, null)
    val headline = "${oneDecimal(mileage)} $unit"
    if (usual == null) return FuelPreview(headline, "Your first mileage reading. More fill-ups will show your usual range.", total, false, null)
    val marker = (mileage / (usual * 2)).toFloat().coerceIn(0.03f, 0.97f)
    return if (mileage < usual * 0.6 || mileage > usual * 1.5) {
        FuelPreview(
            headline, "Your usual is ${oneDecimal(usual)}. Check the odometer, or untick \u201CFilled to the top\u201D if this was a part fill.",
            total, true, marker,
        )
    } else {
        FuelPreview(headline, "In line with your usual ${oneDecimal(usual)} $unit.", total, false, marker)
    }
}

@Composable
private fun FuelFields(form: FuelForm, vehicle: Vehicle, preview: FuelPreview) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(if (vehicle.fuelType == "Electric") "Charge added" else "Fuel added", form.litres, { form.litres = it }, Modifier.weight(1f), unit = vehicle.fuelUnit, big = true, keyboard = KeyboardType.Decimal)
        Field("Price per ${vehicle.fuelUnitWord}", form.price, { form.price = it }, Modifier.weight(1f), unit = Money.symbol, big = true, keyboard = KeyboardType.Decimal)
    }
    CheckRow(if (vehicle.fuelType == "Electric") "Charged to full" else "Filled to the top", form.full) { form.full = it }
    CompositionLocalProvider(LocalContentColor provides if (preview.warning) colors.onWarn else colors.onGood) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (preview.warning) colors.warn else colors.good)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Figure(preview.headline, 34, Modifier.weight(1f))
                Label(money(preview.total), size = 22f, weight = 700)
            }
            if (preview.marker != null) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(42.dp).padding(top = 6.dp)) {
                    Box(Modifier.offset(y = 6.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.card))
                    Box(Modifier.offset(x = maxWidth * 0.30f, y = 6.dp).width(maxWidth * 0.45f).height(8.dp).clip(CircleShape).background(colors.goodBar))
                    Box(
                        Modifier.offset(x = maxWidth * preview.marker - 10.dp).size(20.dp).clip(CircleShape).background(colors.card).padding(3.dp)
                            .clip(CircleShape).background(colors.strong),
                    )
                    Label(
                        "Your usual range", Modifier.offset(x = maxWidth * 0.30f, y = 19.dp).width(maxWidth * 0.45f), size = 13f,
                        align = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Label(preview.message, size = 16f)
        }
    }
    Field("Fuel station (optional)", form.station, { form.station = it }, placeholder = "Shell")
}

private class ServiceForm(
    work: MutableState<String>, amount: MutableState<String>, labour: MutableState<String>,
    workshop: MutableState<String>, nextCheck: MutableState<String>, note: MutableState<String>,
) {
    var work by work
    var amount by amount
    var labour by labour
    var workshop by workshop
    var nextCheck by nextCheck
    var note by note

    val labourTooHigh get() = (parseNumber(labour) ?: 0.0) > (parseNumber(amount) ?: 0.0)
    private fun optional(text: String) = text.isBlank() || (parseNumber(text) ?: -1.0) >= 0
    val isValid get() = work.isNotBlank() && (parseNumber(amount) ?: -1.0) >= 0 && optional(labour) && !labourTooHigh && optional(nextCheck)
}

@Composable
private fun rememberServiceForm(entry: ServiceEntry?, data: VehicleData, markDone: Boolean): ServiceForm {
    val work = rememberSaveable { mutableStateOf(entry?.description ?: if (markDone) data.vehicle.serviceName else "") }
    val amount = rememberSaveable { mutableStateOf(entry?.cost?.let(::quantity).orEmpty()) }
    val labour = rememberSaveable { mutableStateOf(entry?.labourCost?.let(::quantity).orEmpty()) }
    val workshop = rememberSaveable { mutableStateOf(entry?.location.orEmpty()) }
    val nextCheck = rememberSaveable {
        mutableStateOf(
            entry?.nextCheckKm?.let(::quantity) ?: if (markDone && data.odometer > 0) quantity(data.odometer + DEFAULT_SERVICE_INTERVAL_KM) else "",
        )
    }
    val note = rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    return remember { ServiceForm(work, amount, labour, workshop, nextCheck, note) }
}

@Composable
private fun ServiceFields(form: ServiceForm, odo: Double?) {
    Field("Work done", form.work, { form.work = it }, placeholder = "Oil change")
    Field("Amount", form.amount, { form.amount = it }, unit = Money.symbol, big = true, keyboard = KeyboardType.Decimal)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(
            "Labour in that", form.labour, { form.labour = it }, Modifier.weight(1f), unit = Money.symbol, placeholder = "Optional",
            helper = if (form.labourTooHigh) "More than the amount" else "", keyboard = KeyboardType.Decimal,
        )
        Field(
            "Next check at", form.nextCheck, { form.nextCheck = it }, Modifier.weight(1f), unit = "km", placeholder = "Optional",
            helper = parseNumber(form.nextCheck)?.let { next -> odo?.takeIf { next <= it }?.let { "Already passed" } }.orEmpty(), keyboard = KeyboardType.Decimal,
        )
    }
    Field("Workshop (optional)", form.workshop, { form.workshop = it }, placeholder = "Bosch Service Center")
    Field("Note (optional)", form.note, { form.note = it }, placeholder = "Anything to remember", singleLine = false)
}
