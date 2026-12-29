package com.garagesync.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.garagesync.app.AppGraph
import com.garagesync.app.data.model.FuelEntry
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GarageSyncViewModel(appGraph: AppGraph) : ViewModel() {

    private val authRepository = appGraph.authRepository
    private val vehicleRepository = appGraph.vehicleRepository
    private val fuelRepository = appGraph.fuelRepository

    val currentUser: StateFlow<FirebaseUser?> = authRepository.authState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), authRepository.currentUser)

    private val _vehicleId = MutableStateFlow<String?>(null)
    val vehicleId: StateFlow<String?> = _vehicleId.asStateFlow()

    private val _fuelEntries = MutableStateFlow<List<FuelEntry>>(emptyList())
    val fuelEntries: StateFlow<List<FuelEntry>> = _fuelEntries.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        viewModelScope.launch {
            currentUser.collect { user ->
                if (user != null) {
                    onSignedIn(user.uid)
                } else {
                    _vehicleId.value = null
                    _fuelEntries.value = emptyList()
                }
            }
        }
    }

    private suspend fun onSignedIn(uid: String) {
        val id = runCatching { vehicleRepository.ensureDefaultVehicle(uid) }.getOrNull() ?: return
        _vehicleId.value = id
        viewModelScope.launch {
            fuelRepository.observeEntries(id).collect { _fuelEntries.value = it }
        }
    }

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

    fun addFuelEntry(odometerKm: Double, litres: Double, amount: Double, onDone: () -> Unit) {
        val uid = currentUser.value?.uid ?: return
        val vid = _vehicleId.value ?: return
        _isSaving.value = true
        viewModelScope.launch {
            runCatching { fuelRepository.addFuelEntry(vid, uid, odometerKm, litres, amount) }
            _isSaving.value = false
            onDone()
        }
    }
}
