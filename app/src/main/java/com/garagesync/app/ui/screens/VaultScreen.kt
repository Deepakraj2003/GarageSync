package com.garagesync.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.fragment.app.FragmentActivity
import java.time.LocalDate

/** Stored type to the name shown for it. */
val DOCUMENT_TYPES = listOf(
    "RC" to "RC book", "Licence" to "Driving licence", "Insurance" to "Insurance", "PUC" to "PUC certificate", "Warranty" to "Warranty", "Other" to "Other",
)
private val CORE_TYPES = listOf("RC", "Licence", "Insurance", "PUC")

fun documentName(type: String, title: String): String =
    if (type in CORE_TYPES) DOCUMENT_TYPES.first { it.first == type }.second else title

/** With no screen lock on the phone there is nothing to lock with, so [content] shows straight away. */
@Composable
fun VaultGate(viewModel: GarageSyncViewModel, isTab: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsState()
    val unlocked by viewModel.vaultUnlocked.collectAsState()
    if (unlocked || !prefs.lockVault || !remember { context.canUseVaultLock() }) {
        content()
        return
    }
    var error by remember { mutableStateOf("") }
    val biometrics = remember { context.hasBiometrics() }
    fun unlock(pinOnly: Boolean) {
        error = ""
        (context as FragmentActivity).showVaultUnlockPrompt("Unlock vault", pinOnly, { viewModel.setVaultUnlocked(true) }, { error = it })
    }
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(
            Modifier.fillMaxSize().background(colors.hero).statusBarsPadding().then(if (isTab) Modifier else Modifier.navigationBarsPadding())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        ) {
            Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterStart) { Label("Vault", size = 26f, weight = 600) }
            Column(
                Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.padding(bottom = 16.dp).size(136.dp).border(2.dp, colors.heroTrack, CircleShape), contentAlignment = Alignment.Center) {
                    GlyphIcon(if (biometrics) Glyph.Fingerprint else Glyph.Lock, size = 72, stroke = 1.4f, tint = Amber)
                }
                Label("Your vault is locked", size = 28f, weight = 600, align = TextAlign.Center)
                Label(
                    "Your RC, insurance, licence and bills stay private until you unlock it.", Modifier.widthIn(max = 290.dp),
                    size = 16f, color = colors.heroMuted, align = TextAlign.Center,
                )
                if (error.isNotEmpty()) Label(error, color = Amber, align = TextAlign.Center)
            }
            FilledButton(if (biometrics) "Unlock with fingerprint" else "Unlock with PIN", { unlock(pinOnly = !biometrics) }, height = 58.dp, size = 17f)
            if (biometrics) TextTap("Use PIN", { unlock(pinOnly = true) }, Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
fun VaultScreen(viewModel: GarageSyncViewModel, data: VehicleData, go: (String) -> Unit) {
    val documents by viewModel.documents.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val context = LocalContext.current
    Page(
        "Vault", isTab = true,
        trailing = {
            if (prefs.lockVault && remember { context.canUseVaultLock() }) {
                Row(
                    Modifier.height(44.dp).clip(CircleShape).background(colors.card).clickable { viewModel.setVaultUnlocked(false) }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlyphIcon(Glyph.Lock, size = 20, stroke = 2f)
                    Label("Lock", weight = 600)
                }
            }
        },
    ) {
        SectionTitle("Documents")
        Panel(Modifier.offset(y = (-4).dp), PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            DOCUMENT_TYPES.forEachIndexed { i, (type, name) ->
                // "Other" also takes any type this version doesn't know, so nothing goes missing.
                val saved = documents.filter { it.type == type || (type == "Other" && DOCUMENT_TYPES.none { (known) -> known == it.type }) }
                if (i > 0) Divider()
                Section(name, Glyph.File, { DocumentStatus(saved) }, faded = saved.isEmpty()) {
                    saved.forEach { doc ->
                        EntryRow(documentName(doc.type, doc.title), doc.expiryMillis?.let(::endText) ?: "No end date", chevron = true) { go("document/${doc.id}") }
                        Divider()
                    }
                    AddRow(if (saved.isNotEmpty()) "Add another" else if (type == "Other") "Add a document" else "Add ${if (type in listOf("RC", "PUC")) name else name.lowercase()}") {
                        go("add_document?type=$type")
                    }
                }
            }
        }
        data class Bill(val title: String, val dateMillis: Long, val amount: Double, val file: Attachment)
        val bills = remember(data) {
            (data.service.filter { it.billBase64.isNotBlank() }.map { Bill(it.description, it.dateMillis, it.cost, Attachment(it.billBase64, it.billMimeType, it.description)) } +
                data.fuel.filter { it.billBase64.isNotBlank() }.map { Bill("Fuel fill-up", it.dateMillis, it.amount, Attachment(it.billBase64, it.billMimeType, "Fuel bill")) })
                .sortedByDescending { it.dateMillis }
        }
        Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            Section("Bills", Glyph.File, { Label("${bills.size} saved", size = 14f, color = colors.muted) }, faded = bills.isEmpty()) {
                if (bills.isEmpty()) Label("Bills you attach to fuel and service entries show here.", Modifier.padding(bottom = 14.dp), color = colors.muted)
                bills.forEachIndexed { i, bill ->
                    if (i > 0) Divider()
                    EntryRow(bill.title, fullDate(bill.dateMillis), money(bill.amount), if (bill.file.isPdf) "PDF" else "Photo") {
                        viewModel.openAttachment = bill.file
                        go("viewer")
                    }
                }
            }
        }
        OutlineButton("Add document", Glyph.Plus, { go("add_document") })
    }
}

