package com.adanahava.weather.ui

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.LocationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.adanahava.weather.data.AdanaPresets
import com.adanahava.weather.data.preferences.UserPreferences
import com.adanahava.weather.data.repository.WeatherRepository
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ChatMessage
import com.adanahava.weather.domain.model.ChatRole
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.domain.model.WindUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

data class WeatherUiState(
    val settings: UserSettings = UserSettings(),
    val savedLocations: List<SavedLocation> = AdanaPresets.defaultLocations,
    val activeLocation: SavedLocation = AdanaPresets.defaultLocations.first(),
    val report: HybridMicroclimateReport? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchResults: List<SavedLocation> = emptyList(),
    val isSearchingLocations: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiThinking: Boolean = false
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = UserPreferences(application)
    private val repository = WeatherRepository()

    private val _report = MutableStateFlow<HybridMicroclimateReport?>(null)
    private val _isLoading = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _searchResults = MutableStateFlow<List<SavedLocation>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _isAiThinking = MutableStateFlow(false)

    private var refreshJob: Job? = null
    private var searchJob: Job? = null

    val uiState: StateFlow<WeatherUiState> = combine(
        prefs.settingsFlow,
        prefs.savedLocationsFlow,
        _report,
        _isLoading,
        _errorMessage
    ) { settings, locations, report, loading, error ->
        val active = locations.firstOrNull { it.id == settings.selectedLocationId }
            ?: locations.first()
        WeatherUiState(
            settings = settings,
            savedLocations = locations,
            activeLocation = active,
            report = report,
            isLoading = loading,
            errorMessage = error
        )
    }.combine(_searchResults) { state, searchRes ->
        state.copy(searchResults = searchRes)
    }.combine(_isSearching) { state, searching ->
        state.copy(isSearchingLocations = searching)
    }.combine(_chatMessages) { state, msgs ->
        state.copy(chatMessages = msgs)
    }.combine(_isAiThinking) { state, thinking ->
        state.copy(isAiThinking = thinking)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeatherUiState()
    )

    init {
        viewModelScope.launch {
            combine(prefs.settingsFlow, prefs.savedLocationsFlow) { settings, locs ->
                locs.firstOrNull { it.id == settings.selectedLocationId } ?: locs.first()
            }.distinctUntilChanged { a, b ->
                a.id == b.id && a.latitude == b.latitude && a.longitude == b.longitude
            }.collect { loc ->
                refreshWeather(loc)
            }
        }
    }

    fun refreshWeather(location: SavedLocation = uiState.value.activeLocation) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            runCatching {
                repository.loadHybridReport(location, uiState.value.settings.accuWeatherApiKey)
            }.onSuccess { report ->
                _report.value = report
                _isLoading.value = false
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to load weather feeds"
                _isLoading.value = false
            }
        }
    }

    fun selectLocation(location: SavedLocation) {
        viewModelScope.launch {
            val existing = uiState.value.savedLocations.any { it.id == location.id }
            if (existing) {
                prefs.selectLocation(location.id)
            } else {
                prefs.upsertCustomLocation(location)
            }
        }
    }

    fun selectCustomPin(latitude: Double, longitude: Double, label: String) {
        val id = "pin_${(latitude * 1000).roundToInt()}_${(longitude * 1000).roundToInt()}"
        val loc = SavedLocation(
            id = id,
            name = label,
            district = "Adana Custom Pin",
            neighborhood = "${String.format("%.4f", latitude)}, ${String.format("%.4f", longitude)}",
            latitude = latitude,
            longitude = longitude,
            elevationMeters = 0, // resolved via Open-Meteo DEM
            isGps = true,
            isHybridZone = true
        )
        selectLocation(loc)
    }

    @SuppressLint("MissingPermission")
    fun useDeviceGpsLocation(): Boolean {
        val ctx = getApplication<Application>()
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: android.location.Location? = null
        for (p in providers) {
            val candidate = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (candidate != null && (best == null || candidate.time > best.time)) {
                best = candidate
            }
        }
        val loc = best ?: return false
        val alt = if (loc.hasAltitude() && loc.altitude > 0) loc.altitude.roundToInt() else 0
        selectLocation(
            SavedLocation(
                id = "gps_current",
                name = "Current GPS Location",
                district = "GPS",
                neighborhood = "${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)}",
                latitude = loc.latitude,
                longitude = loc.longitude,
                elevationMeters = alt,
                isGps = true,
                isHybridZone = true
            )
        )
        return true
    }

    fun searchLocations(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            _isSearching.value = true
            _searchResults.value = runCatching { repository.searchLocations(query.trim()) }
                .getOrDefault(emptyList())
            _isSearching.value = false
        }
    }

    fun saveGeminiConfig(apiKey: String, model: String) {
        viewModelScope.launch { prefs.setGeminiConfig(apiKey, model) }
    }

    fun setAccuWeatherKey(apiKey: String) {
        viewModelScope.launch {
            prefs.setAccuWeatherKey(apiKey)
            refreshWeather()
        }
    }

    fun setUnits(tempUnit: TempUnit, windUnit: WindUnit) {
        viewModelScope.launch { prefs.setUnits(tempUnit, windUnit) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(language) }
    }

    fun suggestedPrompts(): List<String> = repository.suggestedPrompts(uiState.value.settings.language)

    fun sendAiMessage(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _isAiThinking.value) return

        val settings = uiState.value.settings
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = ChatRole.USER,
            text = trimmed
        )
        val historyBefore = _chatMessages.value
        _chatMessages.value = historyBefore + userMsg
        _isAiThinking.value = true

        viewModelScope.launch {
            val result = repository.askAiAgent(
                apiKey = settings.geminiApiKey,
                model = settings.geminiModel,
                question = trimmed,
                history = historyBefore,
                report = _report.value,
                language = settings.language
            )
            _isAiThinking.value = false
            val replyMsg = result.fold(
                onSuccess = { answer ->
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = ChatRole.ASSISTANT,
                        text = answer,
                        modelUsed = settings.geminiModel
                    )
                },
                onFailure = { err ->
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = ChatRole.ASSISTANT,
                        text = err.message ?: "Gemini API error",
                        modelUsed = settings.geminiModel,
                        isError = true
                    )
                }
            )
            _chatMessages.value = _chatMessages.value + replyMsg
        }
    }

    fun clearChat() {
        _chatMessages.value = emptyList()
    }
}
