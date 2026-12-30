package com.garagesync.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.garagesync.app.AppGraph
import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.DocumentVersion
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.data.model.FuelFillReport
import com.garagesync.app.data.model.PaperDocument
import com.garagesync.app.data.model.ServiceEntry
import com.garagesync.app.data.model.Vehicle
import com.garagesync.app.data.model.VehicleDetailField
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GarageSyncViewModel(appGraph: AppGraph) : ViewModel() {

    private val authRepository = appGraph.authRepository
    private val vehicleRepository = appGraph.vehicleRepository
    private val fuelRepository = appGraph.fuelRepository
    private val serviceRepository = appGraph.serviceRepository
    private val paperRepository = appGraph.paperRepository

    val currentUser: StateFlow<FirebaseUser?> = authRepository.authState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), authRepository.currentUser)

    val vehicles: StateFlow<List<Vehicle>> = currentUser
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList()) else vehicleRepository.observeVehiclesForUser(uid).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The user's first vehicle, or null if they haven't added one yet. */
    val vehicleId: StateFlow<String?> = vehicles
        .map { it.firstOrNull()?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val fuelEntries: StateFlow<List<FuelEntry>> = vehicleId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else fuelRepository.observeEntries(id).catch { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun signIn(email: String, password: String) {
        _isAuthBusy.value = true
        _authError.value = null
        viewModelScope.launch {
            authRepository.signIn(email, password)
                .onFailure { _authError.value = it.message ?: "Sign in failed" }
            _isAuthBusy.value = false
        }
    }

    fun signUp(email: String, password: String) {
        _isAuthBusy.value = true
        _authError.value = null
        viewModelScope.launch {
            authRepository.signUp(email, password)
                .onFailure { _authError.value = it.message ?: "Sign up failed" }
            _isAuthBusy.value = false
        }
    }

    fun signOut() = authRepository.signOut()

    fun vehicle(vehicleId: String): Vehicle? = vehicles.value.firstOrNull { it.id == vehicleId }

    fun fuelEntriesFlow(vehicleId: String): Flow<List<FuelEntry>> =
        fuelRepository.observeEntries(vehicleId).catch { emit(emptyList()) }

    fun serviceEntriesFlow(vehicleId: String): Flow<List<ServiceEntry>> =
        serviceRepository.observeEntries(vehicleId).catch { emit(emptyList()) }

    fun documentsFlow(vehicleId: String): Flow<List<PaperDocument>> =
        paperRepository.observeDocuments(vehicleId).catch { emit(emptyList()) }

    fun documentVersionsFlow(vehicleId: String, documentId: String): Flow<List<DocumentVersion>> =
        paperRepository.observeVersions(vehicleId, documentId).catch { emit(emptyList()) }

    fun vehicleDetailsFlow(vehicleId: String): Flow<List<VehicleDetailField>> =
        vehicleRepository.observeDetails(vehicleId).catch { emit(emptyList()) }

    fun customRemindersFlow(vehicleId: String): Flow<List<CustomReminder>> =
        vehicleRepository.observeReminders(vehicleId).catch { emit(emptyList()) }

    fun addFuelEntry(
        vehicleId: String,
        odometerKm: Double,
        litres: Double,
        amount: Double,
        fuelStation: String,
        dateMillis: Long,
        onDone: (FuelFillReport?) -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            val report = runCatching { fuelRepository.addFuelEntry(vehicleId, uid, odometerKm, litres, amount, fuelStation, dateMillis) }.getOrNull()
            _isSaving.value = false
            onDone(report)
        }
    }

    fun updateFuelEntry(
        vehicleId: String,
        entryId: String,
        odometerKm: Double,
        litres: Double,
        amount: Double,
        fuelStation: String,
        dateMillis: Long,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { fuelRepository.updateFuelEntry(vehicleId, entryId, uid, odometerKm, litres, amount, fuelStation, dateMillis) }
            _isSaving.value = false
            onDone()
        }
    }

    fun addServiceEntry(
        vehicleId: String,
        odometerKm: Double,
        description: String,
        cost: Double,
        location: String,
        billBase64: String,
        billMimeType: String,
        dateMillis: Long,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching {
                serviceRepository.addServiceEntry(
                    vehicleId, uid, odometerKm, description, cost, location, billBase64, billMimeType, dateMillis,
                )
            }
            _isSaving.value = false
            onDone()
        }
    }

    fun updateServiceEntry(
        vehicleId: String,
        entryId: String,
        odometerKm: Double,
        description: String,
        cost: Double,
        location: String,
        billBase64: String,
        billMimeType: String,
        dateMillis: Long,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching {
                serviceRepository.updateServiceEntry(
                    vehicleId, entryId, uid, odometerKm, description, cost, location, billBase64, billMimeType, dateMillis,
                )
            }
            _isSaving.value = false
            onDone()
        }
    }

    fun addDocument(
        vehicleId: String,
        title: String,
        type: String,
        expiryMillis: Long?,
        notes: String,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { paperRepository.addDocument(vehicleId, uid, title, type, expiryMillis, notes) }
            _isSaving.value = false
            onDone()
        }
    }

    fun addDocumentVersion(
        vehicleId: String,
        documentId: String,
        imageBase64: String,
        mimeType: String,
        sizeBytes: Long,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { paperRepository.addVersion(vehicleId, documentId, uid, imageBase64, mimeType, sizeBytes) }
            _isSaving.value = false
            onDone()
        }
    }

    fun deleteDocumentVersion(vehicleId: String, documentId: String, versionId: String) {
        paperRepository.deleteVersion(vehicleId, documentId, versionId)
    }

    fun addVehicleDetail(vehicleId: String, label: String, value: String, sortOrder: Int, onDone: () -> Unit) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { vehicleRepository.addDetail(vehicleId, uid, label, value, sortOrder) }
            _isSaving.value = false
            onDone()
        }
    }

    fun deleteVehicleDetail(vehicleId: String, detailId: String) {
        vehicleRepository.deleteDetail(vehicleId, detailId)
    }

    fun addCustomReminder(
        vehicleId: String,
        title: String,
        dueAtMillis: Long?,
        dueAtKm: Double?,
        notes: String,
        onDone: () -> Unit,
    ) {
        val uid = currentUser.value?.uid ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { vehicleRepository.addReminder(vehicleId, uid, title, dueAtMillis, dueAtKm, notes) }
            _isSaving.value = false
            onDone()
        }
    }

    fun deleteCustomReminder(vehicleId: String, reminderId: String) {
        vehicleRepository.deleteReminder(vehicleId, reminderId)
    }

    fun createVehicle(name: String, makeModel: String, onDone: (String?) -> Unit) {
        val uid = currentUser.value?.uid
        if (uid == null) {
            onDone(null)
            return
        }
        viewModelScope.launch {
            val id = runCatching { vehicleRepository.createVehicle(uid, name, makeModel) }.getOrNull()
            onDone(id)
        }
    }

    fun setNextServiceReminder(vehicleId: String, dueKm: Double?, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching { vehicleRepository.setNextServiceReminder(vehicleId, dueKm, note) }
            onDone()
        }
    }
}
