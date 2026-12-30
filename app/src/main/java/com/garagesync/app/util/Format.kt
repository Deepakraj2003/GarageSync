package com.garagesync.app.util

import com.google.firebase.auth.FirebaseUser
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.garagesync.app.data.logic.toLocalDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/** Snapshot state, so every amount on screen redraws when the currency changes. */
object Money {
    var symbol by mutableStateOf("\u20B9")
}

private fun grouped(value: Long): String {
    val digits = kotlin.math.abs(value).toString()
    val sign = if (value < 0) "-" else ""
    if (Money.symbol != "\u20B9" || digits.length <= 3) return sign + "%,d".format(Locale.US, kotlin.math.abs(value))
    val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "$sign$head,${digits.takeLast(3)}"
}

fun money(value: Double): String = Money.symbol + grouped(value.roundToLong())

fun moneyExact(value: Double): String = Money.symbol + "%.2f".format(Locale.US, value).removeSuffix(".00")

fun number(value: Double): String = "%,d".format(Locale.US, value.roundToLong())

fun km(value: Double): String = "${number(value)} km"

fun oneDecimal(value: Double): String = "%.1f".format(Locale.US, value)

fun quantity(value: Double): String = "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')

fun parseNumber(text: String): Double? = text.replace(",", "").trim().toDoubleOrNull()?.takeIf { it.isFinite() }

private fun pattern(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
private val full = pattern("d MMM yyyy")
private val short = pattern("d MMM")
private val long = pattern("EEEE, d MMM yyyy")
private val monthShort = pattern("MMM")
private val monthLong = pattern("MMMM")

fun fullDate(millis: Long): String = millis.toLocalDate().format(full)
fun shortDate(date: LocalDate): String = date.format(short)
fun shortDate(millis: Long): String = shortDate(millis.toLocalDate())
fun longDate(millis: Long): String = millis.toLocalDate().format(long)
fun YearMonth.shortName(): String = format(monthShort)
fun YearMonth.longName(): String = format(monthLong)

fun LocalDate.toMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun joinWords(words: List<String>): String =
    if (words.size < 2) words.joinToString() else words.dropLast(1).joinToString(", ") + " and " + words.last()

/** Turns what someone types into the international form Firebase needs, or null if it can't be a number. */
fun normalizePhone(text: String): String? {
    val compact = text.filter { it.isDigit() || it == '+' }
    val full = if (compact.startsWith("+")) compact else "+91" + compact.removePrefix("0")
    val valid = if (full.startsWith("+91")) Regex("\\+91[6-9]\\d{9}") else Regex("\\+[1-9]\\d{7,14}")
    return full.takeIf { valid.matches(it) }
}

fun FirebaseUser?.contact(): String = this?.email?.ifBlank { null } ?: this?.phoneNumber.orEmpty()
