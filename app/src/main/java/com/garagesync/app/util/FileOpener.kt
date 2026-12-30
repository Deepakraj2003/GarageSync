package com.garagesync.app.util

import android.content.Context
import android.content.Intent
import android.util.Base64
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Decodes [base64], writes it to a cache file and opens it with the system's PDF viewer. */
fun openPdfAttachment(context: Context, base64: String, fileName: String) {
    val bytes = runCatching { Base64.decode(base64, Base64.NO_WRAP) }.getOrNull()
    if (bytes == null) {
        Toast.makeText(context, "Could not open file", Toast.LENGTH_SHORT).show()
        return
    }
    val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
    val file = File(dir, fileName)
    runCatching { file.writeBytes(bytes) }.onFailure {
        Toast.makeText(context, "Could not open file", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No app found to open PDF files", Toast.LENGTH_SHORT).show() }
}
