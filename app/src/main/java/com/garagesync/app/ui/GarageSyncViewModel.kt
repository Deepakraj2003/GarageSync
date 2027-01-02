package com.garagesync.app.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.garagesync.app.AppGraph
import com.garagesync.app.data.Prefs
import com.garagesync.app.data.logic.VehicleData
import com.garagesync.app.data.model.Attachment
import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.DocumentVersion
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.data.model.PaperDocument
import com.garagesync.app.data.model.ServiceEntry
import com.garagesync.app.data.model.Vehicle
import com.garagesync.app.data.model.VehicleDetailField
import com.garagesync.app.data.repo.InviteException
import com.garagesync.app.data.repo.PhoneCode
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GarageSyncViewModel(appGraph: AppGraph) : ViewModel() {

    private val settings = appGraph.settings
    private val authRepository = appGraph.authRepository
    private val vehicleRepository = appGraph.vehicleRepository
    private val fuelRepository = appGraph.fuelRepository
    private val serviceRepository = appGraph.serviceRepository
    private val paperRepository = appGraph.paperRepository

    val prefs: StateFlow<Prefs> = settings.prefs

    val currentUser: StateFlow<FirebaseUser?> = authRepository.authState
        .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.currentUser)

    private val _displayName = MutableStateFlow(authRepository.currentUser?.displayName.orEmpty())
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private fun <T> Flow<T>.share(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private val vehicles: StateFlow<List<Vehicle>?> = currentUser
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(null)
            } else {
                vehicleRepository.observeVehiclesForUser(uid)
                    .map { list -> list.sortedBy { it.name.lowercase() } as List<Vehicle>? }
                    .catch { emit(emptyList()) }
            }
        }
        .share(null)

    /** Null until the first load finishes, so screens can tell "loading" from "no vehicles yet". */
    val garage: StateFlow<List<VehicleData>?> = vehicles
        .map { list -> list?.map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            when {
                ids == null -> flowOf(null)
                ids.isEmpty() -> flowOf(emptyMap())
                else -> combine(ids.map { id -> entriesFlow(id) }) { it.toMap() }
            }
        }
        .combine(vehicles) { entries, list ->
            if (entries == null || list == null) {
                null
            } else {
                list.map { v -> VehicleData(v, entries[v.id]?.first.orEmpty(), entries[v.id]?.second.orEmpty()) }
            }
        }
        .share(null)

    private fun entriesFlow(id: String): Flow<Pair<String, Pair<List<FuelEntry>, List<ServiceEntry>>>> = combine(
        fuelRepository.observeEntries(id).catch { emit(emptyList()) },
        serviceRepository.observeEntries(id).catch { emit(emptyList()) },
    ) { fuel, service -> id to (fuel to service) }

    val selected: StateFlow<VehicleData?> = combine(garage, prefs) { list, prefs ->
        list?.firstOrNull { it.vehicle.id == prefs.selectedVehicleId } ?: list?.firstOrNull()
    }.share(null)

    private fun <T> forSelected(source: (String) -> Flow<List<T>>): StateFlow<List<T>> = selected
        .map { it?.vehicle?.id }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else source(id).catch { emit(emptyList()) } }
        .share(emptyList())

    val documents: StateFlow<List<PaperDocument>> = forSelected(paperRepository::observeDocuments)
    val reminders: StateFlow<List<CustomReminder>> = forSelected(vehicleRepository::observeReminders)
    val details: StateFlow<List<VehicleDetailField>> = forSelected(vehicleRepository::observeDetails)

    fun versionsFlow(documentId: String): Flow<List<DocumentVersion>> {
        val id = selected.value?.vehicle?.id ?: return flowOf(emptyList())
        return paperRepository.observeVersions(id, documentId).catch { emit(emptyList()) }
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun showMessage(text: String?) {
        _message.value = text
    }

    private fun Task<*>.reportFailure() {
        addOnFailureListener { showMessage("That change couldn't be saved. ${it.localizedMessage.orEmpty()}".trim()) }
    }

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    fun setVaultUnlocked(unlocked: Boolean) {
        _vaultUnlocked.value = unlocked
    }

    var openAttachment: Attachment? = null

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun busy(block: suspend () -> Unit) {
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun signIn(email: String, password: String) = busy {
        authRepository.signIn(email, password)
            .onSuccess { _displayName.value = authRepository.currentUser?.displayName.orEmpty() }
            .onFailure { showMessage(it.localizedMessage ?: "Sign in failed") }
    }

    fun signUp(email: String, password: String) = busy {
        authRepository.signUp(email, password)
            .onSuccess { _displayName.value = "" }
            .onFailure { showMessage(it.localizedMessage ?: "Sign up failed") }
    }

    fun sendPasswordReset(email: String) = busy {
        authRepository.sendPasswordReset(email)
            .onSuccess { showMessage("If $email has an account, a reset link is on its way.") }
            .onFailure { showMessage(it.localizedMessage ?: "Couldn't send the reset email") }
    }

    private val _phoneCode = MutableStateFlow<PhoneCode?>(null)

    /** Set once a code has been sent, until it is used or the number is changed. */
    val phoneCode: StateFlow<PhoneCode?> = _phoneCode.asStateFlow()

    fun requestPhoneCode(activity: Activity, phone: String) {
        if (_isBusy.value) return
        _isBusy.value = true
        authRepository.requestPhoneCode(
            activity, phone, _phoneCode.value?.takeIf { it.phone == phone }?.resendToken,
            onCodeSent = {
                _isBusy.value = false
                _phoneCode.value = it
            },
            onVerified = {
                _isBusy.value = false
                if (currentUser.value == null) signInWithPhone(it)
            },
            onFailed = {
                _isBusy.value = false
                showMessage(
                    when (it) {
                        is FirebaseAuthInvalidCredentialsException -> "That phone number doesn't look right."
                        is FirebaseTooManyRequestsException -> "Too many codes sent. Try again later, or sign in with email."
                        is FirebaseAuthException if it.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
                            "Codes can't be sent to this country yet. Sign in with email instead."
                        else -> "Couldn't send the code. ${it.localizedMessage.orEmpty()}".trim()
                    },
                )
            },
        )
    }

    fun submitPhoneCode(code: String) {
        val sent = _phoneCode.value ?: return
        signInWithPhone(PhoneAuthProvider.getCredential(sent.verificationId, code))
    }

    fun clearPhoneCode() {
        _phoneCode.value = null
    }

    private fun signInWithPhone(credential: PhoneAuthCredential) = busy {
        authRepository.signIn(credential)
            .onSuccess {
                _displayName.value = authRepository.currentUser?.displayName.orEmpty()
                clearPhoneCode()
            }
            .onFailure {
                showMessage(
                    if (it is FirebaseAuthInvalidCredentialsException) "That code isn't right, or it has expired."
                    else it.localizedMessage ?: "Sign in failed",
                )
            }
    }

    fun signOut() {
        setVaultUnlocked(false)
        openAttachment = null
        updatePrefs { it.copy(selectedVehicleId = null) }
        authRepository.signOut()
    }

    fun setDisplayName(name: String) = busy {
        authRepository.setDisplayName(name)
            .onSuccess {
                _displayName.value = name
                val uid = currentUser.value?.uid ?: return@onSuccess
                vehicles.value.orEmpty().forEach { vehicleRepository.setMemberName(it.id, uid, name).reportFailure() }
            }
            .onFailure { showMessage(it.localizedMessage ?: "Couldn't save your name") }
    }

    fun updatePrefs(change: (Prefs) -> Prefs) = settings.update(change)

    fun selectVehicle(id: String) = updatePrefs { it.copy(selectedVehicleId = id) }

    private fun shownName(): String =
        displayName.value.ifBlank { currentUser.value?.email.orEmpty().substringBefore('@') }.ifBlank { "Member" }

    fun saveVehicle(vehicle: Vehicle) {
        val uid = currentUser.value?.uid ?: return
        if (vehicle.id.isBlank()) {
            val (id, task) = vehicleRepository.createVehicle(uid, shownName(), vehicle)
            task.reportFailure()
            selectVehicle(id)
        } else {
            vehicleRepository.updateVehicle(vehicle).reportFailure()
        }
    }

    fun createInvite(vehicleId: String, onReady: (String) -> Unit) = busy {
        val uid = currentUser.value?.uid ?: return@busy
        runCatching { vehicleRepository.createInvite(vehicleId, uid) }
            .onSuccess(onReady)
            .onFailure { showMessage("Couldn't create an invite. ${it.localizedMessage.orEmpty()}".trim()) }
    }

    fun joinWithInvite(code: String, onJoined: () -> Unit) = busy {
        val uid = currentUser.value?.uid ?: return@busy
        runCatching { vehicleRepository.joinWithInvite(code, uid, shownName()) }
            .onSuccess {
                selectVehicle(it)
                onJoined()
            }
            .onFailure {
                showMessage(if (it is InviteException) it.message else "Couldn't join. ${it.localizedMessage.orEmpty()}".trim())
            }
    }

    fun removeMember(vehicle: Vehicle, memberId: String, name: String) = busy {
        runCatching { vehicleRepository.removeMember(vehicle.id, vehicle.ownerId, memberId) }
            .onSuccess { showMessage("$name can no longer see ${vehicle.name}.") }
            .onFailure { showMessage(sharingProblem("Couldn't remove $name.", it)) }
    }

    fun leaveVehicle(vehicle: Vehicle, onLeft: () -> Unit) = busy {
        val uid = currentUser.value?.uid ?: return@busy
        runCatching { vehicleRepository.leaveVehicle(vehicle.id, uid) }
            .onSuccess {
                updatePrefs { it.copy(selectedVehicleId = null) }
                showMessage("You left ${vehicle.name}.")
                onLeft()
            }
            .onFailure { showMessage(sharingProblem("Couldn't leave ${vehicle.name}.", it)) }
    }

    private fun sharingProblem(what: String, cause: Throwable): String {
        val offline = (cause as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.UNAVAILABLE
        return if (offline) "$what Connect to the internet and try again." else "$what ${cause.localizedMessage.orEmpty()}".trim()
    }

    fun saveFuel(vehicleId: String, entry: FuelEntry) {
        val uid = currentUser.value?.uid ?: return
        fuelRepository.save(vehicleId, entry.copy(createdBy = entry.createdBy.ifBlank { uid })).reportFailure()
    }

    fun deleteFuel(vehicleId: String, entryId: String) = fuelRepository.delete(vehicleId, entryId).reportFailure()

    fun saveService(vehicleId: String, entry: ServiceEntry) {
        val uid = currentUser.value?.uid ?: return
        serviceRepository.save(vehicleId, entry.copy(createdBy = entry.createdBy.ifBlank { uid })).reportFailure()
    }

    fun deleteService(vehicleId: String, entryId: String) = serviceRepository.delete(vehicleId, entryId).reportFailure()

    fun addDocument(vehicleId: String, document: PaperDocument, file: Attachment?) {
        val uid = currentUser.value?.uid ?: return
        val id = paperRepository.newDocumentId(vehicleId)
        paperRepository.addDocument(vehicleId, uid, document.copy(id = id)).reportFailure()
        if (file != null) addVersion(vehicleId, id, 1, file)
    }

    fun setDocumentExpiry(vehicleId: String, documentId: String, expiryMillis: Long) =
        paperRepository.setExpiry(vehicleId, documentId, expiryMillis).reportFailure()

    fun addVersion(vehicleId: String, documentId: String, versionNumber: Int, file: Attachment) {
        val uid = currentUser.value?.uid ?: return
        paperRepository.addVersion(
            vehicleId, documentId, uid, versionNumber, file.base64, file.mimeType, file.base64.length * 3L / 4,
        ).reportFailure()
    }

    fun deleteVersion(vehicleId: String, documentId: String, versionId: String) =
        paperRepository.deleteVersion(vehicleId, documentId, versionId).reportFailure()

    fun deleteDocument(vehicleId: String, documentId: String, versionIds: List<String>) =
        paperRepository.deleteDocument(vehicleId, documentId, versionIds).reportFailure()

    fun addDetail(vehicleId: String, label: String, value: String) {
        val uid = currentUser.value?.uid ?: return
        val order = (details.value.maxOfOrNull { it.sortOrder } ?: -1) + 1
        vehicleRepository.addDetail(vehicleId, uid, label, value, order).reportFailure()
    }

    fun deleteDetail(vehicleId: String, detailId: String) = vehicleRepository.deleteDetail(vehicleId, detailId).reportFailure()

    fun addReminder(vehicleId: String, reminder: CustomReminder) {
        val uid = currentUser.value?.uid ?: return
        vehicleRepository.addReminder(vehicleId, uid, reminder).reportFailure()
    }

    fun deleteReminder(vehicleId: String, reminderId: String) =
        vehicleRepository.deleteReminder(vehicleId, reminderId).reportFailure()
}
