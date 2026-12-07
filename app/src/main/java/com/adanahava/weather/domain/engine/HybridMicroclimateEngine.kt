package com.adanahava.weather.domain.engine

import com.adanahava.weather.domain.model.AdvisoryLevel
import com.adanahava.weather.domain.model.AirQualitySnapshot
import com.adanahava.weather.domain.model.DailyForecast
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.HybridCurrentCondition
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.MicroclimateAdvisory
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.WeatherCode
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class HybridBlendResult(
    val blendedCurrent: HybridCurrentCondition,
    val weightedStations: List<MgmStationObservation>,
    val stationWeightsSummary: String
)

data class ConsensusResult(
    val consensusHourly: List<HourlyPoint>,
    val dailyForecasts: List<DailyForecast>,
    val mgmBiasCorrectionC: Double,
    val modelAgreementScore: Int,
    val advisories: List<MicroclimateAdvisory>
)

object HybridMicroclimateEngine {

    private const val EARTH_RADIUS_KM = 6371.0
    private const val MAGNUS_A = 17.625
    private const val MAGNUS_B = 243.04
    private const val MAX_STATION_RADIUS_KM = 45.0
    private const val MAX_TIME_ALIGN_SEC = 5400L // 90 minutes

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_KM * c
    }

    fun computeMagnusDewPoint(tempC: Double, humidityPct: Double): Double {
        val rh = humidityPct.coerceIn(1.0, 100.0)
        val gamma = ln(rh / 100.0) + (MAGNUS_A * tempC) / (MAGNUS_B + tempC)
        return (MAGNUS_B * gamma) / (MAGNUS_A - gamma)
    }

    fun computeRhFromTempAndDewPoint(tempC: Double, dewPointC: Double): Double {
        val rh = 100.0 * exp(
            (MAGNUS_A * dewPointC) / (MAGNUS_B + dewPointC) -
                (MAGNUS_A * tempC) / (MAGNUS_B + tempC)
        )
        return rh.coerceIn(5.0, 100.0)
    }

    fun computeSteadmanApparentTemp(tempC: Double, humidityPct: Double, windKmh: Double): Double {
        val rh = humidityPct.coerceIn(1.0, 100.0)
        val vaporPressureHpa = (rh / 100.0) * 6.105 * exp((17.27 * tempC) / (237.7 + tempC))
        val windMs = (windKmh.coerceAtLeast(0.0)) / 3.6
        return tempC + 0.33 * vaporPressureHpa - 0.70 * windMs - 4.00
    }

    fun interpolateHybridCurrent(
        location: SavedLocation,
        targetElevationM: Int,
        observations: List<MgmStationObservation>,
        fallbackHourlyPoint: HourlyPoint?,
        nowEpochSec: Long
    ): HybridBlendResult {
        if (observations.isEmpty()) {
            val fbTemp = fallbackHourlyPoint?.tempC ?: 22.0
            val fbRh = (fallbackHourlyPoint?.humidityPct ?: 55.0).coerceIn(5.0, 100.0)
            val fbDew = fallbackHourlyPoint?.dewPointC ?: computeMagnusDewPoint(fbTemp, fbRh)
            val fbWind = fallbackHourlyPoint?.windSpeedKmh ?: 8.0
            val fbDir = fallbackHourlyPoint?.windDirDeg ?: 180.0
            val fbFeels = fallbackHourlyPoint?.apparentTempC
                ?: computeSteadmanApparentTemp(fbTemp, fbRh, fbWind)
            val fbIso = fallbackHourlyPoint?.isoTime
                ?: DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochSecond(nowEpochSec))
            val fallbackCondition = HybridCurrentCondition(
                tempC = fbTemp,
                feelsLikeC = fbFeels,
                dewPointC = fbDew,
                humidityPct = fbRh,
                windSpeedKmh = fbWind,
                windGustsKmh = fallbackHourlyPoint?.windGustsKmh,
                windDirDeg = fbDir,
                pressureMslHpa = fallbackHourlyPoint?.pressureMslHpa,
                pressureActualHpa = fallbackHourlyPoint?.surfacePressureHpa,
                visibilityM = fallbackHourlyPoint?.visibilityM,
                cloudCoverPct = fallbackHourlyPoint?.cloudCoverPct?.roundToInt(),
                precipNowMm = fallbackHourlyPoint?.precipMm ?: 0.0,
                precip1hMm = fallbackHourlyPoint?.precipMm ?: 0.0,
                precip24hMm = 0.0,
                uvIndex = fallbackHourlyPoint?.uvIndex,
                vpdKpa = fallbackHourlyPoint?.vpdKpa,
                weatherCode = fallbackHourlyPoint?.weatherCode ?: WeatherCode.PARTLY_CLOUDY,
                conditionTextEn = "Model Fallback",
                conditionTextTr = "Model Verisi",
                observedAtIso = fbIso,
                elevationUsedM = targetElevationM,
                lapseRateAppliedCPer100m = 0.65,
                inversionDetected = false,
                stationSpreadC = 0.0,
                stationWeightsSummary = "Model Fallback"
            )
            return HybridBlendResult(
                blendedCurrent = fallbackCondition,
                weightedStations = emptyList(),
                stationWeightsSummary = "Model Fallback"
            )
        }

        val withDistances = observations.map { obs ->
            val d = haversineKm(location.latitude, location.longitude, obs.latitude, obs.longitude)
            obs.copy(distanceKm = d)
        }.sortedBy { it.distanceKm }

        val nearby = withDistances.filter { it.distanceKm <= MAX_STATION_RADIUS_KM }
            .ifEmpty { withDistances.take(4) }

        val rawWeights = nearby.map { obs ->
            val dSq = obs.distanceKm * obs.distanceKm
            val elevDiff = (obs.elevationMeters - targetElevationM).toDouble()
            1.0 / (dSq + 2.5 + 0.0002 * elevDiff * elevDiff)
        }
        val weightSum = rawWeights.sum().takeIf { it > 0.0 } ?: 1.0

        val weightedStations = nearby.mapIndexed { idx, obs ->
            obs.copy(weight = rawWeights[idx] / weightSum)
        }.sortedByDescending { it.weight }

        val meanWindKmh = weightedAverage(weightedStations) { it.windSpeedKmh }
            ?: fallbackHourlyPoint?.windSpeedKmh
            ?: 8.0

        val meanRhApprox = weightedAverage(weightedStations) { it.humidityPct }
            ?: fallbackHourlyPoint?.humidityPct
            ?: 55.0

        // Detect nighttime / calm thermal inversion
        val seyhanObs = weightedStations.firstOrNull {
            it.districtName.contains("Seyhan", ignoreCase = true) && it.tempC != null
        }
        val cukurovaObs = weightedStations.firstOrNull {
            it.districtName.contains("Çukurova", ignoreCase = true) ||
                it.districtName.contains("Cukurova", ignoreCase = true)
        }?.takeIf { it.tempC != null }

        val lowestObs = weightedStations.filter { it.tempC != null }.minByOrNull { it.elevationMeters }
        val highestObs = weightedStations.filter { it.tempC != null }.maxByOrNull { it.elevationMeters }

        val positiveDtDz = when {
            seyhanObs != null && cukurovaObs != null &&
                cukurovaObs.elevationMeters > seyhanObs.elevationMeters ->
                (cukurovaObs.tempC!! > seyhanObs.tempC!!)
            lowestObs != null && highestObs != null &&
                (highestObs.elevationMeters - lowestObs.elevationMeters) >= 30 ->
                (highestObs.tempC!! > lowestObs.tempC!!)
            else -> false
        }

        val inversionDetected = meanWindKmh < 6.0 && positiveDtDz

        val lapseRateAppliedCPer100m: Double = if (inversionDetected) {
            if (seyhanObs != null && cukurovaObs != null &&
                cukurovaObs.elevationMeters > seyhanObs.elevationMeters
            ) {
                val elevDelta100m = (cukurovaObs.elevationMeters - seyhanObs.elevationMeters) / 100.0
                val empirical = (cukurovaObs.tempC!! - seyhanObs.tempC!!) / elevDelta100m
                empirical.coerceIn(0.0, 0.20)
            } else {
                0.10
            }
        } else {
            val humidityAwareBase = if (meanRhApprox < 50.0) {
                (0.65 + (50.0 - meanRhApprox) * 0.00625).coerceIn(0.65, 0.90)
            } else {
                (0.65 - (meanRhApprox - 50.0) * 0.0025).coerceIn(0.55, 0.65)
            }

            if (seyhanObs != null && cukurovaObs != null &&
                (cukurovaObs.elevationMeters - seyhanObs.elevationMeters) >= 50
            ) {
                val elevDelta100m = (cukurovaObs.elevationMeters - seyhanObs.elevationMeters) / 100.0
                val empirical = (seyhanObs.tempC!! - cukurovaObs.tempC!!) / elevDelta100m
                val clampedEmpirical = empirical.coerceIn(0.35, 1.35)
                0.6 * clampedEmpirical + 0.4 * humidityAwareBase
            } else {
                humidityAwareBase
            }
        }

        val blendedTempC = weightedAverage(weightedStations) { obs ->
            obs.tempC?.let { rawT ->
                val delta100m = (targetElevationM - obs.elevationMeters) / 100.0
                if (inversionDetected) {
                    rawT + lapseRateAppliedCPer100m * delta100m
                } else {
                    rawT - lapseRateAppliedCPer100m * delta100m
                }
            }
        } ?: fallbackHourlyPoint?.tempC ?: 22.0

        val blendedDewPointC = weightedAverage(weightedStations) { obs ->
            val rawDew = obs.dewPointC ?: if (obs.tempC != null && obs.humidityPct != null) {
                computeMagnusDewPoint(obs.tempC, obs.humidityPct)
            } else {
                null
            }
            rawDew?.let { d ->
                val delta100m = (targetElevationM - obs.elevationMeters) / 100.0
                d - 0.18 * delta100m
            }
        } ?: fallbackHourlyPoint?.dewPointC ?: computeMagnusDewPoint(blendedTempC, meanRhApprox)

        val blendedHumidityPct = computeRhFromTempAndDewPoint(blendedTempC, blendedDewPointC)

        // Vector wind blending
        val (blendedWindSpeed, blendedWindDir) = blendWindVectors(
            weightedStations,
            fallbackSpeed = fallbackHourlyPoint?.windSpeedKmh ?: 8.0,
            fallbackDir = fallbackHourlyPoint?.windDirDeg ?: 180.0
        )

        val blendedFeelsLike = computeSteadmanApparentTemp(
            blendedTempC,
            blendedHumidityPct,
            blendedWindSpeed
        )

        val pressureMsl = weightedAverage(weightedStations) { it.pressureMslHpa }
            ?: fallbackHourlyPoint?.pressureMslHpa
        val pressureActual = weightedAverage(weightedStations) { it.pressureActualHpa }
            ?: fallbackHourlyPoint?.surfacePressureHpa
        val visibilityM = weightedAverage(weightedStations) { it.visibilityM }
            ?: fallbackHourlyPoint?.visibilityM
        val cloudCoverPct = weightedAverage(weightedStations) { obs ->
            obs.cloudCoverOctas?.let { (it.coerceIn(0, 8) * 12.5) }
        }?.roundToInt() ?: fallbackHourlyPoint?.cloudCoverPct?.roundToInt()

        val precipNowMm = weightedAverage(weightedStations) { it.precipNowMm }
            ?: fallbackHourlyPoint?.precipMm ?: 0.0
        val precip1hMm = weightedAverage(weightedStations) { it.precip1hMm }
            ?: fallbackHourlyPoint?.precipMm ?: 0.0
        val precip24hMm = weightedAverage(weightedStations) { it.precip24hMm } ?: 0.0

        val top3Temps = weightedStations.take(3).mapNotNull { it.tempC }
        val stationSpreadC = if (top3Temps.size >= 2) {
            (top3Temps.max() - top3Temps.min()).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val primaryStation = weightedStations.first()
        val summary = buildWeightsSummary(weightedStations)

        val condition = HybridCurrentCondition(
            tempC = blendedTempC,
            feelsLikeC = blendedFeelsLike,
            dewPointC = blendedDewPointC,
            humidityPct = blendedHumidityPct,
            windSpeedKmh = blendedWindSpeed,
            windGustsKmh = fallbackHourlyPoint?.windGustsKmh,
            windDirDeg = blendedWindDir,
            pressureMslHpa = pressureMsl,
            pressureActualHpa = pressureActual,
            visibilityM = visibilityM,
            cloudCoverPct = cloudCoverPct,
            precipNowMm = precipNowMm,
            precip1hMm = precip1hMm,
            precip24hMm = precip24hMm,
            uvIndex = fallbackHourlyPoint?.uvIndex,
            vpdKpa = fallbackHourlyPoint?.vpdKpa,
            weatherCode = primaryStation.weatherCode,
            conditionTextEn = primaryStation.conditionTextEn,
            conditionTextTr = primaryStation.conditionTextTr,
            observedAtIso = primaryStation.observedAtIso,
            elevationUsedM = targetElevationM,
            lapseRateAppliedCPer100m = lapseRateAppliedCPer100m,
            inversionDetected = inversionDetected,
            stationSpreadC = stationSpreadC,
            stationWeightsSummary = summary
        )

        return HybridBlendResult(
            blendedCurrent = condition,
            weightedStations = weightedStations,
            stationWeightsSummary = summary
        )
    }

    fun buildConsensusForecast(
        blendedCurrent: HybridCurrentCondition,
        perModelSeries: Map<ForecastSource, ModelHourlySeries>,
        mgmHourly: List<HourlyPoint>,
        mgmDaily: List<DailyForecast>,
        baseDaily: List<DailyForecast>,
        airQuality: AirQualitySnapshot?,
        location: SavedLocation,
        targetElevationM: Int,
        nowEpochSec: Long
    ): ConsensusResult {
        val rawBaseSeries = perModelSeries[ForecastSource.CONSENSUS]?.points
            ?.takeIf { it.isNotEmpty() }
            ?: perModelSeries[ForecastSource.ECMWF_IFS]?.points
            ?: perModelSeries.values.firstOrNull { it.points.isNotEmpty() }?.points
            ?: emptyList()

        val futureBase = rawBaseSeries.filter { it.epochSeconds >= nowEpochSec - 3600L }
        val baseSeries = if (futureBase.isNotEmpty()) futureBase else rawBaseSeries

        val rawModelCurrentTemp = findNearestPoint(baseSeries, nowEpochSec)?.tempC
            ?: baseSeries.firstOrNull()?.tempC
            ?: blendedCurrent.tempC

        val mgmBiasCorrectionC = (blendedCurrent.tempC - rawModelCurrentTemp).coerceIn(-4.5, 4.5)

        val ecmwfPoints = perModelSeries[ForecastSource.ECMWF_IFS]?.points.orEmpty()
        val iconPoints = perModelSeries[ForecastSource.DWD_ICON]?.points.orEmpty()
        val gfsPoints = perModelSeries[ForecastSource.NOAA_GFS]?.points.orEmpty()
        val metPoints = perModelSeries[ForecastSource.MET_NORWAY]?.points.orEmpty()
        val mgmPoints = mgmHourly.ifEmpty {
            perModelSeries[ForecastSource.MGM]?.points.orEmpty()
        }

        val tempStdDevs48h = mutableListOf<Double>()
        val precipProbSpreads48h = mutableListOf<Double>()

        val consensusHourly = baseSeries.map { base ->
            val hoursAhead = (base.epochSeconds - nowEpochSec) / 3600.0
            val isShortRange = hoursAhead <= 48.0

            val modelWeights = if (isShortRange) {
                listOf(
                    ForecastSource.DWD_ICON to 0.28,
                    ForecastSource.ECMWF_IFS to 0.26,
                    ForecastSource.MET_NORWAY to 0.20,
                    ForecastSource.MGM to 0.16,
                    ForecastSource.NOAA_GFS to 0.10
                )
            } else {
                listOf(
                    ForecastSource.ECMWF_IFS to 0.38,
                    ForecastSource.MET_NORWAY to 0.26,
                    ForecastSource.DWD_ICON to 0.18,
                    ForecastSource.NOAA_GFS to 0.18
                )
            }

            val aligned = modelWeights.mapNotNull { (src, w) ->
                val pts = when (src) {
                    ForecastSource.ECMWF_IFS -> ecmwfPoints
                    ForecastSource.DWD_ICON -> iconPoints
                    ForecastSource.NOAA_GFS -> gfsPoints
                    ForecastSource.MET_NORWAY -> metPoints
                    ForecastSource.MGM -> mgmPoints
                    else -> emptyList()
                }
                findNearestPoint(pts, base.epochSeconds)?.let { it to w }
            }

            val biasDecay = if (hoursAhead in 0.0..12.0) {
                1.0 - (hoursAhead / 12.0)
            } else {
                0.0
            }

            val rawConsensusTemp = weightedMetric(aligned) { it.tempC } ?: base.tempC
            val consensusTemp = rawConsensusTemp?.let { it + mgmBiasCorrectionC * biasDecay }

            val consensusPrecip = weightedMetric(aligned) { it.precipMm } ?: base.precipMm
            val consensusPrecipProb = weightedMetric(aligned) { it.precipProbPct } ?: base.precipProbPct
            val consensusWind = weightedMetric(aligned) { it.windSpeedKmh } ?: base.windSpeedKmh
            val consensusPressure = weightedMetric(aligned) { it.pressureMslHpa } ?: base.pressureMslHpa
            val consensusCloud = weightedMetric(aligned) { it.cloudCoverPct } ?: base.cloudCoverPct

            if (hoursAhead in 0.0..48.0) {
                val temps = aligned.mapNotNull { it.first.tempC }
                if (temps.size >= 2) {
                    tempStdDevs48h.add(stdDev(temps))
                }
                val probs = aligned.mapNotNull { it.first.precipProbPct }
                if (probs.size >= 2) {
                    precipProbSpreads48h.add(probs.max() - probs.min())
                }
            }

            base.copy(
                tempC = consensusTemp,
                precipMm = consensusPrecip,
                precipProbPct = consensusPrecipProb,
                windSpeedKmh = consensusWind,
                pressureMslHpa = consensusPressure,
                cloudCoverPct = consensusCloud
            )
        }

        val meanTempStd = if (tempStdDevs48h.isNotEmpty()) tempStdDevs48h.average() else 0.8
        val meanProbSpread = if (precipProbSpreads48h.isNotEmpty()) precipProbSpreads48h.average() else 15.0
        val tempScore = (100.0 - meanTempStd * 20.0).coerceIn(30.0, 100.0)
        val precipScore = (100.0 - meanProbSpread * 0.6).coerceIn(30.0, 100.0)
        val modelAgreementScore = (0.65 * tempScore + 0.35 * precipScore).roundToInt().coerceIn(0, 100)

        // Merge MGM 5-day min/max onto matching DailyForecast dates
        val mgmByDate = mgmDaily.associateBy { it.dateIso.take(10) }
        val mergedDaily = baseDaily.map { day ->
            val key = day.dateIso.take(10)
            val mgm = mgmByDate[key]
            if (mgm != null) {
                val maxDiff = kotlin.math.abs(day.tempMaxC - mgm.tempMaxC)
                val minDiff = kotlin.math.abs(day.tempMinC - mgm.tempMinC)
                val dayAgreement = (100.0 - (maxDiff + minDiff) * 5.0)
                    .roundToInt()
                    .coerceIn(40, 100)
                day.copy(
                    mgmMinC = mgm.tempMinC,
                    mgmMaxC = mgm.tempMaxC,
                    modelAgreementPct = dayAgreement
                )
            } else {
                day.copy(modelAgreementPct = modelAgreementScore)
            }
        }

        val advisories = buildAdvisories(
            blendedCurrent = blendedCurrent,
            consensusHourly = consensusHourly,
            airQuality = airQuality,
            nowEpochSec = nowEpochSec
        )

        return ConsensusResult(
            consensusHourly = consensusHourly,
            dailyForecasts = mergedDaily,
            mgmBiasCorrectionC = mgmBiasCorrectionC,
            modelAgreementScore = modelAgreementScore,
            advisories = advisories
        )
    }

    private fun buildAdvisories(
        blendedCurrent: HybridCurrentCondition,
        consensusHourly: List<HourlyPoint>,
        airQuality: AirQualitySnapshot?,
        nowEpochSec: Long
    ): List<MicroclimateAdvisory> {
        val list = mutableListOf<MicroclimateAdvisory>()
        val next48h = consensusHourly.filter {
            val h = (it.epochSeconds - nowEpochSec) / 3600.0
            h in 0.0..48.0
        }

        if (blendedCurrent.stationSpreadC >= 1.5) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "Seyhan–Çukurova Thermal Gradient",
                    titleTr = "Seyhan–Çukurova Sıcaklık Farkı",
                    bodyEn = "Station spread is ${"%.1f".format(blendedCurrent.stationSpreadC)}°C across Adana districts.",
                    bodyTr = "Adana istasyonları arasında ${"%.1f".format(blendedCurrent.stationSpreadC)}°C sıcaklık farkı ölçülüyor.",
                    level = AdvisoryLevel.INFO
                )
            )
        }

        if (blendedCurrent.inversionDetected) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "Nighttime Inversion / Valley Chill",
                    titleTr = "Gece Enversiyonu / Vadi Soğuması",
                    bodyEn = "Calm winds are trapping cooler air in low-lying Seyhan & Yüreğir plains.",
                    bodyTr = "Sakin rüzgar nedeniyle Seyhan ve Yüreğir ovalarında soğuk hava birikimi görülüyor.",
                    level = AdvisoryLevel.INFO
                )
            )
        }

        val dust = airQuality?.dustUgM3 ?: 0.0
        if (dust >= 50.0) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "Saharan / Syrian Dust Transport",
                    titleTr = "Toz Taşınımı Uyarısı",
                    bodyEn = "Elevated atmospheric dust (${dust.roundToInt()} µg/m³) may reduce air quality.",
                    bodyTr = "Yüksek toz konsantrasyonu (${dust.roundToInt()} µg/m³) hava kalitesini düşürebilir.",
                    level = if (dust >= 100.0) AdvisoryLevel.WARNING else AdvisoryLevel.CAUTION
                )
            )
        }

        val maxCape = next48h.mapNotNull { it.capeJkg }.maxOrNull() ?: 0.0
        if (maxCape >= 800.0) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "Convective Storm Risk",
                    titleTr = "Konvektif Fırtına Riski",
                    bodyEn = "Atmospheric instability (CAPE ${maxCape.roundToInt()} J/kg) supports thunderstorm development.",
                    bodyTr = "Yüksek kararsızlık (CAPE ${maxCape.roundToInt()} J/kg) gökgürültülü sağanak riskini artırıyor.",
                    level = if (maxCape >= 1500.0) AdvisoryLevel.WARNING else AdvisoryLevel.CAUTION
                )
            )
        }

        if (blendedCurrent.feelsLikeC >= 36.0) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "High Heat Stress",
                    titleTr = "Yüksek Sıcaklık Stresi",
                    bodyEn = "Apparent temperature is ${"%.1f".format(blendedCurrent.feelsLikeC)}°C. Limit midday exertion.",
                    bodyTr = "Hissedilen sıcaklık ${"%.1f".format(blendedCurrent.feelsLikeC)}°C. Öğle saatlerinde dikkatli olun.",
                    level = if (blendedCurrent.feelsLikeC >= 41.0) AdvisoryLevel.WARNING else AdvisoryLevel.CAUTION
                )
            )
        }

        val uv = blendedCurrent.uvIndex ?: next48h.mapNotNull { it.uvIndex }.maxOrNull() ?: 0.0
        if (uv >= 7.0) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "High UV Radiation",
                    titleTr = "Yüksek UV İndeksi",
                    bodyEn = "UV index reaches ${"%.1f".format(uv)}. Sun protection recommended.",
                    bodyTr = "UV indeksi ${"%.1f".format(uv)} seviyesine ulaşıyor. Güneş koruması önerilir.",
                    level = if (uv >= 9.0) AdvisoryLevel.WARNING else AdvisoryLevel.CAUTION
                )
            )
        }

        val olive = airQuality?.olivePollen ?: 0.0
        val grass = airQuality?.grassPollen ?: 0.0
        if (olive >= 30.0 || grass >= 30.0) {
            list.add(
                MicroclimateAdvisory(
                    titleEn = "Olive / Grass Pollen Warning",
                    titleTr = "Zeytin / Çayır Poleni Uyarısı",
                    bodyEn = "Elevated pollen levels detected across Çukurova.",
                    bodyTr = "Çukurova genelinde yüksek polen yoğunluğu tespit edildi.",
                    level = AdvisoryLevel.CAUTION
                )
            )
        }

        return list
    }

    private fun weightedAverage(
        stations: List<MgmStationObservation>,
        selector: (MgmStationObservation) -> Double?
    ): Double? {
        var sum = 0.0
        var wSum = 0.0
        for (st in stations) {
            val v = selector(st) ?: continue
            sum += v * st.weight
            wSum += st.weight
        }
        return if (wSum > 0.0) sum / wSum else null
    }

    private fun blendWindVectors(
        stations: List<MgmStationObservation>,
        fallbackSpeed: Double,
        fallbackDir: Double
    ): Pair<Double, Double> {
        var uSum = 0.0
        var vSum = 0.0
        var wSum = 0.0
        for (st in stations) {
            val spd = st.windSpeedKmh ?: continue
            val dir = st.windDirDeg ?: continue
            val rad = Math.toRadians(dir)
            val u = -spd * sin(rad)
            val v = -spd * cos(rad)
            uSum += u * st.weight
            vSum += v * st.weight
            wSum += st.weight
        }
        if (wSum <= 0.0) return fallbackSpeed to fallbackDir
        val uAvg = uSum / wSum
        val vAvg = vSum / wSum
        val speed = hypot(uAvg, vAvg)
        val dirDeg = (Math.toDegrees(atan2(-uAvg, -vAvg)) + 360.0) % 360.0
        return speed to dirDeg
    }

    private fun buildWeightsSummary(stations: List<MgmStationObservation>): String {
        val top = stations.take(3)
        if (top.isEmpty()) return ""
        val totalTop = top.sumOf { it.weight }.takeIf { it > 0.0 } ?: 1.0
        return top.joinToString(" · ") { st ->
            val pct = ((st.weight / totalTop) * 100.0).roundToInt()
            "$pct% ${st.districtName}"
        }
    }

    private fun findNearestPoint(points: List<HourlyPoint>, targetEpochSec: Long): HourlyPoint? {
        if (points.isEmpty()) return null
        var best: HourlyPoint? = null
        var bestDiff = Long.MAX_VALUE
        for (p in points) {
            val diff = kotlin.math.abs(p.epochSeconds - targetEpochSec)
            if (diff < bestDiff) {
                bestDiff = diff
                best = p
            }
        }
        return if (bestDiff <= MAX_TIME_ALIGN_SEC) best else null
    }

    private fun weightedMetric(
        aligned: List<Pair<HourlyPoint, Double>>,
        selector: (HourlyPoint) -> Double?
    ): Double? {
        var sum = 0.0
        var wSum = 0.0
        for ((pt, w) in aligned) {
            val v = selector(pt) ?: continue
            sum += v * w
            wSum += w
        }
        return if (wSum > 0.0) sum / wSum else null
    }

    private fun stdDev(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }
}
