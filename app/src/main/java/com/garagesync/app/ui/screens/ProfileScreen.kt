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
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private const val HELP_URL = "https://github.com/Deepakraj2003/GarageSync/issues"
private const val EXCEL_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Returns an action that asks where to save, then writes the file there. */
@Composable
fun rememberReportSaver(viewModel: GarageSyncViewModel, excel: Boolean, period: String, data: () -> List<VehicleData>): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(if (excel) EXCEL_TYPE else "application/pdf")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val rows = data()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).use {
                        if (excel) writeExcel(it, listOf("Fuel" to fuelRows(rows), "Service" to serviceRows(rows))) else writePdfReport(it, rows, period)
                    }
                }
            }
            viewModel.showMessage(if (result.isSuccess) "Saved to your phone." else "Couldn't save the file.")
        }
    }
    return {
        try {
            launcher.launch("garagesync-${LocalDate.now()}.${if (excel) "xlsx" else "pdf"}")
        } catch (_: ActivityNotFoundException) {
            viewModel.showMessage("No app on this phone can save files.")
        }
    }
}

@Composable
fun ProfileScreen(viewModel: GarageSyncViewModel, garage: List<VehicleData>, onBack: () -> Unit, go: (String) -> Unit) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsState()
    val name by viewModel.displayName.collectAsState()
    val prefs by viewModel.prefs.collectAsState()
    val documents by viewModel.documents.collectAsState()
    var dialog by rememberSaveable { mutableStateOf("") }
    val email = user.contact()
    val saveExcel = rememberReportSaver(viewModel, excel = true, "All entries") { garage }
    val savePdf = rememberReportSaver(viewModel, excel = false, "All entries") { garage }
    var askToNotify by remember { mutableStateOf(false) }
    NotificationPermission(needed = askToNotify)

    Page("Profile", onBack) {
        Hero {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Initial(name.ifBlank { email }, 64.dp, 26f)
                Column(Modifier.weight(1f)) {
                    Label(name.ifBlank { "Your name" }, size = 22f, weight = 600, maxLines = 1)
                    Label(email, color = colors.heroMuted, maxLines = 1)
                }
                TextTap("Edit", { dialog = "name" }, color = Amber)
            }
        }

        Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 2.dp)) {
            SwitchRow("Reminders", "Before service, insurance and PUC dates", prefs.remindersOn) { on ->
                askToNotify = on
                viewModel.updatePrefs { it.copy(remindersOn = on) }
            }
            Divider()
            SwitchRow("Lock the vault", "Ask for fingerprint or PIN", prefs.lockVault) { on ->
                when {
                    !context.canUseVaultLock() -> viewModel.showMessage("Set a screen lock on your phone first.")
                    on -> {
                        viewModel.setVaultUnlocked(false)
                        viewModel.updatePrefs { it.copy(lockVault = true) }
                    }
                    // Otherwise anyone holding the unlocked phone could switch the lock off.
                    else -> (context as FragmentActivity).showVaultUnlockPrompt(
                        "Turn off the vault lock", onSuccess = { viewModel.updatePrefs { it.copy(lockVault = false) } }, onFailure = {},
                    )
                }
            }
            Divider()
            SwitchRow("Dark theme", "Easier on the eyes at night", prefs.darkTheme) { on -> viewModel.updatePrefs { it.copy(darkTheme = on) } }
        }
        Panel(padding = PaddingValues(horizontal = 20.dp, vertical = 2.dp)) {
            LinkRow("My vehicles", garage.size.toString()) { go("garage") }
            Divider()
            LinkRow("Units", "km, litres, ${prefs.currency}") { dialog = "units" }
            Divider()
            LinkRow("Download my data", "Excel or PDF", Glyph.Download) { dialog = "download" }
            Divider()
            LinkRow("Help and feedback", "") {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(HELP_URL))) }
                    .onFailure { viewModel.showMessage("No browser found to open the help page.") }
            }
        }
        OutlineButton("Sign out", Glyph.SignOut, { dialog = "signout" }, ink = colors.danger)
        val pending = garage.any { it.hasPending } || documents.any { it.isPending }
        Label(
            if (pending) "Some changes are waiting to sync" else "All changes synced", Modifier.fillMaxWidth(), size = 14f, color = colors.muted,
            align = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    val close = { dialog = "" }
    when (dialog) {
        "name" -> {
            var text by rememberSaveable { mutableStateOf(name) }
            AlertDialog(
                onDismissRequest = close,
                title = { Text("Your name") },
                text = { Field("Name", text, { text = it }, onPanel = true, capitals = KeyboardCapitalization.Words, helper = "Shown to people you share a vehicle with.") },
                confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { viewModel.setDisplayName(text.trim()); close() }) { Text("Save") } },
                dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
            )
        }
        "units" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Units") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Label("Distance is in km and fuel in litres (kg for CNG, kWh for electric). Choose your currency:", size = 16f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("\u20B9", "$", "\u20AC", "\u00A3").forEach { s ->
                            Choice(s, prefs.currency == s, { viewModel.updatePrefs { it.copy(currency = s) } }, Modifier.weight(1f), offBackground = colors.field)
                        }
                    }
                    Label("This changes the symbol only. Amounts aren't converted.", size = 14f, color = colors.muted)
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("Done") } },
        )
        "download" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Download my data") },
            text = { Label("Every fuel and service entry for all your vehicles. Papers and bill photos aren't included.", size = 16f) },
            confirmButton = {
                Row {
                    TextButton(onClick = { close(); savePdf() }) { Text("PDF") }
                    TextButton(onClick = { close(); saveExcel() }) { Text("Excel") }
                }
            },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
        "signout" -> ConfirmDialog("Sign out?", "Your data stays safe in your account.", "Sign out", { close(); viewModel.signOut() }, close)
    }
}

@Composable
private fun LinkRow(title: String, note: String, glyph: Glyph = Glyph.ChevronRight, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 58.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Label(title, Modifier.weight(1f), size = 16f, weight = 500)
    if (note.isNotEmpty()) Label(note, size = 14f, color = colors.muted)
    GlyphIcon(glyph, size = 20, stroke = 2f)
}
