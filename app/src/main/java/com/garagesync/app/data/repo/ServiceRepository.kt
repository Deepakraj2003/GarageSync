package com.garagesync.app.data.repo

import com.garagesync.app.data.model.ServiceEntry
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class ServiceRepository(private val db: FirebaseFirestore) {

    private fun entries(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("serviceEntries")

    fun observeEntries(vehicleId: String): Flow<List<ServiceEntry>> = callbackFlow {
        val registration: ListenerRegistration = entries(vehicleId)
            .orderBy("dateMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toServiceEntry() })
            }
        awaitClose { registration.remove() }
    }

    fun addServiceEntry(
        vehicleId: String,
        uid: String,
        odometerKm: Double,
        description: String,
        cost: Double,
        location: String,
        billBase64: String,
        billMimeType: String,
        dateMillis: Long,
    ) {
        val data = hashMapOf(
            "odometerKm" to odometerKm,
            "description" to description,
            "cost" to cost,
            "location" to location,
            "billBase64" to billBase64,
            "billMimeType" to billMimeType,
            "dateMillis" to dateMillis,
            "createdBy" to uid,
        )
        // Not awaited on purpose: offline-first, mirrors FuelRepository's write pattern.
        entries(vehicleId).add(data)
    }

    fun updateServiceEntry(
        vehicleId: String,
        entryId: String,
        uid: String,
        odometerKm: Double,
        description: String,
        cost: Double,
        location: String,
        billBase64: String,
        billMimeType: String,
        dateMillis: Long,
    ) {
        val data = hashMapOf(
            "odometerKm" to odometerKm,
            "description" to description,
            "cost" to cost,
            "location" to location,
            "billBase64" to billBase64,
            "billMimeType" to billMimeType,
            "dateMillis" to dateMillis,
            "createdBy" to uid,
        )
        entries(vehicleId).document(entryId).set(data)
    }

    private fun DocumentSnapshot.toServiceEntry(): ServiceEntry = ServiceEntry(
        id = id,
        odometerKm = getDouble("odometerKm") ?: 0.0,
        description = getString("description").orEmpty(),
        cost = getDouble("cost") ?: 0.0,
        location = getString("location").orEmpty(),
        billBase64 = getString("billBase64").orEmpty(),
        billMimeType = getString("billMimeType").orEmpty(),
        dateMillis = getLong("dateMillis") ?: 0L,
        createdBy = getString("createdBy").orEmpty(),
        isPending = metadata.hasPendingWrites(),
    )
}
