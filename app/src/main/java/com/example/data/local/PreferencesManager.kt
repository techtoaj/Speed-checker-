package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SpeedUnit
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "pulsenet_prefs")

data class UserPreferences(
    val speedUnit: SpeedUnit = SpeedUnit.MBPS,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val monthlyMobileCapGb: Double = 20.0,
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MOBILE_CAP_GB = doublePreferencesKey("mobile_cap_gb")
    }

    val preferencesFlow: Flow<UserPreferences> = context.pulseDataStore.data.map { prefs ->
        val unit = runCatching {
            SpeedUnit.valueOf(prefs[Keys.SPEED_UNIT] ?: SpeedUnit.MBPS.name)
        }.getOrDefault(SpeedUnit.MBPS)
        val theme = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)
        val capGb = (prefs[Keys.MOBILE_CAP_GB] ?: 20.0).coerceIn(1.0, 500.0)
        UserPreferences(
            speedUnit = unit,
            themeMode = theme,
            monthlyMobileCapGb = capGb,
        )
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.pulseDataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pulseDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setMonthlyMobileCapGb(capGb: Double) {
        context.pulseDataStore.edit { it[Keys.MOBILE_CAP_GB] = capGb.coerceIn(1.0, 500.0) }
    }
}
