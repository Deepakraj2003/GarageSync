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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ViewerScreen(attachment: Attachment, onBack: () -> Unit) {
    val context = LocalContext.current
    val pages by produceState<Result<List<Bitmap>>?>(null, attachment) {
        value = withContext(Dispatchers.IO) { runCatching { decodePages(attachment, context.cacheDir) } }
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTap(Glyph.Back, "Back", onBack)
            Label(attachment.title, Modifier.weight(1f), size = 24f, weight = 600, maxLines = 1)
            if (attachment.isPdf) IconTap(Glyph.Download, "Open in another app", { openPdfAttachment(context, attachment.base64, "document.pdf") }, size = 22)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val result = pages
            when {
                result == null -> CircularProgressIndicator(color = colors.strong)
                result.isFailure -> Label("Couldn't open this file.", color = colors.muted)
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(result.getOrThrow()) {
                        Image(it.asImageBitmap(), attachment.title, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.FillWidth)
                    }
                }
            }
        }
    }
}

private fun decodePages(attachment: Attachment, cacheDir: File): List<Bitmap> {
    val bytes = Base64.decode(attachment.base64, Base64.NO_WRAP)
    if (!attachment.isPdf) return listOf(checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)))
    val file = File.createTempFile("render", ".pdf", cacheDir)
    try {
        file.writeBytes(bytes)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                return (0 until renderer.pageCount).map { index ->
                    renderer.openPage(index).use { page ->
                        Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(android.graphics.Color.WHITE)
                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }
    } finally {
        file.delete()
    }
}
