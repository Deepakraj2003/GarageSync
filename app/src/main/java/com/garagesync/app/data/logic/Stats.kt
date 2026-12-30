package com.garagesync.app.data.logic

import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.data.model.ServiceEntry
import com.garagesync.app.data.model.Vehicle
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun daysUntil(millis: Long, today: LocalDate = LocalDate.now()): Int =
    ChronoUnit.DAYS.between(today, millis.toLocalDate()).toInt()

/**
 * Fills in distance and mileage, returning entries highest odometer first. Mileage only
 * holds from one full tank to the next, so fuel from part fills in between is carried forward.
 */
fun withMileage(entries: List<FuelEntry>): List<FuelEntry> {
    var previous: FuelEntry? = null
    var lastFull: FuelEntry? = null
    var litres = 0.0
    var amount = 0.0
    return entries.sortedWith(compareBy({ it.odometerKm }, { it.dateMillis })).map { entry ->
        val distance = previous?.let { entry.odometerKm - it.odometerKm }?.takeIf { it > 0 }
        litres += entry.litres
        amount += entry.amount
        val measured = lastFull?.takeIf { entry.filledToTop && litres > 0 }
            ?.let { entry.odometerKm - it.odometerKm }?.takeIf { it > 0 }
        val result = entry.copy(
            distanceKm = distance,
            measuredKm = measured,
            mileageKmPerLitre = measured?.let { it / litres },
            costPerKm = measured?.let { amount / it },
        )
        if (entry.filledToTop) {
            lastFull = entry
            litres = 0.0
            amount = 0.0
        }
        previous = entry
        result
    }.reversed()
}

fun averageMileage(entries: List<FuelEntry>): Double? {
    val measured = entries.filter { it.measuredKm != null && it.mileageKmPerLitre != null }
    val litres = measured.sumOf { it.measuredKm!! / it.mileageKmPerLitre!! }
    return if (litres > 0) measured.sumOf { it.measuredKm!! } / litres else null
}

fun averageCostPerKm(entries: List<FuelEntry>): Double? {
    val measured = entries.filter { it.measuredKm != null && it.costPerKm != null }
    val km = measured.sumOf { it.measuredKm!! }
    return if (km > 0) measured.sumOf { it.costPerKm!! * it.measuredKm!! } / km else null
}

data class MonthSpend(val month: YearMonth, val fuel: Double, val service: Double) {
    val total: Double get() = fuel + service
}

data class VehicleData(
    val vehicle: Vehicle,
    val fuel: List<FuelEntry> = emptyList(),
    val service: List<ServiceEntry> = emptyList(),
) {
    val odometer: Double =
        maxOf(vehicle.odometerKm, fuel.maxOfOrNull { it.odometerKm } ?: 0.0, service.maxOfOrNull { it.odometerKm } ?: 0.0)

    val average: Double? = averageMileage(fuel)

    val kmToService: Double? = vehicle.nextServiceDueKm?.let { it - odometer }

    val serviceProgress: Float? = vehicle.nextServiceDueKm?.let { due ->
        val from = vehicle.nextServiceFromKm ?: (due - DEFAULT_SERVICE_INTERVAL_KM).coerceAtLeast(0.0)
        if (due <= from) 1f else ((odometer - from) / (due - from)).toFloat().coerceIn(0f, 1f)
    }

    val hasPending: Boolean = fuel.any { it.isPending } || service.any { it.isPending }

    fun months(count: Int, now: YearMonth = YearMonth.now()): List<MonthSpend> =
        (count - 1 downTo 0).map { back ->
            val month = now.minusMonths(back.toLong())
            MonthSpend(
                month,
                fuel.filter { YearMonth.from(it.dateMillis.toLocalDate()) == month }.sumOf { it.amount },
                service.filter { YearMonth.from(it.dateMillis.toLocalDate()) == month }.sumOf { it.cost },
            )
        }
}

const val DEFAULT_SERVICE_INTERVAL_KM = 10_000.0
