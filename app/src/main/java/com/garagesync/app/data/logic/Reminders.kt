package com.garagesync.app.data.logic

import com.garagesync.app.data.model.CustomReminder
import com.garagesync.app.data.model.PaperDocument
import com.garagesync.app.data.model.Vehicle

enum class ReminderKind { DOCUMENT, CUSTOM, SERVICE }

data class ReminderItem(
    val kind: ReminderKind,
    val id: String,
    val title: String,
    val shortTitle: String,
    val dueMillis: Long?,
    val dueKm: Double?,
    val notes: String = "",
)

/** Dated reminders soonest first, then the ones that only depend on the odometer. */
fun reminderItems(
    vehicle: Vehicle,
    documents: List<PaperDocument>,
    custom: List<CustomReminder>,
): List<ReminderItem> {
    val items = documents.filter { it.expiryMillis != null }.map { doc ->
        val title = when (doc.type) {
            "Insurance" -> "Insurance renewal"
            "PUC" -> "PUC certificate"
            "Licence" -> "Driving licence"
            else -> doc.title
        }
        ReminderItem(ReminderKind.DOCUMENT, doc.id, title, doc.type.ifBlank { doc.title }, doc.expiryMillis, null, doc.notes)
    } + custom.map {
        ReminderItem(ReminderKind.CUSTOM, it.id, it.title, it.title, it.dueAtMillis, it.dueAtKm, it.notes)
    } + listOfNotNull(
        vehicle.takeIf { it.hasNextService }?.let {
            ReminderItem(ReminderKind.SERVICE, it.id, it.serviceName, "Service", it.nextServiceDueMillis, it.nextServiceDueKm)
        },
    )
    return items.sortedWith(compareBy(nullsLast()) { it.dueMillis })
}

/** The smallest chosen offset already reached, so a day missed while the phone was off still notifies once. */
fun reachedOffset(daysLeft: Int, offsets: Set<Int>): Int? =
    if (daysLeft < 0) null else offsets.filter { daysLeft <= it }.minOrNull()