private fun endText(expiry: Long) = "${if (daysUntil(expiry) < 0) "Ended" else "Ends"} ${fullDate(expiry)}"

/** A heading that is always there and opens or closes what's under it. */
@Composable
private fun Section(title: String, glyph: Glyph, status: @Composable () -> Unit, faded: Boolean, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = if (open) "close" else "open") { open = !open }
            .semantics { stateDescription = if (open) "Open" else "Closed" }.heightIn(min = 68.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GlyphIcon(glyph, tint = if (faded) colors.slate else colors.ink)
        Column(Modifier.weight(1f)) {
            Label(title, size = 17f, weight = 600, maxLines = 1)
            status()
        }
        GlyphIcon(Glyph.ChevronDown, Modifier.rotate(turn), size = 22, stroke = 2f)
    }
    AnimatedVisibility(open) { Column(Modifier.padding(start = 40.dp, bottom = 6.dp), content = content) }
}

/** How many are saved and the end date that needs attention first. */
@Composable
private fun DocumentStatus(saved: List<PaperDocument>) {
    val expiry = saved.mapNotNull { it.expiryMillis }.minOrNull()
    when {
        saved.isEmpty() -> Label("Not added", size = 14f, color = colors.muted)
        expiry == null -> Label(if (saved.size == 1) "Added" else "${saved.size} saved", size = 14f, color = colors.muted)
        daysUntil(expiry) <= 30 -> Label(
            endText(expiry), Modifier.padding(top = 3.dp).clip(RoundedCornerShape(8.dp)).background(colors.amberSoft).padding(horizontal = 8.dp, vertical = 3.dp),
            size = 13f, weight = 600, color = colors.onAmberSoft, maxLines = 1,
        )
        else -> Label(if (saved.size == 1) endText(expiry) else "${saved.size} saved, first ends ${fullDate(expiry)}", size = 14f, color = colors.muted, maxLines = 1)
    }
}

@Composable
private fun AddRow(text: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    GlyphIcon(Glyph.Plus, size = 20, stroke = 2f)
    Label(text, size = 16f, weight = 600)
}

@Composable
fun AddDocumentScreen(viewModel: GarageSyncViewModel, vehicleId: String, startType: String?, onBack: () -> Unit) {
    var type by rememberSaveable { mutableStateOf(startType ?: "Insurance") }
    var title by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf<Long?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val file = remember { FileState(null) }
    val named = type in CORE_TYPES
    Page(
        "Add document", onBack,
        bottom = {
            SaveButton("Save document", (named || title.isNotBlank()) && !file.busy) {
                val name = if (named) documentName(type, "") else title.trim()
                viewModel.addDocument(vehicleId, PaperDocument(title = name, type = type, expiryMillis = expiry, notes = notes.trim()), file.file)
                onBack()
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DOCUMENT_TYPES.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, name) -> Choice(name, type == key, { type = key }, Modifier.weight(1f), size = 15f) }
                }
            }
        }
        if (!named) Field("Name", title, { title = it }, placeholder = if (type == "Warranty") "Battery warranty" else "Fastag")
        PickField("Ends on (optional)", expiry?.let(::fullDate) ?: "No end date", { pickingDate = true }, onClear = expiry?.let { { expiry = null } })
        Field("Note (optional)", notes, { notes = it }, placeholder = "Policy number, provider", singleLine = false)
        FilePicker(file, "Add photo or PDF")
    }
    if (pickingDate) DateDialog(expiry ?: LocalDate.now().plusYears(1).toMillis(), { expiry = it }) { pickingDate = false }
}

