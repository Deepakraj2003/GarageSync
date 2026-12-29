package com.garagesync.app.data.repo

import com.garagesync.app.data.model.Vehicle
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class VehicleRepository(private val db: FirebaseFirestore) {

    private val vehicles get() = db.collection("vehicles")

    fun observeVehiclesForUser(uid: String): Flow<List<Vehicle>> = callbackFlow {
        val registration: ListenerRegistration = vehicles
            .whereArrayContains("members", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val result = snapshot?.documents.orEmpty().map { it.toVehicle() }
                trySend(result)
            }
        awaitClose { registration.remove() }
    }

    /** Returns the id of the user's first vehicle, creating a default one if they have none. */
    suspend fun ensureDefaultVehicle(uid: String): String {
        val existing = vehicles.whereArrayContains("members", uid).limit(1).get().await()
        existing.documents.firstOrNull()?.let { return it.id }

        val data = hashMapOf(
            "name" to "My Vehicle",
            "makeModel" to "",
            "ownerId" to uid,
            "members" to listOf(uid),
            "createdAt" to System.currentTimeMillis(),
        )
        val ref = vehicles.add(data).await()
        return ref.id
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toVehicle(): Vehicle = Vehicle(
        id = id,
        name = getString("name").orEmpty(),
        makeModel = getString("makeModel").orEmpty(),
        ownerId = getString("ownerId").orEmpty(),
        members = (get("members") as? List<*>)?.filterIsInstance<String>().orEmpty(),
    )
}
