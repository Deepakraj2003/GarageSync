package com.garagesync.app.data.repo

import com.garagesync.app.data.logic.withMileage
import com.garagesync.app.data.model.FuelEntry
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FuelRepository(private val db: FirebaseFirestore) {

    private fun entries(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("fuelEntries")

    fun observeEntries(vehicleId: String): Flow<List<FuelEntry>> =
        entries(vehicleId).orderBy("odometerKm", Query.Direction.DESCENDING)
            .asFlow { it.toFuelEntry() }
            .map(::withMileage)

    /**
     * Callers must not await the task: offline it only completes once connectivity
     * returns, while the local cache already shows the change.
     */
    fun save(vehicleId: String, entry: FuelEntry): Task<Void> {
        val ref = if (entry.id.isBlank()) entries(vehicleId).document() else entries(vehicleId).document(entry.id)
        return ref.set(
            mapOf(
                "odometerKm" to entry.odometerKm,
                "litres" to entry.litres,
                "amount" to entry.amount,
                "filledToTop" to entry.filledToTop,
                "fuelStation" to entry.fuelStation,
                "billBase64" to entry.billBase64,
                "billMimeType" to entry.billMimeType,
                "dateMillis" to entry.dateMillis,
                "createdBy" to entry.createdBy,
            ),
        )
    }

    fun delete(vehicleId: String, entryId: String): Task<Void> = entries(vehicleId).document(entryId).delete()

    private fun DocumentSnapshot.toFuelEntry(): FuelEntry = FuelEntry(
        id = id,
        odometerKm = getDouble("odometerKm") ?: 0.0,
        litres = getDouble("litres") ?: 0.0,
        amount = getDouble("amount") ?: 0.0,
        filledToTop = getBoolean("filledToTop") ?: true,
        fuelStation = getString("fuelStation").orEmpty(),
        billBase64 = getString("billBase64").orEmpty(),
        billMimeType = getString("billMimeType").orEmpty(),
        createdBy = getString("createdBy").orEmpty(),
        dateMillis = getLong("dateMillis") ?: 0L,
        isPending = metadata.hasPendingWrites(),
    )
}
