package com.garagesync.app.data.repo

import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.Vehicle
import com.garagesync.app.data.model.VehicleDetailField
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class VehicleRepository(private val db: FirebaseFirestore) {

    private val vehicles get() = db.collection("vehicles")

    private fun details(vehicleId: String) = vehicles.document(vehicleId).collection("details")

    private fun reminders(vehicleId: String) = vehicles.document(vehicleId).collection("reminders")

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

    suspend fun createVehicle(uid: String, name: String, makeModel: String): String {
        val data = hashMapOf(
            "name" to name,
            "makeModel" to makeModel,
            "ownerId" to uid,
            "members" to listOf(uid),
            "createdAt" to System.currentTimeMillis(),
        )
        val ref = vehicles.add(data).await()
        return ref.id
    }

    suspend fun setNextServiceReminder(vehicleId: String, dueKm: Double?, note: String) {
        vehicles.document(vehicleId).update(
            mapOf(
                "nextServiceDueKm" to dueKm,
                "nextServiceNote" to note,
            ),
        ).await()
    }

    private fun DocumentSnapshot.toVehicle(): Vehicle = Vehicle(
        id = id,
        name = getString("name").orEmpty(),
        makeModel = getString("makeModel").orEmpty(),
        ownerId = getString("ownerId").orEmpty(),
        members = (get("members") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        nextServiceDueKm = getDouble("nextServiceDueKm"),
        nextServiceNote = getString("nextServiceNote").orEmpty(),
    )

    fun observeDetails(vehicleId: String): Flow<List<VehicleDetailField>> = callbackFlow {
        val registration: ListenerRegistration = details(vehicleId)
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toVehicleDetailField() })
            }
        awaitClose { registration.remove() }
    }

    suspend fun addDetail(vehicleId: String, uid: String, label: String, value: String, sortOrder: Int) {
        val data = hashMapOf(
            "label" to label,
            "value" to value,
            "sortOrder" to sortOrder,
            "createdBy" to uid,
            "createdAt" to System.currentTimeMillis(),
        )
        details(vehicleId).add(data).await()
    }

    fun deleteDetail(vehicleId: String, detailId: String) {
        details(vehicleId).document(detailId).delete()
    }

    private fun DocumentSnapshot.toVehicleDetailField(): VehicleDetailField = VehicleDetailField(
        id = id,
        label = getString("label").orEmpty(),
        value = getString("value").orEmpty(),
        sortOrder = getLong("sortOrder")?.toInt() ?: 0,
        createdBy = getString("createdBy").orEmpty(),
        isPending = metadata.hasPendingWrites(),
    )

    fun observeReminders(vehicleId: String): Flow<List<CustomReminder>> = callbackFlow {
        val registration: ListenerRegistration = reminders(vehicleId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toCustomReminder() })
            }
        awaitClose { registration.remove() }
    }

    suspend fun addReminder(
        vehicleId: String,
        uid: String,
        title: String,
        dueAtMillis: Long?,
        dueAtKm: Double?,
        notes: String,
    ) {
        val data = hashMapOf(
            "title" to title,
            "dueAtMillis" to dueAtMillis,
            "dueAtKm" to dueAtKm,
            "notes" to notes,
            "createdBy" to uid,
            "createdAt" to System.currentTimeMillis(),
        )
        reminders(vehicleId).add(data).await()
    }

    fun deleteReminder(vehicleId: String, reminderId: String) {
        reminders(vehicleId).document(reminderId).delete()
    }

    private fun DocumentSnapshot.toCustomReminder(): CustomReminder = CustomReminder(
        id = id,
        title = getString("title").orEmpty(),
        dueAtMillis = getLong("dueAtMillis"),
        dueAtKm = getDouble("dueAtKm"),
        notes = getString("notes").orEmpty(),
        createdBy = getString("createdBy").orEmpty(),
        createdAt = getLong("createdAt") ?: 0L,
        isPending = metadata.hasPendingWrites(),
    )
}
