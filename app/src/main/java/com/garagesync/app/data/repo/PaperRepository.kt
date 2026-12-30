package com.garagesync.app.data.repo

import com.garagesync.app.data.model.DocumentVersion
import com.garagesync.app.data.model.PaperDocument
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow

class PaperRepository(private val db: FirebaseFirestore) {

    private fun documents(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("documents")

    private fun versions(vehicleId: String, documentId: String) =
        documents(vehicleId).document(documentId).collection("versions")

    fun observeDocuments(vehicleId: String): Flow<List<PaperDocument>> =
        documents(vehicleId).orderBy("createdAt", Query.Direction.DESCENDING).asFlow { it.toPaperDocument() }

    fun newDocumentId(vehicleId: String): String = documents(vehicleId).document().id

    fun addDocument(vehicleId: String, uid: String, document: PaperDocument): Task<Void> =
        documents(vehicleId).document(document.id).set(
            mapOf(
                "title" to document.title,
                "type" to document.type,
                "expiryMillis" to document.expiryMillis,
                "notes" to document.notes,
                "createdBy" to uid,
                "createdAt" to System.currentTimeMillis(),
            ),
        )

    fun setExpiry(vehicleId: String, documentId: String, expiryMillis: Long): Task<Void> =
        documents(vehicleId).document(documentId).update("expiryMillis", expiryMillis)

    fun observeVersions(vehicleId: String, documentId: String): Flow<List<DocumentVersion>> =
        versions(vehicleId, documentId).orderBy("versionNumber", Query.Direction.DESCENDING).asFlow { it.toDocumentVersion() }

    fun addVersion(
        vehicleId: String,
        documentId: String,
        uid: String,
        versionNumber: Int,
        imageBase64: String,
        mimeType: String,
        sizeBytes: Long,
    ): Task<Void> = versions(vehicleId, documentId).document().set(
        mapOf(
            "versionNumber" to versionNumber,
            "imageBase64" to imageBase64,
            "mimeType" to mimeType,
            "sizeBytes" to sizeBytes,
            "createdBy" to uid,
            "createdAt" to System.currentTimeMillis(),
        ),
    )

    fun deleteVersion(vehicleId: String, documentId: String, versionId: String): Task<Void> =
        versions(vehicleId, documentId).document(versionId).delete()

    /** Firestore keeps subcollections when their parent goes, so the copies are deleted alongside it. */
    fun deleteDocument(vehicleId: String, documentId: String, versionIds: List<String>): Task<Void> = db.runBatch { batch ->
        versionIds.forEach { batch.delete(versions(vehicleId, documentId).document(it)) }
        batch.delete(documents(vehicleId).document(documentId))
    }

    private fun DocumentSnapshot.toPaperDocument(): PaperDocument = PaperDocument(
        id = id,
        title = getString("title").orEmpty(),
        type = getString("type").orEmpty(),
        expiryMillis = getLong("expiryMillis"),
        notes = getString("notes").orEmpty(),
        createdBy = getString("createdBy").orEmpty(),
        isPending = metadata.hasPendingWrites(),
    )

    private fun DocumentSnapshot.toDocumentVersion(): DocumentVersion = DocumentVersion(
        id = id,
        versionNumber = getLong("versionNumber")?.toInt() ?: 1,
        imageBase64 = getString("imageBase64").orEmpty(),
        mimeType = getString("mimeType") ?: "image/jpeg",
        sizeBytes = getLong("sizeBytes") ?: 0L,
        createdBy = getString("createdBy").orEmpty(),
        createdAt = getLong("createdAt") ?: 0L,
        isPending = metadata.hasPendingWrites(),
    )
}
