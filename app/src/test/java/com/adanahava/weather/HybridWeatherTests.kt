package com.adanahava.weather

import com.adanahava.weather.data.AdanaPresets
import com.adanahava.weather.data.remote.GeminiWeatherAgent
import com.adanahava.weather.data.remote.MgmClient
import com.adanahava.weather.domain.engine.HybridMicroclimateEngine
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.domain.model.WeatherCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridWeatherTests {

    private fun makeObservation(
        merkezId: Int,
        name: String,
        lat: Double,
        lon: Double,
        elev: Int,
        tempC: Double,
        humidityPct: Double,
        windKmh: Double,
        windDirDeg: Double,
        pressureMsl: Double? = null
    ): MgmStationObservation {
        val (code, en, tr) = AdanaPresets.mapMgmHadiseCode("CB")
        return MgmStationObservation(
            merkezId = merkezId,
            stationNo = merkezId,
            districtName = name,
            latitude = lat,
            longitude = lon,
            elevationMeters = elev,
            observedAtIso = "2026-12-07T16:34:00.000Z",
            tempC = tempC,
            feelsLikeC = tempC,
            humidityPct = humidityPct,
            dewPointC = HybridMicroclimateEngine.computeMagnusDewPoint(tempC, humidityPct),
            windSpeedKmh = windKmh,
            windDirDeg = windDirDeg,
            pressureActualHpa = pressureMsl?.minus(2.5),
            pressureMslHpa = pressureMsl,
            visibilityM = 20000.0,
            cloudCoverOctas = 5,
            precipNowMm = 0.0,
            precip10mMm = 0.0,
            precip1hMm = 0.0,
            precip6hMm = 0.0,
            precip12hMm = 0.0,
            precip24hMm = 0.0,
            hadiseCode = "CB",
            weatherCode = code,
            conditionTextEn = en,
            conditionTextTr = tr,
            rawMetar = null
        )
    }

    @Test
    fun hybridInterpolationBlendsSeyhanAndCukurovaBorder() {
        val borderLocation = AdanaPresets.defaultLocations.first { it.id == "seyhan_cukurova_barajyolu" }
        val seyhan = makeObservation(90101, "Seyhan", 36.9838, 35.2980, 20, 7.7, 43.0, 10.0, 10.0, null)
        val cukurova = makeObservation(90107, "Çukurova", 37.0578, 35.2614, 165, 5.5, 55.0, 6.5, 285.0, null)
        val saricam = makeObservation(90115, "Sarıçam", 37.0397, 35.3669, 80, 5.5, 50.0, 12.6, 357.0, null)
        val yuregir = makeObservation(90104, "Yüreğir", 37.0041, 35.3443, 23, 6.3, 45.0, 5.0, 346.0, 1015.3)

        val result = HybridMicroclimateEngine.interpolateHybridCurrent(
            location = borderLocation,
            targetElevationM = 52,
            observations = listOf(seyhan, cukurova, saricam, yuregir),
            fallbackHourlyPoint = null,
            nowEpochSec = 1765125000L
        )

        assertTrue(
            "Expected hybrid border temp between 5.5 and 7.7, got ${result.blendedCurrent.tempC}",
            result.blendedCurrent.tempC in 5.8..7.4
        )
        assertEquals(1015.3, result.blendedCurrent.pressureMslHpa!!, 0.2)
        assertTrue(result.blendedCurrent.stationSpreadC >= 1.5)
        assertTrue(result.stationWeightsSummary.contains("Seyhan"))
    }

    @Test
    fun circularWindVectorBlendHandlesNorthWrapAround() {
        val target = AdanaPresets.defaultLocations.first()
        val s1 = makeObservation(1, "A", 37.0185, 35.3025, 50, 20.0, 50.0, 10.0, 350.0, 1012.0)
        val s2 = makeObservation(2, "B", 37.0186, 35.3026, 50, 20.0, 50.0, 10.0, 10.0, 1012.0)

        val result = HybridMicroclimateEngine.interpolateHybridCurrent(
            location = target,
            targetElevationM = 50,
            observations = listOf(s1, s2),
            fallbackHourlyPoint = null,
            nowEpochSec = 1765125000L
        )

        val dir = result.blendedCurrent.windDirDeg
        assertTrue("Expected northerly wrap-around near 0/360, got $dir", dir < 15.0 || dir > 345.0)
    }

    @Test
    fun consensusAppliesDecayingBiasCorrectionAndMultiModelMerge() {
        val target = AdanaPresets.defaultLocations.first()
        val baseEpoch = 1765123200L
        val ecmwfPoints = (0..24).map { h ->
            HourlyPoint(
                epochSeconds = baseEpoch + h * 3600L,
                isoTime = "2026-12-07T${String.format("%02d", h % 24)}:00:00Z",
                tempC = 10.0,
                precipMm = 0.2,
                precipProbPct = 30.0,
                windSpeedKmh = 12.0,
                weatherCode = WeatherCode.PARTLY_CLOUDY
            )
        }
        val iconPoints = ecmwfPoints.map { it.copy(tempC = 10.4, precipMm = 0.4, precipProbPct = 40.0) }
        val series = mapOf(
            ForecastSource.CONSENSUS to ModelHourlySeries(ForecastSource.CONSENSUS, "base", 52, ecmwfPoints),
            ForecastSource.ECMWF_IFS to ModelHourlySeries(ForecastSource.ECMWF_IFS, "ecmwf", 52, ecmwfPoints),
            ForecastSource.DWD_ICON to ModelHourlySeries(ForecastSource.DWD_ICON, "icon", 52, iconPoints)
        )

        val obs = makeObservation(90101, "Seyhan", target.latitude, target.longitude, 52, 8.0, 50.0, 10.0, 20.0, 1014.0)
        val blend = HybridMicroclimateEngine.interpolateHybridCurrent(target, 52, listOf(obs), null, baseEpoch)
        val consensus = HybridMicroclimateEngine.buildConsensusForecast(
            blendedCurrent = blend.blendedCurrent,
            perModelSeries = series,
            mgmHourly = emptyList(),
            mgmDaily = emptyList(),
            baseDaily = emptyList(),
            airQuality = null,
            location = target,
            targetElevationM = 52,
            nowEpochSec = baseEpoch
        )

        assertTrue("Expected negative bias correction around -2C, got ${consensus.mgmBiasCorrectionC}", consensus.mgmBiasCorrectionC < -1.0)
        assertTrue(consensus.consensusHourly.isNotEmpty())
        assertTrue(consensus.modelAgreementScore in 50..100)
        // t=0h should be closer to live 8.0C than raw 10.2C
        assertTrue(consensus.consensusHourly.first().tempC!! < 9.5)
    }

    @Test
    fun mgmHadiseMappingAndGeminiPromptWork() {
        val (code, en, tr) = AdanaPresets.mapMgmHadiseCode("GSY")
        assertEquals(WeatherCode.THUNDERSTORM, code)
        assertEquals("Thunderstorm", en)
        assertEquals("Gökgürültülü Sağanak", tr)

        val agent = GeminiWeatherAgent()
        assertEquals(5, agent.suggestedPrompts(AppLanguage.EN).size)
        assertEquals(5, agent.suggestedPrompts(AppLanguage.TR).size)
        assertEquals("gemini-3.5-flash-lite", UserSettings().geminiModel)
    }

    @Test
    fun mgmSaatlikWrapperArrayParsesTahminPoints() {
        val sampleJson = """
            [
              {
                "baslangicZamani": "2026-12-07T12:00:00.000Z",
                "istNo": 17352,
                "merkez": "ADANA",
                "tahmin": [
                  {
                    "tarih": "2026-12-07T18:00:00.000Z",
                    "hadise": "CB",
                    "sicaklik": 6,
                    "hissedilenSicaklik": 6,
                    "nem": 48,
                    "ruzgarYonu": 25,
                    "ruzgarHizi": 9,
                    "maksimumRuzgarHizi": 28
                  },
                  {
                    "tarih": "2026-12-07T21:00:00.000Z",
                    "hadise": "PB",
                    "sicaklik": 5,
                    "hissedilenSicaklik": 5,
                    "nem": 53,
                    "ruzgarYonu": 350,
                    "ruzgarHizi": 6,
                    "maksimumRuzgarHizi": 17
                  }
                ]
              }
            ]
        """.trimIndent()
        val parsed = MgmClient().parseHourlyJson(sampleJson)
        assertEquals(2, parsed.size)
        assertEquals(6.0, parsed[0].tempC!!, 0.01)
        assertEquals(WeatherCode.CLOUDY, parsed[0].weatherCode)
        assertEquals(5.0, parsed[1].tempC!!, 0.01)
        assertEquals(WeatherCode.PARTLY_CLOUDY, parsed[1].weatherCode)
    }
}
