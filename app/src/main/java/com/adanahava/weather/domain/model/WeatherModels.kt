package com.adanahava.weather.domain.model

import kotlinx.serialization.Serializable

enum class WeatherCode {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    HAZE,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    SLEET,
    SNOW,
    HAIL,
    THUNDERSTORM,
    WINDY
}

enum class ForecastSource(val displayName: String, val shortLabel: String) {
    CONSENSUS("Hybrid Consensus", "Consensus"),
    MGM("MGM Türkiye", "MGM"),
    ECMWF_IFS("ECMWF IFS 9km", "ECMWF"),
    DWD_ICON("DWD ICON 7km", "ICON"),
    NOAA_GFS("NOAA GFS", "GFS"),
    MET_NORWAY("MET Norway (Yr)", "Yr.no"),
    METEO_FRANCE("Météo-France ARPEGE", "ARPEGE")
}

enum class AlertSeverity {
    MODERATE,
    SEVERE,
    EXTREME
}

enum class TempUnit { CELSIUS, FAHRENHEIT }
enum class WindUnit { KMH, MS, KNOTS }
enum class AppLanguage { EN, TR }

@Serializable
data class SavedLocation(
    val id: String,
    val name: String,
    val district: String,
    val neighborhood: String = "",
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int,
    val isGps: Boolean = false,
    val isHybridZone: Boolean = false,
    val note: String = ""
)

@Serializable
data class MgmStationMeta(
    val merkezId: Int,
    val sondurumIstNo: Int?,
    val saatlikIstNo: Int?,
    val gunlukIstNo: Int?,
    val districtName: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int
)

data class MgmStationObservation(
    val merkezId: Int,
    val stationNo: Int,
    val districtName: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int,
    val observedAtIso: String,
    val tempC: Double?,
    val feelsLikeC: Double?,
    val humidityPct: Double?,
    val dewPointC: Double?,
    val windSpeedKmh: Double?,
    val windDirDeg: Double?,
    val pressureActualHpa: Double?,
    val pressureMslHpa: Double?,
    val visibilityM: Double?,
    val cloudCoverOctas: Int?,
    val precipNowMm: Double?,
    val precip10mMm: Double?,
    val precip1hMm: Double?,
    val precip6hMm: Double?,
    val precip12hMm: Double?,
    val precip24hMm: Double?,
    val hadiseCode: String?,
    val weatherCode: WeatherCode,
    val conditionTextEn: String,
    val conditionTextTr: String,
    val rawMetar: String?,
    val distanceKm: Double = 0.0,
    val weight: Double = 0.0
)

data class HybridCurrentCondition(
    val tempC: Double,
    val feelsLikeC: Double,
    val dewPointC: Double,
    val humidityPct: Double,
    val windSpeedKmh: Double,
    val windGustsKmh: Double?,
    val windDirDeg: Double,
    val pressureMslHpa: Double?,
    val pressureActualHpa: Double?,
    val visibilityM: Double?,
    val cloudCoverPct: Int?,
    val precipNowMm: Double,
    val precip1hMm: Double,
    val precip24hMm: Double,
    val uvIndex: Double?,
    val vpdKpa: Double?,
    val weatherCode: WeatherCode,
    val conditionTextEn: String,
    val conditionTextTr: String,
    val observedAtIso: String,
    val elevationUsedM: Int,
    val lapseRateAppliedCPer100m: Double,
    val inversionDetected: Boolean,
    val stationSpreadC: Double,
    val stationWeightsSummary: String
)

data class HourlyPoint(
    val epochSeconds: Long,
    val isoTime: String,
    val tempC: Double?,
    val apparentTempC: Double? = null,
    val dewPointC: Double? = null,
    val humidityPct: Double? = null,
    val precipMm: Double? = null,
    val rainMm: Double? = null,
    val showersMm: Double? = null,
    val precipProbPct: Double? = null,
    val windSpeedKmh: Double? = null,
    val windGustsKmh: Double? = null,
    val windDirDeg: Double? = null,
    val wind80mKmh: Double? = null,
    val wind120mKmh: Double? = null,
    val pressureMslHpa: Double? = null,
    val surfacePressureHpa: Double? = null,
    val cloudCoverPct: Double? = null,
    val cloudLowPct: Double? = null,
    val cloudMidPct: Double? = null,
    val cloudHighPct: Double? = null,
    val visibilityM: Double? = null,
    val uvIndex: Double? = null,
    val uvClearSky: Double? = null,
    val shortwaveRadWm2: Double? = null,
    val directRadWm2: Double? = null,
    val diffuseRadWm2: Double? = null,
    val sunshineSec: Double? = null,
    val capeJkg: Double? = null,
    val liftedIndex: Double? = null,
    val cinJkg: Double? = null,
    val freezingLevelM: Double? = null,
    val vpdKpa: Double? = null,
    val et0Mm: Double? = null,
    val soilTemp0cm: Double? = null,
    val soilTemp6cm: Double? = null,
    val soilMoisture0to1: Double? = null,
    val weatherCode: WeatherCode = WeatherCode.PARTLY_CLOUDY,
    val isDay: Boolean = true
)

