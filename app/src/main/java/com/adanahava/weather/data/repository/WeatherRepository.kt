package com.adanahava.weather.data.repository

import com.adanahava.weather.data.remote.AccuWeatherClient
import com.adanahava.weather.data.remote.AviationWeatherClient
import com.adanahava.weather.data.remote.GeminiWeatherAgent
import com.adanahava.weather.data.remote.MetNorwayClient
import com.adanahava.weather.data.remote.MgmClient
import com.adanahava.weather.data.remote.OpenMeteoBundle
import com.adanahava.weather.data.remote.OpenMeteoClient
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
import java.time.ZoneId
import java.time.ZonedDateTime

class WeatherRepository(
    private val mgmClient: MgmClient = MgmClient(),
    private val openMeteoClient: OpenMeteoClient = OpenMeteoClient(),
    private val metNorwayClient: MetNorwayClient = MetNorwayClient(),
    private val aviationClient: AviationWeatherClient = AviationWeatherClient(),
    private val accuWeatherClient: AccuWeatherClient = AccuWeatherClient(),
    private val geminiAgent: GeminiWeatherAgent = GeminiWeatherAgent()
) {

    suspend fun loadHybridReport(
        location: SavedLocation,
        accuWeatherApiKey: String = ""
    ): HybridMicroclimateReport = coroutineScope {
        val statuses = mutableListOf<SourceStatus>()
        val nowEpochSec = System.currentTimeMillis() / 1000L
        val istanbulNow = ZonedDateTime.now(ZoneId.of("Europe/Istanbul"))

        val stationsDeferred = async {
            timed("MGM Stations") { mgmClient.fetchAdanaStations() }
        }
        val openMeteoDeferred = async {
            timed("Open-Meteo Multi-Model") {
                openMeteoClient.fetchMultiModel(location.latitude, location.longitude, location.elevationMeters)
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
                metNorwayClient.fetchForecast(location.latitude, location.longitude, location.elevationMeters)
            }
        }
        val aviationDeferred = async {
            timed("Aviation METAR/TAF") {
                aviationClient.fetchAdanaAviation()
            }
        }
        val accuDeferred = async {
            timed("AccuWeather") {
                accuWeatherClient.fetchAccuWeather(location.latitude, location.longitude, accuWeatherApiKey)
            }
        }

        val (stationsRes, stationsStatus) = stationsDeferred.await()
        statuses.add(stationsStatus)
        val stations = stationsRes.getOrElse { emptyList() }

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
        val mgmNormalsDeferred = async {
            timed("MGM Normals") {
                mgmClient.fetchNormals(
                    merkezId = dailyIstNo,
                    month = istanbulNow.monthValue,
                    day = istanbulNow.dayOfMonth
                )
            }
        }

        val (obsRes, obsStatus) = obsDeferred.await()
        val (mgmHourlyRes, mgmHourlyStatus) = mgmHourlyDeferred.await()
        val (mgmDailyRes, mgmDailyStatus) = mgmDailyDeferred.await()
        val (mgmNormalsRes, mgmNormalsStatus) = mgmNormalsDeferred.await()

        val (openMeteoRes, openMeteoStatus) = openMeteoDeferred.await()
        val (aqiRes, aqiStatus) = aqiDeferred.await()
        val (ensembleRes, ensembleStatus) = ensembleDeferred.await()
        val (metNoRes, metNoStatus) = metNoDeferred.await()
        val (aviationRes, aviationStatus) = aviationDeferred.await()
        val (accuRes, accuStatus) = accuDeferred.await()

        statuses.addAll(
            listOf(
                obsStatus,
                mgmHourlyStatus,
                mgmDailyStatus,
                mgmNormalsStatus,
                openMeteoStatus,
                aqiStatus,
                ensembleStatus,
                metNoStatus,
                aviationStatus,
                accuStatus
            )
        )

        val observations = obsRes.getOrElse { emptyList() }
        val mgmHourly = mgmHourlyRes.getOrElse { emptyList() }
        val mgmDaily = mgmDailyRes.getOrElse { emptyList() }
        val normals = mgmNormalsRes.getOrNull()

        val omBundle: OpenMeteoBundle? = openMeteoRes.getOrNull()
        val aqi = aqiRes.getOrNull()
        val ensemble = ensembleRes.getOrElse { emptyList() }
        val metSeries = metNoRes.getOrNull()
        val aviation = aviationRes.getOrElse { emptyList() }
        val accuBundle = accuRes.getOrNull()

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
        if (accuBundle != null) {
            perModel[ForecastSource.ACCUWEATHER] = accuBundle.hourlySeries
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
            aviationReports = aviation,
            fallbackHourlyPoint = fallbackNowPoint,
            nowEpochSec = nowEpochSec
        )

        val consensusResult = HybridMicroclimateEngine.buildConsensusForecast(
            blendedCurrent = blendResult.blendedCurrent,
            perModelSeries = perModel,
            mgmHourly = mgmHourly,
            mgmDaily = mgmDaily,
            baseDaily = omBundle?.dailyForecasts.orEmpty(),
            accuDaily = accuBundle?.dailyForecasts.orEmpty(),
            airQuality = aqi,
            location = location,
            targetElevationM = targetElevationM,
            nowEpochSec = nowEpochSec
        )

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
            normals = normals,
            mgmBiasCorrectionC = consensusResult.mgmBiasCorrectionC,
            modelAgreementScore = consensusResult.modelAgreementScore,
            advisories = consensusResult.advisories,
            sourceStatuses = statuses,
            fetchedAtEpochMs = System.currentTimeMillis(),
            modelSkillScores = consensusResult.modelSkillScores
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
            SourceStatus(name = name, ok = v != null && (v !is Collection<*> || v.isNotEmpty()), detail = detail, latencyMs = elapsed)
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
