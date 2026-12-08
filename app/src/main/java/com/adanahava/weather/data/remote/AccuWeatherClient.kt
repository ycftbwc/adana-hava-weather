package com.adanahava.weather.data.remote

import com.adanahava.weather.domain.model.DailyForecast
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.WeatherCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class AccuWeatherBundle(
    val locationKey: String,
    val stationName: String,
    val elevationM: Int?,
    val currentTempC: Double?,
    val currentHumidityPct: Double?,
    val currentWindKmh: Double?,
    val hourlySeries: ModelHourlySeries,
    val dailyForecasts: List<DailyForecast>
)

class AccuWeatherClient {

    companion object {
        private const val DEFAULT_ENTERPRISE_KEY = "466a4a95e2a9483e8f3fc22d9bb2395f"
        private const val ENTERPRISE_BASE = "https://api.accuweather.com/"
        private const val DEVELOPER_BASE = "https://dataservice.accuweather.com/"
        private val ENTERPRISE_HEADERS = mapOf(
            "User-Agent" to "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP2A.240805.005)",
            "Accept" to "application/json"
        )
    }

    private val locationCache = ConcurrentHashMap<String, Triple<String, String, Int?>>()

    suspend fun fetchAccuWeather(
        lat: Double,
        lon: Double,
        customApiKey: String = ""
    ): AccuWeatherBundle? {
        val useCustom = customApiKey.isNotBlank()
        val key = if (useCustom) customApiKey.trim() else DEFAULT_ENTERPRISE_KEY
        val basesToTry = if (useCustom) {
            listOf(DEVELOPER_BASE, ENTERPRISE_BASE)
        } else {
            listOf(ENTERPRISE_BASE)
        }

        for (base in basesToTry) {
            val result = runCatching {
                fetchFromBase(base = base, key = key, lat = lat, lon = lon)
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private suspend fun fetchFromBase(
        base: String,
        key: String,
        lat: Double,
        lon: Double
    ): AccuWeatherBundle? = coroutineScope {
        val headers = if (base == ENTERPRISE_BASE) ENTERPRISE_HEADERS else mapOf("Accept" to "application/json")
        val cacheKey = String.format(Locale.US, "%.3f,%.3f:%s", lat, lon, base)

        val (locationKey, stationName, elevationM) = locationCache[cacheKey] ?: run {
            val geoUrl = "${base}locations/v1/cities/geoposition/search?apikey=$key&q=$lat,$lon&details=true"
            val geoRaw = HttpClientProvider.getString(geoUrl, headers)
            val geoObj = HttpClientProvider.json.parseToJsonElement(geoRaw).jsonObject
            val locKey = geoObj["Key"]?.jsonPrimitive?.content ?: return@coroutineScope null
            val locName = geoObj["LocalizedName"]?.jsonPrimitive?.content ?: "AccuWeather"
            val elev = geoObj["GeoPosition"]?.jsonObject
                ?.get("Elevation")?.jsonObject
                ?.get("Metric")?.jsonObject
                ?.get("Value")?.jsonPrimitive?.doubleOrNull?.toInt()
            val triple = Triple(locKey, locName, elev)
            locationCache[cacheKey] = triple
            triple
        }

        val currentDeferred = async {
            runCatching {
                val url = "${base}currentconditions/v1/$locationKey?apikey=$key&details=true"
                HttpClientProvider.getString(url, headers)
            }.getOrNull()
        }

        val hourlyDeferred = async {
            runCatching {
                val url = "${base}forecasts/v1/hourly/120hour/$locationKey?apikey=$key&details=true&metric=true"
                HttpClientProvider.getString(url, headers)
            }.getOrNull()
        }

        val dailyDeferred = async {
            val url15 = "${base}forecasts/v1/daily/15day/$locationKey?apikey=$key&details=true&metric=true"
            runCatching { HttpClientProvider.getString(url15, headers) }.getOrElse {
                val url5 = "${base}forecasts/v1/daily/5day/$locationKey?apikey=$key&details=true&metric=true"
                runCatching { HttpClientProvider.getString(url5, headers) }.getOrNull()
            }
        }

        val currentRaw = currentDeferred.await()
        val hourlyRaw = hourlyDeferred.await()
        val dailyRaw = dailyDeferred.await()

        var currentTempC: Double? = null
        var currentHumidityPct: Double? = null
        var currentWindKmh: Double? = null

        if (!currentRaw.isNullOrBlank()) {
            runCatching {
                val arr = HttpClientProvider.json.parseToJsonElement(currentRaw).jsonArray
                val first = arr.firstOrNull()?.jsonObject
                if (first != null) {
                    currentTempC = first["Temperature"]?.jsonObject
                        ?.get("Metric")?.jsonObject
                        ?.get("Value")?.jsonPrimitive?.doubleOrNull
                    currentHumidityPct = first["RelativeHumidity"]?.jsonPrimitive?.doubleOrNull
                    currentWindKmh = first["Wind"]?.jsonObject
                        ?.get("Speed")?.jsonObject
                        ?.get("Metric")?.jsonObject
                        ?.get("Value")?.jsonPrimitive?.doubleOrNull
                }
            }
        }

        val hourlySeries = if (!hourlyRaw.isNullOrBlank()) {
            parseHourlyJson(hourlyRaw, elevationM, stationName)
        } else {
            ModelHourlySeries(
                source = ForecastSource.ACCUWEATHER,
                modelRunInfo = "AccuWeather ($stationName)",
                elevationM = elevationM,
                points = emptyList()
            )
        }

        val dailyForecasts = if (!dailyRaw.isNullOrBlank()) {
            parseDailyJson(dailyRaw)
        } else {
            emptyList()
        }

        if (hourlySeries.points.isEmpty() && dailyForecasts.isEmpty() && currentTempC == null) {
            return@coroutineScope null
        }

        AccuWeatherBundle(
            locationKey = locationKey,
            stationName = stationName,
            elevationM = elevationM,
            currentTempC = currentTempC,
            currentHumidityPct = currentHumidityPct,
            currentWindKmh = currentWindKmh,
            hourlySeries = hourlySeries,
            dailyForecasts = dailyForecasts
        )
    }

    internal fun parseHourlyJson(
        raw: String,
        elevationM: Int?,
        locationName: String
    ): ModelHourlySeries {
        val arr: JsonArray = runCatching {
            HttpClientProvider.json.parseToJsonElement(raw).jsonArray
        }.getOrElse {
            return ModelHourlySeries(
                source = ForecastSource.ACCUWEATHER,
                modelRunInfo = "AccuWeather ($locationName)",
                elevationM = elevationM,
                points = emptyList()
            )
        }

        val points = arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val epoch = obj["EpochDateTime"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val iso = obj["DateTime"]?.jsonPrimitive?.content ?: ""
            val icon = obj["WeatherIcon"]?.jsonPrimitive?.intOrNull
            val (weatherCode, _, _) = mapAccuWeatherIcon(icon)

            val visibilityKm = obj["Visibility"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
            val uvFloat = obj["UVIndexFloat"]?.jsonPrimitive?.doubleOrNull
                ?: obj["UVIndex"]?.jsonPrimitive?.doubleOrNull

            HourlyPoint(
                epochSeconds = epoch,
                isoTime = iso,
                tempC = obj["Temperature"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                apparentTempC = obj["RealFeelTemperature"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                dewPointC = obj["DewPoint"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                humidityPct = obj["RelativeHumidity"]?.jsonPrimitive?.doubleOrNull,
                precipMm = obj["TotalLiquid"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                rainMm = obj["Rain"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                precipProbPct = obj["PrecipitationProbability"]?.jsonPrimitive?.doubleOrNull,
                windSpeedKmh = obj["Wind"]?.jsonObject?.get("Speed")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                windGustsKmh = obj["WindGust"]?.jsonObject?.get("Speed")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                windDirDeg = obj["Wind"]?.jsonObject?.get("Direction")?.jsonObject?.get("Degrees")?.jsonPrimitive?.doubleOrNull,
                visibilityM = visibilityKm?.times(1000.0),
                cloudCoverPct = obj["CloudCover"]?.jsonPrimitive?.doubleOrNull,
                uvIndex = uvFloat,
                shortwaveRadWm2 = obj["SolarIrradiance"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                et0Mm = obj["Evapotranspiration"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull,
                weatherCode = weatherCode,
                isDay = obj["IsDaylight"]?.jsonPrimitive?.booleanOrNull ?: true
            )
        }

        return ModelHourlySeries(
            source = ForecastSource.ACCUWEATHER,
            modelRunInfo = "AccuWeather ($locationName)",
            elevationM = elevationM,
            points = points
        )
    }

    internal fun parseDailyJson(raw: String): List<DailyForecast> {
        val root: JsonObject = runCatching {
            HttpClientProvider.json.parseToJsonElement(raw).jsonObject
        }.getOrElse { return emptyList() }

        val dailyArr = root["DailyForecasts"]?.jsonArray ?: return emptyList()

        return dailyArr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val dateRaw = obj["Date"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val dateIso = dateRaw.take(10)

            val tempObj = obj["Temperature"]?.jsonObject
            val tempMinC = tempObj?.get("Minimum")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
                ?: return@mapNotNull null
            val tempMaxC = tempObj["Maximum"]?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
                ?: return@mapNotNull null

            val realFeelObj = obj["RealFeelTemperature"]?.jsonObject
            val apparentMinC = realFeelObj?.get("Minimum")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
            val apparentMaxC = realFeelObj?.get("Maximum")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull

            val dayObj = obj["Day"]?.jsonObject
            val nightObj = obj["Night"]?.jsonObject

            val dayLiquid = dayObj?.get("TotalLiquid")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull ?: 0.0
            val nightLiquid = nightObj?.get("TotalLiquid")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull ?: 0.0
            val precipSumMm = dayLiquid + nightLiquid

            val precipProbMaxPct = dayObj?.get("PrecipitationProbability")?.jsonPrimitive?.intOrNull
            val windMaxKmh = dayObj?.get("Wind")?.jsonObject?.get("Speed")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
            val windGustsMaxKmh = dayObj?.get("WindGust")?.jsonObject?.get("Speed")?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull
            val windDirDeg = dayObj?.get("Wind")?.jsonObject?.get("Direction")?.jsonObject?.get("Degrees")?.jsonPrimitive?.doubleOrNull

            val sunObj = obj["Sun"]?.jsonObject
            val sunriseIso = extractHhMm(sunObj?.get("Rise"))
            val sunsetIso = extractHhMm(sunObj?.get("Set"))

            val uvMax = obj["AirAndPollen"]?.jsonArray
                ?.firstOrNull { item ->
                    (item as? JsonObject)?.get("Name")?.jsonPrimitive?.content == "UVIndex"
                }?.jsonObject?.get("Value")?.jsonPrimitive?.doubleOrNull

            val dayIcon = dayObj?.get("Icon")?.jsonPrimitive?.intOrNull
            val (weatherCode, textEn, textTr) = mapAccuWeatherIcon(dayIcon)

            DailyForecast(
                dateIso = dateIso,
                weatherCode = weatherCode,
                conditionTextEn = textEn,
                conditionTextTr = textTr,
                tempMaxC = tempMaxC,
                tempMinC = tempMinC,
                apparentMaxC = apparentMaxC,
                apparentMinC = apparentMinC,
                precipSumMm = precipSumMm,
                precipHours = null,
                precipProbMaxPct = precipProbMaxPct,
                windMaxKmh = windMaxKmh,
                windGustsMaxKmh = windGustsMaxKmh,
                windDirDeg = windDirDeg,
                uvMax = uvMax,
                sunriseIso = sunriseIso,
                sunsetIso = sunsetIso,
                daylightSeconds = null,
                et0SumMm = null,
                shortwaveRadSumMj = null
            )
        }
    }

    private fun extractHhMm(element: JsonElement?): String? {
        val raw = element?.jsonPrimitive?.content ?: return null
        val tIdx = raw.indexOf('T')
        return if (tIdx >= 0 && raw.length >= tIdx + 6) {
            raw.substring(tIdx + 1, tIdx + 6)
        } else {
            raw.take(5)
        }
    }

    private fun mapAccuWeatherIcon(icon: Int?): Triple<WeatherCode, String, String> {
        return when (icon) {
            1, 2, 30, 33, 34 -> Triple(WeatherCode.CLEAR, "Clear Sky", "Açık")
            3, 4, 5, 35, 36, 37 -> Triple(WeatherCode.PARTLY_CLOUDY, "Partly Cloudy", "Parçalı Bulutlu")
            6, 7, 8, 38 -> Triple(WeatherCode.CLOUDY, "Cloudy", "Çok Bulutlu")
            11 -> Triple(WeatherCode.FOG, "Fog", "Sisli")
            12, 13, 14, 39, 40 -> Triple(WeatherCode.RAIN, "Showers", "Sağanak Yağışlı")
            15, 16, 17, 41, 42 -> Triple(WeatherCode.THUNDERSTORM, "Thunderstorm", "Gökgürültülü Sağanak")
            18 -> Triple(WeatherCode.HEAVY_RAIN, "Rain", "Yağmurlu")
            19, 20, 21, 22, 23, 43, 44 -> Triple(WeatherCode.SNOW, "Snow", "Kar Yağışlı")
            24 -> Triple(WeatherCode.SLEET, "Ice", "Buzlanma")
            25, 26, 29 -> Triple(WeatherCode.SLEET, "Sleet", "Karla Karışık Yağmur")
            31 -> Triple(WeatherCode.CLOUDY, "Cold", "Soğuk")
            32 -> Triple(WeatherCode.WINDY, "Windy", "Rüzgarlı")
            else -> Triple(WeatherCode.PARTLY_CLOUDY, "Variable", "Değişken")
        }
    }
}
