package com.garagesync.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Prefs(
    val darkTheme: Boolean = false,
    val remindersOn: Boolean = true,
    val lockVault: Boolean = true,
    val reminderDays: Set<Int> = setOf(30, 7, 1),
    val currency: String = "\u20B9",
    val selectedVehicleId: String? = null,
)

class Settings(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _prefs = MutableStateFlow(load())
    val prefs: StateFlow<Prefs> = _prefs.asStateFlow()

    private fun load(): Prefs {
        val default = Prefs()
        return Prefs(
            darkTheme = store.getBoolean("darkTheme", default.darkTheme),
            remindersOn = store.getBoolean("remindersOn", default.remindersOn),
            lockVault = store.getBoolean("lockVault", default.lockVault),
            reminderDays = store.getStringSet("reminderDays", null)?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: default.reminderDays,
            currency = store.getString("currency", null) ?: default.currency,
            selectedVehicleId = store.getString("selectedVehicleId", null),
        )
    }

    fun update(change: (Prefs) -> Prefs) {
        val new = change(_prefs.value)
        store.edit {
            putBoolean("darkTheme", new.darkTheme)
            putBoolean("remindersOn", new.remindersOn)
            putBoolean("lockVault", new.lockVault)
            putStringSet("reminderDays", new.reminderDays.map { it.toString() }.toSet())
            putString("currency", new.currency)
            putString("selectedVehicleId", new.selectedVehicleId)
        }
        _prefs.value = new
    }

    /** Returns true only the first time [key] is seen. */
    fun markNotified(key: String): Boolean {
        val seen = store.getStringSet("notified", emptySet()).orEmpty()
        if (key in seen) return false
        store.edit { putStringSet("notified", seen + key) }
        return true
    }
}
