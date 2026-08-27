package com.h34then.auracracker.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ThemeSettings(
    val colorway: AuraColorway = AuraColorway.CIRCE,
    val lowStimulation: Boolean = false,
)

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

class ThemePreferences(private val context: Context) {
    private val colorwayKey = stringPreferencesKey("colorway")
    private val lowStimulationKey = booleanPreferencesKey("low_stimulation")

    val settings: Flow<ThemeSettings> = context.themeDataStore.data.map { prefs ->
        ThemeSettings(
            colorway = AuraColorway.fromStored(prefs[colorwayKey]),
            lowStimulation = prefs[lowStimulationKey] ?: false,
        )
    }

    suspend fun setColorway(colorway: AuraColorway) {
        context.themeDataStore.edit { it[colorwayKey] = colorway.name }
    }

    suspend fun setLowStimulation(enabled: Boolean) {
        context.themeDataStore.edit { it[lowStimulationKey] = enabled }
    }
}
