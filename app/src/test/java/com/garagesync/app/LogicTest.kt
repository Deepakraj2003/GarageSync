package com.garagesync.app

import com.garagesync.app.data.logic.VehicleData
import com.garagesync.app.data.logic.averageCostPerKm
import com.garagesync.app.data.logic.averageMileage
import com.garagesync.app.data.logic.reachedOffset
import com.garagesync.app.data.logic.reminderItems
import com.garagesync.app.data.logic.withMileage
import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.FuelEntry
import com.garagesync.app.data.model.PaperDocument
import com.garagesync.app.data.model.ServiceEntry
import com.garagesync.app.data.model.Vehicle
import com.garagesync.app.util.money
import com.garagesync.app.util.parseNumber
import com.garagesync.app.util.toMillis
import com.garagesync.app.util.writeExcel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class LogicTest {
    private fun fill(odo: Double, litres: Double, amount: Double = litres * 100, full: Boolean = true) =
        FuelEntry(id = "$odo", odometerKm = odo, litres = litres, amount = amount, filledToTop = full)

    @Test
    fun firstFillHasNoMileage() {
        val entry = withMileage(listOf(fill(1000.0, 10.0))).single()
        assertNull(entry.mileageKmPerLitre)
        assertNull(entry.distanceKm)
    }

    @Test
    fun mileageRunsFromFullTankToFullTank() {
        val (latest, first) = withMileage(listOf(fill(1200.0, 10.0), fill(1000.0, 8.0)))
        assertEquals(20.0, latest.mileageKmPerLitre!!, 1e-9)
        assertEquals(5.0, latest.costPerKm!!, 1e-9)
        assertNull(first.mileageKmPerLitre)
    }

    @Test
    fun partFillIsCarriedToTheNextFullTank() {
        val (full, part, _) = withMileage(
            listOf(fill(1000.0, 10.0), fill(1100.0, 4.0, full = false), fill(1300.0, 11.0)),
        )
        assertNull(part.mileageKmPerLitre)
        assertEquals(100.0, part.distanceKm!!, 1e-9)
        assertEquals(300.0 / 15.0, full.mileageKmPerLitre!!, 1e-9)
        assertEquals(200.0, full.distanceKm!!, 1e-9)
    }

    @Test
    fun repeatedOdometerDoesNotDivideByZero() {
        val entries = withMileage(listOf(fill(1000.0, 10.0), fill(1000.0, 5.0)))
        assertEquals(listOf(null, null), entries.map { it.mileageKmPerLitre })
        assertNull(averageMileage(entries))
        assertNull(averageCostPerKm(entries))
    }

    @Test
    fun averageIsWeightedByDistance() {
        val entries = withMileage(listOf(fill(0.0, 1.0), fill(100.0, 10.0), fill(400.0, 10.0)))
        assertEquals(20.0, averageMileage(entries)!!, 1e-9)
    }

    @Test
    fun serviceProgressMatchesDesign() {
        val data = VehicleData(Vehicle(odometerKm = 6000.0, nextServiceDueKm = 10_000.0))
        assertEquals(4000.0, data.kmToService!!, 0.0)
        assertEquals(0.6f, data.serviceProgress!!, 1e-6f)
        val overdue = VehicleData(Vehicle(odometerKm = 11_000.0, nextServiceDueKm = 10_000.0))
        assertEquals(1f, overdue.serviceProgress!!, 0f)
    }

    @Test
    fun monthlySpendingSplitsFuelAndService() {
        val dec = LocalDate.of(2026, 12, 5).toMillis()
        val nov = LocalDate.of(2026, 11, 30).toMillis()
        val data = VehicleData(
            Vehicle(),
            listOf(FuelEntry(amount = 100.0, dateMillis = dec), FuelEntry(amount = 40.0, dateMillis = nov)),
            listOf(ServiceEntry(cost = 60.0, dateMillis = dec)),
        )
        val months = data.months(6, YearMonth.of(2026, 12))
        assertEquals(6, months.size)
        assertEquals(160.0, months[5].total, 0.0)
        assertEquals(40.0, months[4].total, 0.0)
        assertEquals(0.0, months[0].total, 0.0)
    }

    @Test
    fun reminderOffsets() {
        val all = setOf(30, 7, 1)
        assertNull(reachedOffset(31, all))
        assertEquals(30, reachedOffset(30, all))
        assertEquals(30, reachedOffset(8, all))
        assertEquals(7, reachedOffset(5, all))
        assertEquals(1, reachedOffset(0, all))
        assertNull(reachedOffset(-1, all))
        assertNull(reachedOffset(5, emptySet()))
    }

    @Test
    fun remindersAreSoonestFirstWithOdometerOnlyLast() {
        val items = reminderItems(
            Vehicle(id = "v", nextServiceDueKm = 10_000.0),
            listOf(PaperDocument(id = "p", type = "PUC", expiryMillis = 200), PaperDocument(id = "rc", type = "RC")),
            listOf(CustomReminder(id = "c", title = "Tyres", dueAtMillis = 100)),
        )
        assertEquals(listOf("c", "p", "v"), items.map { it.id })
    }

    @Test
    fun moneyUsesIndianGrouping() {
        assertEquals("\u20B91,121", money(1121.4))
        assertEquals("\u20B912,34,567", money(1234567.0))
        assertEquals("\u20B9950", money(950.0))
        assertEquals(6230.5, parseNumber("6,230.5")!!, 0.0)
        assertNull(parseNumber("NaN"))
    }

    @Test
    fun excelPartsAreWellFormed() {
        val out = ByteArrayOutputStream()
        writeExcel(out, listOf("Fuel" to listOf(listOf("Name", "Km"), listOf("A & <B>", 12.345, null))))
        System.getProperty("xlsxOut")?.let { java.io.File(it).writeBytes(out.toByteArray()) }
        val parts = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach {
                parts += it.name
                assertNotNull(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(zip.readBytes())))
            }
        }
        assertEquals(5, parts.size)
    }

    @Test
    fun phoneNumbersBecomeInternational() {
        assertEquals("+919876543210", com.garagesync.app.util.normalizePhone("98765 43210"))
        assertEquals("+919876543210", com.garagesync.app.util.normalizePhone("098765-43210"))
        assertEquals("+919876543210", com.garagesync.app.util.normalizePhone("+91 98765 43210"))
        assertEquals("+16505553434", com.garagesync.app.util.normalizePhone("+1 650-555-3434"))
        assertEquals(null, com.garagesync.app.util.normalizePhone("12345"))
    }
}
