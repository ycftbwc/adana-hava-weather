package com.adanahava.weather.data.remote

import com.adanahava.weather.domain.model.AviationReport
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.RadarFrame
import com.adanahava.weather.domain.model.RadarInfo
import com.adanahava.weather.domain.model.WeatherCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.util.Locale

class MetNorwayClient {

    suspend fun fetchForecast(lat: Double, lon: Double): ModelHourlySeries? {
        return try {
            val latStr = String.format(Locale.US, "%.4f", lat)
            val lonStr = String.format(Locale.US, "%.4f", lon)
            val url = "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=$latStr&lon=$lonStr"
            val raw = HttpClientProvider.getString(url)
            val root = HttpClientProvider.json.parseToJsonElement(raw).jsonObject

            val elevationM = root["geometry"]?.jsonObject
                ?.get("coordinates")?.jsonArray
                ?.getOrNull(2)?.jsonPrimitive?.doubleOrNull?.toInt()

            val properties = root["properties"]?.jsonObject ?: return null
            val modelRunInfo = properties["meta"]?.jsonObject
                ?.get("updated_at")?.jsonPrimitive?.content.orEmpty()

            val timeseries = properties["timeseries"]?.jsonArray ?: return null
            val points = timeseries.mapNotNull { entry ->
                val obj = entry.jsonObject
                val timeIso = obj["time"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val epochSec = try {
                    Instant.parse(timeIso).epochSecond
                } catch (_: Exception) {
                    return@mapNotNull null
                }

                val data = obj["data"]?.jsonObject ?: return@mapNotNull null
                val instantDetails = data["instant"]?.jsonObject
                    ?.get("details")?.jsonObject

                val nextPeriod = data["next_1_hours"]?.jsonObject
                    ?: data["next_6_hours"]?.jsonObject

                val symbolCode = nextPeriod?.get("summary")?.jsonObject
                    ?.get("symbol_code")?.jsonPrimitive?.content
                val nextDetails = nextPeriod?.get("details")?.jsonObject

                val uvClearSky = instantDetails?.doubleOrNull("ultraviolet_index_clear_sky")
                val windMs = instantDetails?.doubleOrNull("wind_speed")
                val gustMs = instantDetails?.doubleOrNull("wind_speed_of_gust")
                val fogPct = instantDetails?.doubleOrNull("fog_area_fraction")

                val weatherCode = mapMetSymbolToWeatherCode(symbolCode, fogPct)
                val isDay = symbolCode?.endsWith("_night")?.not() ?: true

                HourlyPoint(
                    epochSeconds = epochSec,
                    isoTime = timeIso,
                    tempC = instantDetails?.doubleOrNull("air_temperature"),
                    dewPointC = instantDetails?.doubleOrNull("dew_point_temperature"),
                    humidityPct = instantDetails?.doubleOrNull("relative_humidity"),
                    precipMm = nextDetails?.doubleOrNull("precipitation_amount"),
                    precipProbPct = nextDetails?.doubleOrNull("probability_of_precipitation"),
                    windSpeedKmh = windMs?.times(3.6),
                    windGustsKmh = gustMs?.times(3.6),
                    windDirDeg = instantDetails?.doubleOrNull("wind_from_direction"),
                    pressureMslHpa = instantDetails?.doubleOrNull("air_pressure_at_sea_level"),
                    cloudCoverPct = instantDetails?.doubleOrNull("cloud_area_fraction"),
                    cloudLowPct = instantDetails?.doubleOrNull("cloud_area_fraction_low"),
                    cloudMidPct = instantDetails?.doubleOrNull("cloud_area_fraction_medium"),
                    cloudHighPct = instantDetails?.doubleOrNull("cloud_area_fraction_high"),
                    uvIndex = uvClearSky,
                    uvClearSky = uvClearSky,
                    weatherCode = weatherCode,
                    isDay = isDay
                )
            }

            if (points.isEmpty()) return null
            ModelHourlySeries(
                source = ForecastSource.MET_NORWAY,
                modelRunInfo = modelRunInfo,
                elevationM = elevationM,
                points = points
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun mapMetSymbolToWeatherCode(symbolCode: String?, fogPct: Double?): WeatherCode {
        val base = symbolCode?.substringBefore("_")?.lowercase().orEmpty()
        return when {
            base.contains("thunder") -> WeatherCode.THUNDERSTORM
            base.contains("hail") -> WeatherCode.HAIL
            base.contains("sleet") -> WeatherCode.SLEET
            base.contains("snow") -> WeatherCode.SNOW
            base.contains("heavyrain") -> WeatherCode.HEAVY_RAIN
            base.contains("rain") || base.contains("showers") -> WeatherCode.RAIN
            base.contains("drizzle") -> WeatherCode.DRIZZLE
            base.contains("fog") || (fogPct != null && fogPct >= 50.0) -> WeatherCode.FOG
            base == "cloudy" -> WeatherCode.CLOUDY
            base == "partlycloudy" || base == "fair" -> WeatherCode.PARTLY_CLOUDY
            base == "clearsky" -> WeatherCode.CLEAR
            else -> WeatherCode.PARTLY_CLOUDY
        }
    }
}

class AviationWeatherClient {

    suspend fun fetchAdanaAviation(): List<AviationReport> {
        return try {
            coroutineScope {
                val metarDeferred = async {
                    HttpClientProvider.getString("https://aviationweather.gov/api/data/metar?ids=LTAF,LTAG&format=json")
                }
                val tafDeferred = async {
                    runCatching {
                        HttpClientProvider.getString("https://aviationweather.gov/api/data/taf?ids=LTAF,LTAG&format=json")
                    }.getOrNull()
                }

                val metarRaw = metarDeferred.await()
                val tafRaw = tafDeferred.await()

                val tafByIcao = mutableMapOf<String, String>()
                if (!tafRaw.isNullOrBlank()) {
                    val tafArray = runCatching {
                        HttpClientProvider.json.parseToJsonElement(tafRaw).jsonArray
                    }.getOrNull()
                    tafArray?.forEach { elem ->
                        val obj = elem as? JsonObject ?: return@forEach
                        val icao = obj.stringOrNull("icaoId")?.uppercase() ?: return@forEach
                        val rawTaf = obj.stringOrNull("rawTAF") ?: return@forEach
                        tafByIcao[icao] = rawTaf
                    }
                }

                val metarArray = HttpClientProvider.json.parseToJsonElement(metarRaw).jsonArray
                metarArray.mapNotNull { elem ->
                    val obj = elem as? JsonObject ?: return@mapNotNull null
                    val icao = obj.stringOrNull("icaoId")?.uppercase() ?: return@mapNotNull null
                    val fallbackName = when (icao) {
                        "LTAF" -> "Adana Şakirpaşa Airport"
                        "LTAG" -> "İncirlik Air Base"
                        else -> icao
                    }
                    val stationName = obj.stringOrNull("name")?.takeIf { it.isNotBlank() } ?: fallbackName
                    val cloudsSummary = parseCloudsSummary(obj["clouds"])

                    AviationReport(
                        icao = icao,
                        stationName = stationName,
                        rawMetar = obj.stringOrNull("rawOb").orEmpty(),
                        rawTaf = tafByIcao[icao],
                        observedIso = obj.stringOrNull("reportTime").orEmpty(),
                        tempC = obj.doubleOrNull("temp"),
                        dewPointC = obj.doubleOrNull("dewp"),
                        windDirDeg = obj.intOrNull("wdir"),
                        windSpeedKt = obj.intOrNull("wspd"),
                        windGustKt = obj.intOrNull("wgst"),
                        visibilityStr = obj.stringOrNull("visib"),
                        altimeterHpa = obj.doubleOrNull("altim"),
                        flightCategory = obj.stringOrNull("fltCat"),
                        cloudsSummary = cloudsSummary
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseCloudsSummary(element: JsonElement?): String? {
        val arr = element as? JsonArray ?: return null
        if (arr.isEmpty()) return null
        val parts = arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val cover = obj.stringOrNull("cover") ?: return@mapNotNull null
            val base = obj.intOrNull("base")
            if (base != null) "$cover ${base}ft" else cover
        }
        return if (parts.isEmpty()) null else parts.joinToString(", ")
    }
}

class RainViewerClient {

    suspend fun fetchRadar(): RadarInfo? {
        return try {
            val raw = HttpClientProvider.getString("https://api.rainviewer.com/public/weather-maps.json")
            val root = HttpClientProvider.json.parseToJsonElement(raw).jsonObject
            val host = root["host"]?.jsonPrimitive?.content ?: return null
            val radar = root["radar"]?.jsonObject ?: return null

            val pastFrames = parseFrames(radar["past"])
            val nowcastFrames = parseFrames(radar["nowcast"])

            RadarInfo(
                host = host,
                pastFrames = pastFrames,
                nowcastFrames = nowcastFrames
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseFrames(element: JsonElement?): List<RadarFrame> {
        val arr = element as? JsonArray ?: return emptyList()
        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val time = obj["time"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val path = obj["path"]?.jsonPrimitive?.content ?: return@mapNotNull null
            RadarFrame(timeEpochSec = time, path = path)
        }
    }
}

private fun JsonObject.doubleOrNull(key: String): Double? {
    val prim = this[key] as? JsonPrimitive ?: return null
    return prim.doubleOrNull ?: prim.content.toDoubleOrNull()
}

private fun JsonObject.intOrNull(key: String): Int? {
    val prim = this[key] as? JsonPrimitive ?: return null
    return prim.intOrNull ?: prim.doubleOrNull?.toInt() ?: prim.content.toIntOrNull()
}

private fun JsonObject.stringOrNull(key: String): String? {
    val prim = this[key] as? JsonPrimitive ?: return null
    return if (prim.isString) prim.content else prim.content
}