@Composable
fun DocumentScreen(viewModel: GarageSyncViewModel, vehicleId: String, documentId: String, onBack: () -> Unit, go: (String) -> Unit) {
    val documents by viewModel.documents.collectAsState()
    val document = documents.firstOrNull { it.id == documentId }
    val versions by remember(documentId) { viewModel.versionsFlow(documentId) }.collectAsState(initial = emptyList())
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DocumentVersion?>(null) }
    var deletingAll by rememberSaveable { mutableStateOf(false) }
    val picker = remember { FileState(null) }
    LaunchedEffect(picker.file) {
        picker.file?.let {
            viewModel.addVersion(vehicleId, documentId, (versions.maxOfOrNull { v -> v.versionNumber } ?: 0) + 1, it)
            picker.file = null
        }
    }
    val name = document?.let { documentName(it.type, it.title) }.orEmpty()
    Page(name.ifEmpty { "Document" }, onBack) {
        if (document == null) return@Page
        Hero(gap = 18.dp) {
            val expiry = document.expiryMillis
            Column {
                Label(if (expiry == null) "No end date" else if (daysUntil(expiry) < 0) "Ended on" else "Ends on", size = 16f, weight = 500)
                if (expiry != null) Figure(fullDate(expiry), 40, Modifier.padding(top = 4.dp))
            }
            FilledButton(if (expiry == null) "Set an end date" else "Mark as renewed", { pickingDate = true })
        }
        if (document.notes.isNotBlank()) {
            Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                Label("Note", size = 14f, color = colors.muted)
                Label(document.notes, Modifier.padding(top = 2.dp), size = 16f)
            }
        }
        Panel(padding = PaddingValues(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 2.dp)) {
            SectionTitle("Copies")
            if (versions.isEmpty()) Label("Add a photo or PDF so it's always with you.", Modifier.padding(top = 4.dp, bottom = 14.dp), color = colors.muted)
            versions.forEachIndexed { i, v ->
                if (i > 0) Divider()
                val file = Attachment(v.imageBase64, v.mimeType, name)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        EntryRow(
                            "${if (file.isPdf) "PDF" else "Photo"} ${v.versionNumber}",
                            if (v.isPending) "Syncing" else "${fullDate(v.createdAt)}, ${v.sizeBytes / 1024} KB", glyph = Glyph.File,
                        ) { viewModel.openAttachment = file; go("viewer") }
                    }
                    IconTap(Glyph.Close, "Delete copy ${v.versionNumber}", { deleting = v }, size = 20)
                }
            }
        }
        FilePicker(picker, "Add photo or PDF")
        TextTap("Delete document", { deletingAll = true }, Modifier.fillMaxWidth(), colors.danger)
    }
    if (pickingDate) {
        val base = maxOf(document?.expiryMillis?.toLocalDate() ?: LocalDate.now(), LocalDate.now())
        DateDialog(base.plusYears(1).toMillis(), { viewModel.setDocumentExpiry(vehicleId, documentId, it) }) { pickingDate = false }
    }
    if (deletingAll) {
        ConfirmDialog(
            "Delete this document?", "Its copies and reminder go too. This can't be undone.", "Delete",
            { onBack(); viewModel.deleteDocument(vehicleId, documentId, versions.map { it.id }) }, { deletingAll = false },
        )
    }
    deleting?.let { v ->
        ConfirmDialog("Delete this copy?", "This can't be undone.", "Delete", { viewModel.deleteVersion(vehicleId, documentId, v.id); deleting = null }) { deleting = null }
    }
}
