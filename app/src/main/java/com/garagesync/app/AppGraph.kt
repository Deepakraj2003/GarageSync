package com.garagesync.app

import android.content.Context
import com.garagesync.app.data.Settings
import com.garagesync.app.data.repo.AuthRepository
import com.garagesync.app.data.repo.FuelRepository
import com.garagesync.app.data.repo.PaperRepository
import com.garagesync.app.data.repo.ServiceRepository
import com.garagesync.app.data.repo.VehicleRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AppGraph(context: Context) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    val settings = Settings(context)
    val authRepository = AuthRepository(auth)
    val vehicleRepository = VehicleRepository(firestore)
    val fuelRepository = FuelRepository(firestore)
    val serviceRepository = ServiceRepository(firestore)
    val paperRepository = PaperRepository(firestore)
}
