package com.garagesync.app.data.repo

import com.garagesync.app.data.model.FuelEntry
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
                val result = snapshot?.documents.orEmpty().map { it.toFuelEntry() }
                trySend(result)
            }
        awaitClose { registration.remove() }
    }

    suspend fun addFuelEntry(vehicleId: String, uid: String, odometerKm: Double, litres: Double, amount: Double) {
        val previous = entries(vehicleId)
            .orderBy("odometerKm", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .firstOrNull()
            ?.toFuelEntry()

        val distanceKm = previous?.let { (odometerKm - it.odometerKm).takeIf { d -> d > 0 } }
        val mileage = distanceKm?.let { it / litres }
        val costPerKm = distanceKm?.let { amount / it }

        val data = hashMapOf(
            "odometerKm" to odometerKm,
            "litres" to litres,
            "amount" to amount,
            "distanceKm" to distanceKm,
            "mileageKmPerLitre" to mileage,
            "costPerKm" to costPerKm,
            "createdBy" to uid,
            "createdAtMillis" to System.currentTimeMillis(),
        )

        // Not awaited on purpose: Firestore queues this write in its on-device
        // cache when offline and syncs it once connectivity returns, while the
        // snapshot listener above already reflects it locally straight away.
        entries(vehicleId).add(data)
    }

    private fun DocumentSnapshot.toFuelEntry(): FuelEntry = FuelEntry(
        id = id,
        odometerKm = getDouble("odometerKm") ?: 0.0,
        litres = getDouble("litres") ?: 0.0,
        amount = getDouble("amount") ?: 0.0,
        distanceKm = getDouble("distanceKm"),
        mileageKmPerLitre = getDouble("mileageKmPerLitre"),
        costPerKm = getDouble("costPerKm"),
        createdBy = getString("createdBy").orEmpty(),
        createdAtMillis = getLong("createdAtMillis") ?: 0L,
        isPending = metadata.hasPendingWrites(),
    )
}
