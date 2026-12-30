package com.garagesync.app.util

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.garagesync.app.data.logic.VehicleData
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val FUEL_HEADER = listOf(
    "Vehicle", "Date", "Odometer (km)", "Fuel added", "Unit", "Amount", "Filled to the top", "Mileage", "Cost per km", "Fuel station",
)
private val SERVICE_HEADER = listOf(
    "Vehicle", "Date", "Odometer (km)", "Work done", "Amount", "Labour", "Workshop", "Next check (km)", "Note",
)

fun fuelRows(data: List<VehicleData>): List<List<Any?>> = listOf(FUEL_HEADER) + data.flatMap { d ->
    d.fuel.map {
        listOf(
            d.vehicle.name, fullDate(it.dateMillis), it.odometerKm, it.litres, d.vehicle.fuelUnit, it.amount,
            if (it.filledToTop) "Yes" else "No", it.mileageKmPerLitre, it.costPerKm, it.fuelStation,
        )
    }
}

fun serviceRows(data: List<VehicleData>): List<List<Any?>> = listOf(SERVICE_HEADER) + data.flatMap { d ->
    d.service.map {
        listOf(
            d.vehicle.name, fullDate(it.dateMillis), it.odometerKm, it.description, it.cost, it.labourCost,
            it.location, it.nextCheckKm, it.note,
        )
    }
}

private fun String.xml(): String = filter { it >= ' ' || it == '\n' || it == '\t' }
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private fun sheetXml(rows: List<List<Any?>>): String = buildString {
    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
    rows.forEachIndexed { r, row ->
        append("""<row r="${r + 1}">""")
        row.forEachIndexed { c, value ->
            val ref = "${'A' + c}${r + 1}"
            when (value) {
                null, "" -> Unit
                is Number -> append("""<c r="$ref"><v>${Math.round(value.toDouble() * 100) / 100.0}</v></c>""")
                else -> append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${value.toString().xml()}</t></is></c>""")
            }
        }
        append("</row>")
    }
    append("</sheetData></worksheet>")
}

fun writeExcel(out: OutputStream, sheets: List<Pair<String, List<List<Any?>>>>) {
    val header = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    val pkg = "http://schemas.openxmlformats.org/package/2006"
    val doc = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    val main = "application/vnd.openxmlformats-officedocument.spreadsheetml"
    ZipOutputStream(out).use { zip ->
        fun part(name: String, body: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(body.toByteArray())
            zip.closeEntry()
        }
        part(
            "[Content_Types].xml",
            """$header<Types xmlns="$pkg/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="$main.sheet.main+xml"/>""" +
                sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="$main.worksheet+xml"/>""" } + "</Types>",
        )
        part(
            "_rels/.rels",
            """$header<Relationships xmlns="$pkg/relationships"><Relationship Id="rId1" Type="$doc/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
        )
        part(
            "xl/workbook.xml",
            """$header<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="$doc"><sheets>""" +
                sheets.mapIndexed { i, s -> """<sheet name="${s.first.xml()}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" }.joinToString("") + "</sheets></workbook>",
        )
        part(
            "xl/_rels/workbook.xml.rels",
            """$header<Relationships xmlns="$pkg/relationships">""" +
                sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="$doc/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } + "</Relationships>",
        )
        sheets.forEachIndexed { i, s -> part("xl/worksheets/sheet${i + 1}.xml", sheetXml(s.second)) }
    }
}

fun writePdfReport(out: OutputStream, data: List<VehicleData>, periodLabel: String) {
    val pdf = PdfDocument()
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
    val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD }
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
    val left = 40f
    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var y = 0f

    fun space(needed: Float) {
        if (page != null && y + needed <= 800f) return
        page?.let(pdf::finishPage)
        page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++pageNumber).create())
        y = 50f
    }

    fun line(cells: List<Pair<Float, String>>, paint: Paint) {
        space(paint.textSize + 7f)
        y += paint.textSize + 7f
        cells.forEachIndexed { i, (x, text) ->
            val room = (cells.getOrNull(i + 1)?.first ?: 555f) - x - 6f
            page!!.canvas.drawText(text, 0, paint.breakText(text, true, room, null), x, y, paint)
        }
    }

    line(listOf(left to "GarageSync report"), title)
    line(listOf(left to periodLabel), body)
    data.forEach { d ->
        space(90f)
        y += 14f
        line(listOf(left to listOf(d.vehicle.name, d.vehicle.registration).filter { it.isNotBlank() }.joinToString(", ")), heading)
        line(listOf(left to "Fuel ${money(d.fuel.sumOf { it.amount })}    Service ${money(d.service.sumOf { it.cost })}"), body)
        if (d.fuel.isNotEmpty()) {
            y += 8f
            line(listOf(left to "Date", 120f to "Odometer", 200f to "Fuel", 270f to "Amount", 350f to "Mileage", 430f to "Station"), Paint(body).apply { typeface = Typeface.DEFAULT_BOLD })
            d.fuel.forEach {
                line(
                    listOf(
                        left to fullDate(it.dateMillis), 120f to km(it.odometerKm), 200f to "${quantity(it.litres)} ${d.vehicle.fuelUnit}",
                        270f to money(it.amount), 350f to (it.mileageKmPerLitre?.let { m -> "${oneDecimal(m)} ${d.vehicle.mileageUnit}" } ?: "-"),
                        430f to it.fuelStation,
                    ),
                    body,
                )
            }
        }
        if (d.service.isNotEmpty()) {
            y += 8f
            line(listOf(left to "Date", 120f to "Odometer", 200f to "Amount", 270f to "Work done", 430f to "Workshop"), Paint(body).apply { typeface = Typeface.DEFAULT_BOLD })
            d.service.forEach {
                line(
                    listOf(left to fullDate(it.dateMillis), 120f to km(it.odometerKm), 200f to money(it.cost), 270f to it.description, 430f to it.location),
                    body,
                )
            }
        }
    }
    page?.let(pdf::finishPage)
    pdf.writeTo(out)
    pdf.close()
}
