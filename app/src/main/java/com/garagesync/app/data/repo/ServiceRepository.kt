package com.garagesync.app.data.repo

import com.garagesync.app.data.model.ServiceEntry
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow

class ServiceRepository(private val db: FirebaseFirestore) {

    private fun entries(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("serviceEntries")

    fun observeEntries(vehicleId: String): Flow<List<ServiceEntry>> =
        entries(vehicleId).orderBy("dateMillis", Query.Direction.DESCENDING).asFlow { it.toServiceEntry() }

    fun save(vehicleId: String, entry: ServiceEntry): Task<Void> {
        val ref = if (entry.id.isBlank()) entries(vehicleId).document() else entries(vehicleId).document(entry.id)
        return ref.set(
            mapOf(
                "odometerKm" to entry.odometerKm,
                "description" to entry.description,
                "cost" to entry.cost,
                "labourCost" to entry.labourCost,
                "location" to entry.location,
                "nextCheckKm" to entry.nextCheckKm,
                "note" to entry.note,
                "billBase64" to entry.billBase64,
                "billMimeType" to entry.billMimeType,
                "dateMillis" to entry.dateMillis,
                "createdBy" to entry.createdBy,
            ),
        )
    }

    fun delete(vehicleId: String, entryId: String): Task<Void> = entries(vehicleId).document(entryId).delete()

    private fun DocumentSnapshot.toServiceEntry(): ServiceEntry = ServiceEntry(
        id = id,
        odometerKm = getDouble("odometerKm") ?: 0.0,
        description = getString("description").orEmpty(),
        cost = getDouble("cost") ?: 0.0,
        labourCost = getDouble("labourCost"),
        location = getString("location").orEmpty(),
        nextCheckKm = getDouble("nextCheckKm"),
        note = getString("note").orEmpty(),
        billBase64 = getString("billBase64").orEmpty(),
        billMimeType = getString("billMimeType").orEmpty(),
        dateMillis = getLong("dateMillis") ?: 0L,
        createdBy = getString("createdBy").orEmpty(),
        isPending = metadata.hasPendingWrites(),
    )
}
