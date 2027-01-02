package com.garagesync.app.data.repo

import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.Vehicle
import com.garagesync.app.data.model.VehicleDetailField
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import java.util.concurrent.TimeUnit

class InviteException(message: String) : Exception(message)

class VehicleRepository(private val db: FirebaseFirestore) {

    private val vehicles get() = db.collection("vehicles")
    private val invites get() = db.collection("invites")

    private fun details(vehicleId: String) = vehicles.document(vehicleId).collection("details")

    private fun reminders(vehicleId: String) = vehicles.document(vehicleId).collection("reminders")

    fun observeVehiclesForUser(uid: String): Flow<List<Vehicle>> =
        vehicles.whereArrayContains("members", uid).asFlow { it.toVehicle() }

    private fun Vehicle.editableFields() = mapOf(
        "name" to name,
        "makeModel" to makeModel,
        "type" to type,
        "registration" to registration,
        "fuelType" to fuelType,
        "year" to year,
        "tankSize" to tankSize,
        "odometerKm" to odometerKm,
        "nextServiceDueKm" to nextServiceDueKm,
        "nextServiceDueMillis" to nextServiceDueMillis,
        "nextServiceFromKm" to nextServiceFromKm,
        "nextServiceNote" to nextServiceNote,
    )

    fun createVehicle(uid: String, userName: String, vehicle: Vehicle): Pair<String, Task<Void>> {
        val ref = vehicles.document()
        val task = ref.set(
            vehicle.editableFields() + mapOf(
                "ownerId" to uid,
                "members" to listOf(uid),
                "memberNames" to mapOf(uid to userName),
                "createdAt" to System.currentTimeMillis(),
            ),
        )
        return ref.id to task
    }

    fun updateVehicle(vehicle: Vehicle): Task<Void> = vehicles.document(vehicle.id).update(vehicle.editableFields())

    fun setMemberName(vehicleId: String, uid: String, name: String): Task<Void> =
        vehicles.document(vehicleId).update("memberNames.$uid", name)

    /** The code is the only secret protecting the vehicle, so it is random and expires after a week. */
    suspend fun createInvite(vehicleId: String, uid: String): String {
        val random = SecureRandom()
        val code = (1..INVITE_LENGTH).map { INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)] }.joinToString("")
        invites.document(code).set(
            mapOf(
                "vehicleId" to vehicleId,
                "createdBy" to uid,
                "expiresAt" to Timestamp(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(6))),
            ),
        ).await()
        return code
    }

    suspend fun joinWithInvite(code: String, uid: String, name: String): String {
        val invite = invites.document(code).get(Source.SERVER).await()
        val vehicleId = invite.getString("vehicleId") ?: throw InviteException("That code isn't right. Check it and try again.")
        val expiresAt = invite.getTimestamp("expiresAt")
        if (expiresAt == null || expiresAt.toDate().before(Date())) {
            throw InviteException("That code has expired. Ask for a new one.")
        }
        vehicles.document(vehicleId).update(
            mapOf(
                "members" to FieldValue.arrayUnion(uid),
                "memberNames.$uid" to name,
                "joinCode" to code,
            ),
        ).await()
        return vehicleId
    }

    /** Unused codes go too, or the person removed could join again with the one they were sent. */
    suspend fun removeMember(vehicleId: String, ownerId: String, memberId: String) {
        val codes = invites.whereEqualTo("createdBy", ownerId).whereEqualTo("vehicleId", vehicleId).get(Source.SERVER).await()
        db.runBatch { batch ->
            codes.documents.forEach { batch.delete(it.reference) }
            batch.update(vehicles.document(vehicleId), withoutMember(memberId))
        }.await()
    }

    suspend fun leaveVehicle(vehicleId: String, uid: String) {
        // Fails straight away when offline, where the update alone would wait for a connection.
        vehicles.document(vehicleId).get(Source.SERVER).await()
        vehicles.document(vehicleId).update(withoutMember(uid)).await()
    }

    private fun withoutMember(uid: String) = mapOf("members" to FieldValue.arrayRemove(uid), "memberNames.$uid" to FieldValue.delete())

    private fun DocumentSnapshot.toVehicle(): Vehicle = Vehicle(
        id = id,
        name = getString("name").orEmpty(),
        makeModel = getString("makeModel").orEmpty(),
        type = getString("type") ?: "Car",
        registration = getString("registration").orEmpty(),
        fuelType = getString("fuelType") ?: "Petrol",
        year = getLong("year")?.toInt(),
        tankSize = getDouble("tankSize"),
        odometerKm = getDouble("odometerKm") ?: 0.0,
        ownerId = getString("ownerId").orEmpty(),
        members = (get("members") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        memberNames = (get("memberNames") as? Map<*, *>).orEmpty()
            .entries.associate { it.key.toString() to it.value.toString() },
        nextServiceDueKm = getDouble("nextServiceDueKm"),
        nextServiceDueMillis = getLong("nextServiceDueMillis"),
        nextServiceFromKm = getDouble("nextServiceFromKm"),
        nextServiceNote = getString("nextServiceNote").orEmpty(),
    )

    fun observeDetails(vehicleId: String): Flow<List<VehicleDetailField>> =
        details(vehicleId).orderBy("sortOrder", Query.Direction.ASCENDING).asFlow { it.toVehicleDetailField() }

    fun addDetail(vehicleId: String, uid: String, label: String, value: String, sortOrder: Int): Task<Void> =
        details(vehicleId).document().set(
            mapOf(
                "label" to label,
                "value" to value,
                "sortOrder" to sortOrder,
                "createdBy" to uid,
                "createdAt" to System.currentTimeMillis(),
            ),
        )

    fun deleteDetail(vehicleId: String, detailId: String): Task<Void> = details(vehicleId).document(detailId).delete()

    private fun DocumentSnapshot.toVehicleDetailField(): VehicleDetailField = VehicleDetailField(
        id = id,
        label = getString("label").orEmpty(),
        value = getString("value").orEmpty(),
        sortOrder = getLong("sortOrder")?.toInt() ?: 0,
        createdBy = getString("createdBy").orEmpty(),
        isPending = metadata.hasPendingWrites(),
    )

    fun observeReminders(vehicleId: String): Flow<List<CustomReminder>> =
        reminders(vehicleId).asFlow { it.toCustomReminder() }

    fun addReminder(vehicleId: String, uid: String, reminder: CustomReminder): Task<Void> =
        reminders(vehicleId).document().set(
            mapOf(
                "title" to reminder.title,
                "dueAtMillis" to reminder.dueAtMillis,
                "dueAtKm" to reminder.dueAtKm,
                "notes" to reminder.notes,
                "createdBy" to uid,
                "createdAt" to System.currentTimeMillis(),
            ),
        )

    fun deleteReminder(vehicleId: String, reminderId: String): Task<Void> =
        reminders(vehicleId).document(reminderId).delete()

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

    private companion object {
        const val INVITE_LENGTH = 10
        const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }
}
