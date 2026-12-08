package com.adanahava.weather.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.adanahava.weather.data.AdanaPresets
import com.adanahava.weather.data.remote.HttpClientProvider
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.domain.model.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString

private val Context.dataStore by preferencesDataStore(name = "adana_hava_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val SELECTED_LOCATION_ID = stringPreferencesKey("selected_location_id")
        val CUSTOM_LOCATIONS = stringPreferencesKey("custom_locations_json")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val OPENWEATHER_KEY = stringPreferencesKey("openweather_api_key")
        val ACCUWEATHER_KEY = stringPreferencesKey("accuweather_api_key")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val LANGUAGE = stringPreferencesKey("app_language")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            selectedLocationId = prefs[Keys.SELECTED_LOCATION_ID] ?: "seyhan_cukurova_barajyolu",
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: "gemini-3.5-flash-lite",
            openWeatherApiKey = prefs[Keys.OPENWEATHER_KEY] ?: "",
            accuWeatherApiKey = prefs[Keys.ACCUWEATHER_KEY] ?: "",
            tempUnit = runCatching { TempUnit.valueOf(prefs[Keys.TEMP_UNIT] ?: "CELSIUS") }
                .getOrDefault(TempUnit.CELSIUS),
            windUnit = runCatching { WindUnit.valueOf(prefs[Keys.WIND_UNIT] ?: "KMH") }
                .getOrDefault(WindUnit.KMH),
            language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: "EN") }
                .getOrDefault(AppLanguage.EN)
        )
    }

    val savedLocationsFlow: Flow<List<SavedLocation>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CUSTOM_LOCATIONS]
        val custom = if (!raw.isNullOrBlank()) {
            runCatching {
                HttpClientProvider.json.decodeFromString<List<SavedLocation>>(raw)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val merged = AdanaPresets.defaultLocations.toMutableList()
        custom.forEach { loc ->
            val idx = merged.indexOfFirst { it.id == loc.id }
            if (idx >= 0) merged[idx] = loc else merged.add(0, loc)
        }
        merged
    }

    suspend fun selectLocation(locationId: String) {
        context.dataStore.edit { it[Keys.SELECTED_LOCATION_ID] = locationId }
    }

    suspend fun upsertCustomLocation(location: SavedLocation) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.CUSTOM_LOCATIONS]
            val list = if (!raw.isNullOrBlank()) {
                runCatching {
                    HttpClientProvider.json.decodeFromString<List<SavedLocation>>(raw)
                }.getOrDefault(emptyList()).toMutableList()
            } else {
                mutableListOf()
            }
            list.removeAll { it.id == location.id }
            list.add(0, location)
            prefs[Keys.CUSTOM_LOCATIONS] = HttpClientProvider.json.encodeToString(list.take(20))
            prefs[Keys.SELECTED_LOCATION_ID] = location.id
        }
    }

    suspend fun setGeminiConfig(apiKey: String, model: String) {
        context.dataStore.edit {
            it[Keys.GEMINI_API_KEY] = apiKey.trim()
            it[Keys.GEMINI_MODEL] = model.trim().ifEmpty { "gemini-3.5-flash-lite" }
        }
    }

    suspend fun setOpenWeatherKey(apiKey: String) {
        context.dataStore.edit { it[Keys.OPENWEATHER_KEY] = apiKey.trim() }
    }

    suspend fun setAccuWeatherKey(apiKey: String) {
        context.dataStore.edit { it[Keys.ACCUWEATHER_KEY] = apiKey.trim() }
    }

    suspend fun setUnits(tempUnit: TempUnit, windUnit: WindUnit) {
        context.dataStore.edit {
            it[Keys.TEMP_UNIT] = tempUnit.name
            it[Keys.WIND_UNIT] = windUnit.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }
}
