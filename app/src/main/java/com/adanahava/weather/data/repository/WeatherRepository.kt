package com.adanahava.weather.data.repository

import com.adanahava.weather.data.remote.AviationWeatherClient
import com.adanahava.weather.data.remote.GeminiWeatherAgent
import com.adanahava.weather.data.remote.MetNorwayClient
import com.adanahava.weather.data.remote.MgmClient
import com.adanahava.weather.data.remote.OpenMeteoBundle
import com.adanahava.weather.data.remote.OpenMeteoClient
import com.adanahava.weather.data.remote.RainViewerClient
import com.adanahava.weather.domain.engine.HybridMicroclimateEngine
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ChatMessage
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.SourceStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.ZonedDateTime
import java.time.ZoneId

class WeatherRepository(
    private val mgmClient: MgmClient = MgmClient(),
    private val openMeteoClient: OpenMeteoClient = OpenMeteoClient(),
    private val metNorwayClient: MetNorwayClient = MetNorwayClient(),
    private val aviationClient: AviationWeatherClient = AviationWeatherClient(),
    private val rainViewerClient: RainViewerClient = RainViewerClient(),
    private val geminiAgent: GeminiWeatherAgent = GeminiWeatherAgent()
) {

    suspend fun loadHybridReport(location: SavedLocation): HybridMicroclimateReport = coroutineScope {
        val statuses = mutableListOf<SourceStatus>()
        val nowEpochSec = System.currentTimeMillis() / 1000L
        val istanbulNow = ZonedDateTime.now(ZoneId.of("Europe/Istanbul"))

        // Fetch MGM station catalog first (fast cached/fallback) while kicking off global NWP & radar calls in parallel
        val stationsDeferred = async {
            timed("MGM Stations") { mgmClient.fetchAdanaStations() }
        }
        val openMeteoDeferred = async {
            timed("Open-Meteo Multi-Model") {
                openMeteoClient.fetchMultiModel(location.latitude, location.longitude)
            }
        }
        val aqiDeferred = async {
            timed("Open-Meteo Air Quality") {
                openMeteoClient.fetchAirQuality(location.latitude, location.longitude)
            }
        }
        val ensembleDeferred = async {
            timed("Open-Meteo Ensemble") {
                openMeteoClient.fetchEnsemble(location.latitude, location.longitude)
            }
        }
        val metNoDeferred = async {
            timed("MET Norway (Yr.no)") {
                metNorwayClient.fetchForecast(location.latitude, location.longitude)
            }
        }
        val aviationDeferred = async {
            timed("Aviation METAR/TAF") {
                aviationClient.fetchAdanaAviation()
            }
        }
        val radarDeferred = async {
            timed("RainViewer Radar") {
                rainViewerClient.fetchRadar()
            }
        }

        val (stationsRes, stationsStatus) = stationsDeferred.await()
        statuses.add(stationsStatus)
        val stations = stationsRes.getOrElse { emptyList() }

        // Choose closest MGM station with saatlik/gunluk ids (fallback to Adana 17352 / 90101)
        val nearestMeta = stations.minByOrNull {
            HybridMicroclimateEngine.haversineKm(
                location.latitude,
                location.longitude,
                it.latitude,
                it.longitude
            )
        }
        val hourlyIstNo = nearestMeta?.saatlikIstNo ?: 17352
        val dailyIstNo = nearestMeta?.gunlukIstNo ?: 90101
        val merkezId = nearestMeta?.merkezId ?: 90101

        val obsDeferred = async {
            timed("MGM Live Stations") {
                mgmClient.fetchAllObservations(stations, location.latitude, location.longitude)
            }
        }
        val mgmHourlyDeferred = async {
            timed("MGM Hourly") { mgmClient.fetchHourlyForecast(hourlyIstNo) }
        }
        val mgmDailyDeferred = async {
            timed("MGM Daily") { mgmClient.fetchDailyForecast(dailyIstNo) }
        }
        val mgmAlertsDeferred = async {
            timed("MGM MeteoAlarm") { mgmClient.fetchAlerts(stations) }
        }
        val mgmNormalsDeferred = async {
            timed("MGM Normals") {
                mgmClient.fetchNormals(
                    merkezId = merkezId,
                    month = istanbulNow.monthValue,
                    day = istanbulNow.dayOfMonth
                )
            }
        }

        val (obsRes, obsStatus) = obsDeferred.await()
        val (mgmHourlyRes, mgmHourlyStatus) = mgmHourlyDeferred.await()
        val (mgmDailyRes, mgmDailyStatus) = mgmDailyDeferred.await()
        val (mgmAlertsRes, mgmAlertsStatus) = mgmAlertsDeferred.await()
        val (mgmNormalsRes, mgmNormalsStatus) = mgmNormalsDeferred.await()

        val (openMeteoRes, openMeteoStatus) = openMeteoDeferred.await()
        val (aqiRes, aqiStatus) = aqiDeferred.await()
        val (ensembleRes, ensembleStatus) = ensembleDeferred.await()
        val (metNoRes, metNoStatus) = metNoDeferred.await()
        val (aviationRes, aviationStatus) = aviationDeferred.await()
        val (radarRes, radarStatus) = radarDeferred.await()

        statuses.addAll(
            listOf(
                obsStatus,
                mgmHourlyStatus,
                mgmDailyStatus,
                mgmAlertsStatus,
                mgmNormalsStatus,
                openMeteoStatus,
                aqiStatus,
                ensembleStatus,
                metNoStatus,
                aviationStatus,
                radarStatus
            )
        )

        val observations = obsRes.getOrElse { emptyList() }
        val mgmHourly = mgmHourlyRes.getOrElse { emptyList() }
        val mgmDaily = mgmDailyRes.getOrElse { emptyList() }
        val alerts = mgmAlertsRes.getOrElse { emptyList() }
        val normals = mgmNormalsRes.getOrNull()

        val omBundle: OpenMeteoBundle? = openMeteoRes.getOrNull()
        val aqi = aqiRes.getOrNull()
        val ensemble = ensembleRes.getOrElse { emptyList() }
        val metSeries = metNoRes.getOrNull()
        val aviation = aviationRes.getOrElse { emptyList() }
        val radar = radarRes.getOrNull()

        val targetElevationM = when {
            location.elevationMeters > 0 && !location.isGps -> location.elevationMeters
            omBundle != null && omBundle.resolvedElevationM > 0 -> omBundle.resolvedElevationM
            else -> location.elevationMeters.coerceAtLeast(20)
        }

        val perModel = LinkedHashMap<ForecastSource, ModelHourlySeries>()
        omBundle?.perModelSeries?.forEach { (k, v) -> perModel[k] = v }
        if (metSeries != null && metSeries.points.isNotEmpty()) {
            perModel[ForecastSource.MET_NORWAY] = metSeries
        }
        if (mgmHourly.isNotEmpty()) {
            perModel[ForecastSource.MGM] = ModelHourlySeries(
                source = ForecastSource.MGM,
                modelRunInfo = "MGM İstasyon $hourlyIstNo",
                elevationM = nearestMeta?.elevationMeters,
                points = mgmHourly
            )
        }

        val baseHourly = perModel[ForecastSource.CONSENSUS]?.points
            ?: perModel.values.firstOrNull()?.points
            ?: mgmHourly

        val fallbackNowPoint = baseHourly.minByOrNull { kotlin.math.abs(it.epochSeconds - nowEpochSec) }

        val blendResult = HybridMicroclimateEngine.interpolateHybridCurrent(
            location = location,
            targetElevationM = targetElevationM,
            observations = observations,
            fallbackHourlyPoint = fallbackNowPoint,
            nowEpochSec = nowEpochSec
        )

        val consensusResult = HybridMicroclimateEngine.buildConsensusForecast(
            blendedCurrent = blendResult.blendedCurrent,
            perModelSeries = perModel,
            mgmHourly = mgmHourly,
            mgmDaily = mgmDaily,
            baseDaily = omBundle?.dailyForecasts.orEmpty(),
            airQuality = aqi,
            location = location,
            targetElevationM = targetElevationM,
            nowEpochSec = nowEpochSec
        )

        // Put calibrated consensus into perModel map too for chart convenience
        if (consensusResult.consensusHourly.isNotEmpty()) {
            perModel[ForecastSource.CONSENSUS] = ModelHourlySeries(
                source = ForecastSource.CONSENSUS,
                modelRunInfo = "Bias-Calibrated Multi-Model",
                elevationM = targetElevationM,
                points = consensusResult.consensusHourly
            )
        }

        HybridMicroclimateReport(
            location = location,
            resolvedElevationM = targetElevationM,
            blendedCurrent = blendResult.blendedCurrent,
            nearestStations = blendResult.weightedStations,
            allAdanaStations = observations,
            consensusHourly = consensusResult.consensusHourly,
            perModelHourly = perModel,
            dailyForecasts = consensusResult.dailyForecasts,
            ensembleBand = ensemble,
            airQuality = aqi,
            aviationReports = aviation,
            alerts = alerts,
            normals = normals,
            radarInfo = radar,
            mgmBiasCorrectionC = consensusResult.mgmBiasCorrectionC,
            modelAgreementScore = consensusResult.modelAgreementScore,
            advisories = consensusResult.advisories,
            sourceStatuses = statuses,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun searchLocations(query: String): List<SavedLocation> {
        return openMeteoClient.searchLocations(query)
    }

    suspend fun askAiAgent(
        apiKey: String,
        model: String,
        question: String,
        history: List<ChatMessage>,
        report: HybridMicroclimateReport?,
        language: AppLanguage
    ): Result<String> {
        return geminiAgent.askWeatherAgent(
            apiKey = apiKey,
            model = model,
            userQuestion = question,
            history = history,
            report = report,
            language = language
        )
    }

    fun suggestedPrompts(language: AppLanguage): List<String> = geminiAgent.suggestedPrompts(language)

    private suspend fun <T> timed(
        name: String,
        block: suspend () -> T
    ): Pair<Result<T>, SourceStatus> {
        val start = System.currentTimeMillis()
        val res = runCatching { block() }
        val elapsed = System.currentTimeMillis() - start
        val status = if (res.isSuccess) {
            val v = res.getOrNull()
            val detail = when (v) {
                is Collection<*> -> "${v.size} items"
                null -> "No data"
                else -> "OK"
            }
            SourceStatus(name = name, ok = v != null, detail = detail, latencyMs = elapsed)
        } else {
            SourceStatus(
                name = name,
                ok = false,
                detail = res.exceptionOrNull()?.message?.take(80) ?: "Failed",
                latencyMs = elapsed
            )
        }
        return res to status
    }
}
