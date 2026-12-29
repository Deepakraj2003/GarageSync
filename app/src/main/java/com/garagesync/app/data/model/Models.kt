package com.garagesync.app.data.model

data class Vehicle(
    val id: String = "",
    val name: String = "",
    val makeModel: String = "",
    val ownerId: String = "",
    val members: List<String> = emptyList(),
)

data class FuelEntry(
    val id: String = "",
    val odometerKm: Double = 0.0,
    val litres: Double = 0.0,
    val amount: Double = 0.0,
    val distanceKm: Double? = null,
    val mileageKmPerLitre: Double? = null,
    val costPerKm: Double? = null,
    val createdBy: String = "",
    val createdAtMillis: Long = 0L,
    val isPending: Boolean = false,
)
