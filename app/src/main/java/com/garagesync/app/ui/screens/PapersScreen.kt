package com.garagesync.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.garagesync.app.data.model.PaperDocument
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.theme.AccentPurple
import com.garagesync.app.ui.theme.AccentRed
import com.garagesync.app.ui.theme.OnSurfaceMutedDark
import java.util.concurrent.TimeUnit

val DOCUMENT_CATEGORIES = listOf("Insurance", "RC", "PUC", "Warranty", "Other")

fun categoryColor(category: String): Color = when (category) {
    "Insurance" -> Color(0xFF3B82F6)
    "RC" -> Color(0xFF22C55E)
    "PUC" -> Color(0xFFF59E0B)
    "Warranty" -> Color(0xFFA855F7)
    else -> OnSurfaceMutedDark
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapersScreen(
    viewModel: GarageSyncViewModel,
    vehicleId: String,
    onBack: () -> Unit,
    onAddPaper: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val documents by viewModel.documentsFlow(vehicleId).collectAsState(initial = emptyList())

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Vault", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddPaper, containerColor = AccentPurple) {
                Icon(Icons.Filled.Add, contentDescription = "Add document")
            }
        },
    ) { innerPadding ->
        if (documents.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(80.dp))
                Icon(Icons.Filled.Description, contentDescription = null, tint = OnSurfaceMutedDark, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No documents yet", color = OnSurfaceMutedDark)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                items(documents) { doc ->
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        PaperDocumentRow(doc, onClick = { onOpenDocument(doc.id) })
                    }
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun PaperDocumentRow(doc: PaperDocument, onClick: () -> Unit) {
    val expiringSoon = doc.expiryMillis?.let { it - System.currentTimeMillis() <= TimeUnit.DAYS.toMillis(30) } ?: false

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
                    .background(
                        if (doc.type.isNotBlank()) categoryColor(doc.type).copy(alpha = 0.16f)
                        else AccentPurple.copy(alpha = 0.12f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Description,
                    contentDescription = null,
                    tint = if (doc.type.isNotBlank()) categoryColor(doc.type) else AccentPurple,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(doc.title, fontWeight = FontWeight.SemiBold)
                Text(
                    text = listOfNotNull(
                        doc.type.takeIf { it.isNotBlank() },
                        doc.expiryMillis?.let { "Expires ${formatDate(it)}" },
                    ).joinToString(" \u00B7 "),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (expiringSoon) AccentRed else OnSurfaceMutedDark,
                )
            }
        }
    }
}