data class ModelHourlySeries(
    val source: ForecastSource,
    val modelRunInfo: String,
    val elevationM: Int?,
    val points: List<HourlyPoint>
)

data class DailyForecast(
    val dateIso: String,
    val weatherCode: WeatherCode,
    val conditionTextEn: String,
    val conditionTextTr: String,
    val tempMaxC: Double,
    val tempMinC: Double,
    val apparentMaxC: Double?,
    val apparentMinC: Double?,
    val precipSumMm: Double,
    val precipHours: Double?,
    val precipProbMaxPct: Int?,
    val windMaxKmh: Double?,
    val windGustsMaxKmh: Double?,
    val windDirDeg: Double?,
    val uvMax: Double?,
    val sunriseIso: String?,
    val sunsetIso: String?,
    val daylightSeconds: Double?,
    val et0SumMm: Double?,
    val shortwaveRadSumMj: Double?,
    val mgmMinC: Double? = null,
    val mgmMaxC: Double? = null,
    val modelAgreementPct: Int = 85
)

data class EnsemblePoint(
    val epochSeconds: Long,
    val tempP10: Double,
    val tempP50: Double,
    val tempP90: Double,
    val precipP10: Double,
    val precipP50: Double,
    val precipP90: Double
)

data class HourlyAirPoint(
    val epochSeconds: Long,
    val europeanAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val dustUgM3: Double?,
    val ozone: Double?,
    val uvIndex: Double?
)

data class AirQualitySnapshot(
    val observedAtIso: String,
    val europeanAqi: Int?,
    val usAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val dustUgM3: Double?,
    val ozone: Double?,
    val no2: Double?,
    val so2: Double?,
    val co: Double?,
    val nh3: Double?,
    val uvIndex: Double?,
    val olivePollen: Double?,
    val grassPollen: Double?,
    val birchPollen: Double?,
    val mugwortPollen: Double?,
    val ragweedPollen: Double?,
    val alderPollen: Double?,
    val hourlyPoints: List<HourlyAirPoint> = emptyList()
)

data class AviationReport(
    val icao: String,
    val stationName: String,
    val rawMetar: String,
    val rawTaf: String?,
    val observedIso: String,
    val tempC: Double?,
    val dewPointC: Double?,
    val windDirDeg: Int?,
    val windSpeedKt: Int?,
    val windGustKt: Int?,
    val visibilityStr: String?,
    val altimeterHpa: Double?,
    val flightCategory: String?,
    val cloudsSummary: String?
)

data class WeatherAlert(
    val id: String,
    val title: String,
    val description: String,
    val severity: AlertSeverity,
    val startIso: String?,
    val endIso: String?,
    val source: String,
    val colorHex: Long,
    val affectedDistricts: List<String> = emptyList()
)

data class ClimateNormals(
    val month: Int,
    val day: Int,
    val meanMaxC: Double?,
    val meanMinC: Double?,
    val meanC: Double?,
    val recordMaxC: Double?,
    val recordMinC: Double?
)

data class RadarFrame(
    val timeEpochSec: Long,
    val path: String
)

data class RadarInfo(
    val host: String,
    val pastFrames: List<RadarFrame>,
    val nowcastFrames: List<RadarFrame>
)

data class SourceStatus(
    val name: String,
    val ok: Boolean,
    val detail: String,
    val latencyMs: Long
)

data class MicroclimateAdvisory(
    val titleEn: String,
    val titleTr: String,
    val bodyEn: String,
    val bodyTr: String,
    val level: AdvisoryLevel
)

enum class AdvisoryLevel { INFO, CAUTION, WARNING }

data class HybridMicroclimateReport(
    val location: SavedLocation,
    val resolvedElevationM: Int,
    val blendedCurrent: HybridCurrentCondition,
    val nearestStations: List<MgmStationObservation>,
    val allAdanaStations: List<MgmStationObservation>,
    val consensusHourly: List<HourlyPoint>,
    val perModelHourly: Map<ForecastSource, ModelHourlySeries>,
    val dailyForecasts: List<DailyForecast>,
    val ensembleBand: List<EnsemblePoint>,
    val airQuality: AirQualitySnapshot?,
    val aviationReports: List<AviationReport>,
    val alerts: List<WeatherAlert>,
    val normals: ClimateNormals?,
    val radarInfo: RadarInfo?,
    val mgmBiasCorrectionC: Double,
    val modelAgreementScore: Int,
    val advisories: List<MicroclimateAdvisory>,
    val sourceStatuses: List<SourceStatus>,
    val fetchedAtEpochMs: Long
)

enum class ChatRole { USER, ASSISTANT }

data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val modelUsed: String? = null,
    val isError: Boolean = false
)

data class UserSettings(
    val selectedLocationId: String = "seyhan_cukurova_barajyolu",
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val openWeatherApiKey: String = "",
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val language: AppLanguage = AppLanguage.EN
)
