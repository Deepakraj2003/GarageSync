package com.garagesync.app.data.repo

import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.data.model.FuelFillReport
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FuelRepository(private val db: FirebaseFirestore) {

    private fun entries(vehicleId: String) =
        db.collection("vehicles").document(vehicleId).collection("fuelEntries")

    /**
     * Local cache updates fire this listener immediately, even offline, so saved
     * entries show up right away; it fires again once the server confirms them.
     */
    fun observeEntries(vehicleId: String): Flow<List<FuelEntry>> = callbackFlow {
        val registration: ListenerRegistration = entries(vehicleId)
            .orderBy("odometerKm", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toFuelEntry() })
            }
        awaitClose { registration.remove() }
    }

    suspend fun addFuelEntry(
        vehicleId: String,
        uid: String,
        odometerKm: Double,
        litres: Double,
        amount: Double,
        fuelStation: String,
        dateMillis: Long,
    ): FuelFillReport {
        val newId = entries(vehicleId).document().id
        return writeEntry(vehicleId, newId, excludeId = null, odometerKm, litres, amount, fuelStation, dateMillis, uid)
    }

    suspend fun updateFuelEntry(
        vehicleId: String,
        entryId: String,
        uid: String,
        odometerKm: Double,
        litres: Double,
        amount: Double,
        fuelStation: String,
        dateMillis: Long,
    ): FuelFillReport {
        return writeEntry(vehicleId, entryId, excludeId = entryId, odometerKm, litres, amount, fuelStation, dateMillis, uid)
    }

    /**
     * Mileage is pairwise between consecutive fill-ups by odometer reading, so
     * writing one entry only ever needs to also refresh the single entry right
     * after it (by odometer) — nothing further down the chain is affected.
     */
    private suspend fun writeEntry(
        vehicleId: String,
        entryId: String,
        excludeId: String?,
        odometerKm: Double,
        litres: Double,
        amount: Double,
        fuelStation: String,
        dateMillis: Long,
        uid: String,
    ): FuelFillReport {
        val previous = entries(vehicleId)
            .whereLessThan("odometerKm", odometerKm)
            .orderBy("odometerKm", Query.Direction.DESCENDING)
            .limit(2)
            .get()
            .await()
            .documents
            .map { it.toFuelEntry() }
            .firstOrNull { it.id != excludeId }

        val next = entries(vehicleId)
            .whereGreaterThan("odometerKm", odometerKm)
            .orderBy("odometerKm", Query.Direction.ASCENDING)
            .limit(2)
            .get()
            .await()
            .documents
            .map { it.toFuelEntry() }
            .firstOrNull { it.id != excludeId }

        val distanceKm = previous?.let { (odometerKm - it.odometerKm).takeIf { d -> d > 0 } }
        val data = hashMapOf(
            "odometerKm" to odometerKm,
            "litres" to litres,
            "amount" to amount,
            "fuelStation" to fuelStation,
            "dateMillis" to dateMillis,
            "distanceKm" to distanceKm,
            "mileageKmPerLitre" to distanceKm?.let { it / litres },
            "costPerKm" to distanceKm?.let { amount / it },
            "createdBy" to uid,
        )

        // Not awaited on purpose: Firestore queues this write in its on-device
        // cache when offline and syncs it once connectivity returns, while the
        // snapshot listener above already reflects it locally straight away.
        entries(vehicleId).document(entryId).set(data)

        if (next != null) {
            val nextDistance = (next.odometerKm - odometerKm).takeIf { it > 0 }
            entries(vehicleId).document(next.id).update(
                mapOf(
                    "distanceKm" to nextDistance,
                    "mileageKmPerLitre" to nextDistance?.let { it / next.litres },
                    "costPerKm" to nextDistance?.let { next.amount / it },
                )
            )
        }

        return FuelFillReport(
            distanceKm = distanceKm,
            mileageKmPerLitre = distanceKm?.let { it / litres },
            costPerKm = distanceKm?.let { amount / it },
        )
    }

    private fun DocumentSnapshot.toFuelEntry(): FuelEntry = FuelEntry(
        id = id,
        odometerKm = getDouble("odometerKm") ?: 0.0,
        litres = getDouble("litres") ?: 0.0,
        amount = getDouble("amount") ?: 0.0,
        distanceKm = getDouble("distanceKm"),
        mileageKmPerLitre = getDouble("mileageKmPerLitre"),
        costPerKm = getDouble("costPerKm"),
        fuelStation = getString("fuelStation").orEmpty(),
        createdBy = getString("createdBy").orEmpty(),
        dateMillis = getLong("dateMillis") ?: 0L,
        isPending = metadata.hasPendingWrites(),
    )
}
