package com.garagesync.app.data.repo

import com.garagesync.app.data.model.DocumentVersion
import com.garagesync.app.data.model.PaperDocument
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class PaperRepository(private val db: FirebaseFirestore) {

    private fun documents(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("documents")

    private fun versions(vehicleId: String, documentId: String) =
        documents(vehicleId).document(documentId).collection("versions")

    fun observeDocuments(vehicleId: String): Flow<List<PaperDocument>> = callbackFlow {
        val registration: ListenerRegistration = documents(vehicleId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toPaperDocument() })
            }
        awaitClose { registration.remove() }
    }

    fun addDocument(
        vehicleId: String,
        uid: String,
        title: String,
        type: String,
        expiryMillis: Long?,
        notes: String,
    ) {
        val data = hashMapOf(
            "title" to title,
            "type" to type,
            "expiryMillis" to expiryMillis,
            "notes" to notes,
            "createdBy" to uid,
            "createdAt" to System.currentTimeMillis(),
        )
        // Not awaited on purpose: offline-first, mirrors FuelRepository's write pattern.
        documents(vehicleId).add(data)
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

    fun observeVersions(vehicleId: String, documentId: String): Flow<List<DocumentVersion>> = callbackFlow {
        val registration: ListenerRegistration = versions(vehicleId, documentId)
            .orderBy("versionNumber", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toDocumentVersion() })
            }
        awaitClose { registration.remove() }
    }

    suspend fun addVersion(
        vehicleId: String,
        documentId: String,
        uid: String,
        imageBase64: String,
        mimeType: String,
        sizeBytes: Long,
    ) {
        val latest = versions(vehicleId, documentId)
            .orderBy("versionNumber", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
        val nextVersion = (latest.documents.firstOrNull()?.getLong("versionNumber")?.toInt() ?: 0) + 1
        val data = hashMapOf(
            "versionNumber" to nextVersion,
            "imageBase64" to imageBase64,
            "mimeType" to mimeType,
            "sizeBytes" to sizeBytes,
            "createdBy" to uid,
            "createdAt" to System.currentTimeMillis(),
        )
        versions(vehicleId, documentId).add(data).await()
    }

    fun deleteVersion(vehicleId: String, documentId: String, versionId: String) {
        versions(vehicleId, documentId).document(versionId).delete()
    }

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
