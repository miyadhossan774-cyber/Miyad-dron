package com.example.data

import android.content.Context
import android.content.SharedPreferences

data class SavedFlightPrefs(
    val endpoint: String,
    val pitchTrim: Int,
    val rollTrim: Int,
    val lastWifiSsid: String,
)

class FlightPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SavedFlightPrefs {
        val endpoint = prefs.getString(KEY_ENDPOINT, FlightUiState.DEFAULT_ENDPOINT)
            ?.takeIf { it.isNotBlank() }
            ?: FlightUiState.DEFAULT_ENDPOINT
        val pitchTrim = prefs.getInt(KEY_PITCH_TRIM, 0)
            .coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM)
        val rollTrim = prefs.getInt(KEY_ROLL_TRIM, 0)
            .coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM)
        val lastSsid = prefs.getString(KEY_LAST_WIFI_SSID, "").orEmpty()
        return SavedFlightPrefs(endpoint, pitchTrim, rollTrim, lastSsid)
    }

    fun saveEndpoint(endpoint: String) {
        prefs.edit().putString(KEY_ENDPOINT, endpoint.trim()).apply()
    }

    fun saveLastWifiSsid(ssid: String) {
        prefs.edit().putString(KEY_LAST_WIFI_SSID, ssid.trim()).apply()
    }

    fun saveTrims(pitchTrim: Int, rollTrim: Int) {
        prefs.edit()
            .putInt(KEY_PITCH_TRIM, pitchTrim.coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM))
            .putInt(KEY_ROLL_TRIM, rollTrim.coerceIn(FlightUiState.MIN_TRIM, FlightUiState.MAX_TRIM))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "aerolink_flight_prefs"
        const val KEY_ENDPOINT = "esp32_endpoint"
        const val KEY_PITCH_TRIM = "pitch_trim"
        const val KEY_ROLL_TRIM = "roll_trim"
        const val KEY_LAST_WIFI_SSID = "last_wifi_ssid"
    }
}
