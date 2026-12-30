package com.garagesync.app.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.DocumentVersion
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentRed
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import com.garagesync.app.ui.theme.AccentPurple
import com.garagesync.app.util.AttachmentResult
import com.garagesync.app.util.openPdfAttachment
import com.garagesync.app.util.prepareAttachment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    viewModel: GarageSyncViewModel,
    vehicleId: String,
    documentId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val documents by viewModel.documentsFlow(vehicleId).collectAsState(initial = emptyList())
    val document = documents.firstOrNull { it.id == documentId }
    val versions by viewModel.documentVersionsFlow(vehicleId, documentId).collectAsState(initial = emptyList())
    var isUploading by remember { mutableStateOf(false) }
    var viewingPdf by remember { mutableStateOf<DocumentVersion?>(null) }

    val pickAttachment = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUploading = true
        when (val result = prepareAttachment(context, uri)) {
            is AttachmentResult.Success -> {
                viewModel.addDocumentVersion(vehicleId, documentId, result.base64, result.mimeType, result.sizeBytes) {
                    isUploading = false
                }
            }
            AttachmentResult.TooLarge -> {
                isUploading = false
                Toast.makeText(context, "File is too large. Try a smaller PDF or a photo instead.", Toast.LENGTH_LONG).show()
            }
            AttachmentResult.Unsupported -> {
                isUploading = false
                Toast.makeText(context, "Only photos and PDFs are supported.", Toast.LENGTH_LONG).show()
            }
            AttachmentResult.Failed -> {
                isUploading = false
                Toast.makeText(context, "Could not read that file.", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(documentId) {
        if (document == null && documents.isNotEmpty()) onBack()
    }

    val pdfVersion = viewingPdf
    if (pdfVersion != null) {
        PdfViewerScreen(
            base64 = pdfVersion.imageBase64,
            title = "Version ${pdfVersion.versionNumber}",
            onBack = { viewingPdf = null },
            onDownload = { openPdfAttachment(context, pdfVersion.imageBase64, "document_v${pdfVersion.versionNumber}.pdf") },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(document?.title ?: "Document", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (!isUploading) pickAttachment.launch(arrayOf("image/*", "application/pdf")) },
                containerColor = AccentPurple,
            ) {
                if (isUploading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Add, contentDescription = "Add version")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            item {
                document?.let { DocumentHeaderCard(it) }
                Spacer(modifier = Modifier.height(16.dp))
                Text("Versions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (versions.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = OnSurfaceMutedDark, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No versions yet. Tap the + button to add a photo or PDF.", color = OnSurfaceMutedDark)
                    }
                }
            } else {
                items(versions) { version ->
                    DocumentVersionRow(
                        version = version,
                        onOpenPdf = { viewingPdf = version },
                        onDelete = { viewModel.deleteDocumentVersion(vehicleId, documentId, version.id) },
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun DocumentHeaderCard(doc: com.garagesync.app.data.model.PaperDocument) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (doc.type.isNotBlank()) {
                Text(doc.type, style = MaterialTheme.typography.labelMedium, color = categoryColor(doc.type), fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
            }
            doc.expiryMillis?.let {
                Text("Expires ${formatDate(it)}", style = MaterialTheme.typography.bodySmall, color = OnSurfaceMutedDark)
            }
            if (doc.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(doc.notes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DocumentVersionRow(version: DocumentVersion, onOpenPdf: () -> Unit, onDelete: () -> Unit) {
    val isPdf = version.mimeType == "application/pdf"
    val bitmap = remember(version.id) {
        if (isPdf) {
            null
        } else {
            runCatching {
                val bytes = Base64.decode(version.imageBase64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    Card(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .clickable(enabled = isPdf && !version.isPending, onClick = onOpenPdf),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                if (isPdf) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = OnSurfaceMutedDark)
                } else if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Version ${version.versionNumber}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Filled.Description, contentDescription = null, tint = OnSurfaceMutedDark)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Version ${version.versionNumber}", fontWeight = FontWeight.SemiBold)
                val status = if (version.isPending) "Syncing\u2026" else "${formatDate(version.createdAt)} \u00B7 ${version.sizeBytes / 1024} KB"
                Text(status, style = MaterialTheme.typography.labelMedium, color = OnSurfaceMutedDark)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete version", tint = AccentRed)
            }
        }
    }
}
