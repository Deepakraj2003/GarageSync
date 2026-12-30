package com.garagesync.app.data.model

data class Vehicle(
    val id: String = "",
    val name: String = "",
    val makeModel: String = "",
    val ownerId: String = "",
    val members: List<String> = emptyList(),
    val nextServiceDueKm: Double? = null,
    val nextServiceNote: String = "",
)

data class FuelEntry(
    val id: String = "",
    val odometerKm: Double = 0.0,
    val litres: Double = 0.0,
    val amount: Double = 0.0,
    val distanceKm: Double? = null,
    val mileageKmPerLitre: Double? = null,
    val costPerKm: Double? = null,
    val fuelStation: String = "",
    val createdBy: String = "",
    val dateMillis: Long = 0L,
    val isPending: Boolean = false,
)

data class ServiceEntry(
    val id: String = "",
    val odometerKm: Double = 0.0,
    val description: String = "",
    val cost: Double = 0.0,
    val location: String = "",
    val billBase64: String = "",
    val billMimeType: String = "",
    val dateMillis: Long = 0L,
    val createdBy: String = "",
    val isPending: Boolean = false,
)

data class FuelFillReport(
    val distanceKm: Double?,
    val mileageKmPerLitre: Double?,
    val costPerKm: Double?,
)

data class PaperDocument(
    val id: String = "",
    val title: String = "",
    val type: String = "",
    val expiryMillis: Long? = null,
    val notes: String = "",
    val createdBy: String = "",
    val isPending: Boolean = false,
)

data class DocumentVersion(
    val id: String = "",
    val versionNumber: Int = 1,
    val imageBase64: String = "",
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val isPending: Boolean = false,
)

data class VehicleDetailField(
    val id: String = "",
    val label: String = "",
    val value: String = "",
    val sortOrder: Int = 0,
    val createdBy: String = "",
    val isPending: Boolean = false,
)

data class CustomReminder(
    val id: String = "",
    val title: String = "",
    val dueAtMillis: Long? = null,
    val dueAtKm: Double? = null,
    val notes: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val isPending: Boolean = false,
)
