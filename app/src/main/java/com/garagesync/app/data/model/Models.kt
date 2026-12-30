package com.garagesync.app.data.model

data class Vehicle(
    val id: String = "",
    val name: String = "",
    val makeModel: String = "",
    val type: String = "Car",
    val registration: String = "",
    val fuelType: String = "Petrol",
    val year: Int? = null,
    val tankSize: Double? = null,
    val odometerKm: Double = 0.0,
    val ownerId: String = "",
    val members: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val nextServiceDueKm: Double? = null,
    val nextServiceDueMillis: Long? = null,
    val nextServiceFromKm: Double? = null,
    val nextServiceNote: String = "",
) {
    val fuelUnit: String
        get() = when (fuelType) {
            "Electric" -> "kWh"
            "CNG" -> "kg"
            else -> "L"
        }

    val fuelUnitWord: String
        get() = when (fuelType) {
            "Electric" -> "kWh"
            "CNG" -> "kg"
            else -> "litre"
        }

    val mileageUnit: String get() = if (fuelUnit == "L") "km/l" else "km/$fuelUnit"

    val serviceName: String get() = nextServiceNote.ifBlank { "General service" }

    val hasNextService: Boolean get() = nextServiceDueKm != null || nextServiceDueMillis != null
}

/** [distanceKm], [mileageKmPerLitre], [costPerKm] and [measuredKm] are worked out from the whole history, never stored. */
data class FuelEntry(
    val id: String = "",
    val odometerKm: Double = 0.0,
    val litres: Double = 0.0,
    val amount: Double = 0.0,
    val filledToTop: Boolean = true,
    val fuelStation: String = "",
    val billBase64: String = "",
    val billMimeType: String = "",
    val createdBy: String = "",
    val dateMillis: Long = 0L,
    val isPending: Boolean = false,
    val distanceKm: Double? = null,
    val measuredKm: Double? = null,
    val mileageKmPerLitre: Double? = null,
    val costPerKm: Double? = null,
)

data class ServiceEntry(
    val id: String = "",
    val odometerKm: Double = 0.0,
    val description: String = "",
    val cost: Double = 0.0,
    val labourCost: Double? = null,
    val location: String = "",
    val nextCheckKm: Double? = null,
    val note: String = "",
    val billBase64: String = "",
    val billMimeType: String = "",
    val dateMillis: Long = 0L,
    val createdBy: String = "",
    val isPending: Boolean = false,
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

data class Attachment(val base64: String, val mimeType: String, val title: String) {
    val isPdf: Boolean get() = mimeType == "application/pdf"
}
