package com.adanahava.weather.data.remote

import com.adanahava.weather.data.AdanaPresets
import com.adanahava.weather.domain.model.AirQualitySnapshot
import com.adanahava.weather.domain.model.DailyForecast
import com.adanahava.weather.domain.model.EnsemblePoint
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyAirPoint
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.WeatherCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class OpenMeteoBundle(
    val resolvedElevationM: Int,
    val perModelSeries: Map<ForecastSource, ModelHourlySeries>,
    val dailyForecasts: List<DailyForecast>
)

class OpenMeteoClient {

    private val zoneId: ZoneId = ZoneId.of("Europe/Istanbul")
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE.withZone(zoneId)
    private val isoDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm").withZone(zoneId)

    suspend fun fetchMultiModel(lat: Double, lon: Double, elevationMeters: Int = 0): OpenMeteoBundle = coroutineScope {
        val bestMatchHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation_probability", "precipitation", "rain", "showers", "weather_code",
            "pressure_msl", "surface_pressure", "cloud_cover", "cloud_cover_low", "cloud_cover_mid",
            "cloud_cover_high", "visibility", "evapotranspiration", "et0_fao_evapotranspiration",
            "vapour_pressure_deficit", "wind_speed_10m", "wind_speed_80m", "wind_speed_120m",
            "wind_direction_10m", "wind_gusts_10m", "uv_index", "uv_index_clear_sky", "is_day",
            "sunshine_duration", "shortwave_radiation", "direct_radiation", "diffuse_radiation",
            "cape", "lifted_index", "convective_inhibition", "freezing_level_height",
            "soil_temperature_0cm", "soil_temperature_6cm", "soil_moisture_0_to_1cm"
        ).joinToString(",")

        val bestMatchDaily = listOf(
            "weather_code", "temperature_2m_max", "temperature_2m_min",
            "apparent_temperature_max", "apparent_temperature_min", "sunrise", "sunset",
            "daylight_duration", "uv_index_max", "precipitation_sum", "precipitation_hours",
            "precipitation_probability_max", "wind_speed_10m_max", "wind_gusts_10m_max",
            "wind_direction_10m_dominant", "shortwave_radiation_sum", "et0_fao_evapotranspiration"
        ).joinToString(",")

        val ukmoHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation_probability", "precipitation", "weather_code", "pressure_msl",
            "cloud_cover", "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m"
        ).joinToString(",")

        val ecmwfHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation", "weather_code", "pressure_msl", "cloud_cover",
            "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m", "cape"
        ).joinToString(",")

        val aifsHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation", "weather_code", "pressure_msl", "cloud_cover",
            "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m"
        ).joinToString(",")

        val iconHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation_probability", "precipitation", "weather_code", "pressure_msl",
            "cloud_cover", "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m", "cape"
        ).joinToString(",")

        val arpegeHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation", "weather_code", "pressure_msl", "cloud_cover",
            "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m", "cape"
        ).joinToString(",")

        val jmaHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation_probability", "precipitation", "weather_code", "pressure_msl",
            "cloud_cover", "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m"
        ).joinToString(",")

        val gfsHourly = listOf(
            "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
            "precipitation_probability", "precipitation", "weather_code", "pressure_msl",
            "cloud_cover", "wind_speed_10m", "wind_direction_10m", "wind_gusts_10m", "cape", "uv_index"
        ).joinToString(",")

        val consensusDeferred = async {
            runCatching {
                val url = buildForecastUrl(
                    lat = lat,
                    lon = lon,
                    forecastDays = 14,
                    hourly = bestMatchHourly,
                    daily = bestMatchDaily,
                    model = "best_match",
                    elevationMeters = elevationMeters
                )
                val root = HttpClientProvider.json.parseToJsonElement(HttpClientProvider.getString(url)).jsonObject
                val elevation = root.doubleOrNull("elevation")?.roundToInt()
                val series = parseHourlySeries(root, ForecastSource.CONSENSUS, "best_match", elevation)
                val daily = parseDailyForecasts(root)
                Triple(elevation, series, daily)
            }.getOrNull()
        }

        val ukmoDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 7,
                hourly = ukmoHourly,
                model = "ukmo_global_deterministic_10km",
                source = ForecastSource.UKMO_10KM,
                elevationMeters = elevationMeters
            )
        }

        val iconDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 6,
                hourly = iconHourly,
                model = "icon_eu",
                source = ForecastSource.DWD_ICON,
                elevationMeters = elevationMeters
            )
        }

        val arpegeDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 5,
                hourly = arpegeHourly,
                model = "meteofrance_arpege_europe",
                source = ForecastSource.METEO_FRANCE,
                elevationMeters = elevationMeters
            )
        }

        val aifsDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 10,
                hourly = aifsHourly,
                model = "ecmwf_aifs025_single",
                source = ForecastSource.ECMWF_AIFS,
                elevationMeters = elevationMeters
            )
        }

        val ecmwfDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 10,
                hourly = ecmwfHourly,
                model = "ecmwf_ifs",
                source = ForecastSource.ECMWF_IFS,
                elevationMeters = elevationMeters
            )
        }

        val jmaDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 10,
                hourly = jmaHourly,
                model = "jma_seamless",
                source = ForecastSource.JMA,
                elevationMeters = elevationMeters
            )
        }

        val gfsDeferred = async {
            fetchModelSeries(
                lat = lat,
                lon = lon,
                forecastDays = 14,
                hourly = gfsHourly,
                model = "gfs_seamless",
                source = ForecastSource.NOAA_GFS,
                elevationMeters = elevationMeters
            )
        }

        val consensusResult = consensusDeferred.await()
        val perModel = linkedMapOf<ForecastSource, ModelHourlySeries>()
        consensusResult?.second?.let { perModel[ForecastSource.CONSENSUS] = it }
        ukmoDeferred.await()?.let { perModel[ForecastSource.UKMO_10KM] = it }
        iconDeferred.await()?.let { perModel[ForecastSource.DWD_ICON] = it }
        arpegeDeferred.await()?.let { perModel[ForecastSource.METEO_FRANCE] = it }
        aifsDeferred.await()?.let { perModel[ForecastSource.ECMWF_AIFS] = it }
        ecmwfDeferred.await()?.let { perModel[ForecastSource.ECMWF_IFS] = it }
        jmaDeferred.await()?.let { perModel[ForecastSource.JMA] = it }
        gfsDeferred.await()?.let { perModel[ForecastSource.NOAA_GFS] = it }

        val resolvedElevation = consensusResult?.first
            ?: perModel.values.firstNotNullOfOrNull { it.elevationM }
            ?: 0

        OpenMeteoBundle(
            resolvedElevationM = resolvedElevation,
            perModelSeries = perModel,
            dailyForecasts = consensusResult?.third.orEmpty()
        )
    }

    suspend fun fetchAirQuality(lat: Double, lon: Double): AirQualitySnapshot? = runCatching {
        val hourlyVars = listOf(
            "european_aqi", "us_aqi", "pm2_5", "pm10", "dust", "ozone",
            "nitrogen_dioxide", "sulphur_dioxide", "carbon_monoxide", "ammonia", "uv_index",
            "olive_pollen", "grass_pollen", "birch_pollen", "mugwort_pollen",
            "ragweed_pollen", "alder_pollen"
        ).joinToString(",")

        val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=$lat&longitude=$lon&timezone=Europe%2FIstanbul&timeformat=unixtime" +
            "&forecast_days=5&hourly=$hourlyVars"

        val root = HttpClientProvider.json.parseToJsonElement(HttpClientProvider.getString(url)).jsonObject
        val hourly = root["hourly"]?.jsonObject ?: return@runCatching null
        val times = hourly["time"]?.jsonArray ?: return@runCatching null
        if (times.isEmpty()) return@runCatching null

        val eaqi = hourly.array("european_aqi")
        val usAqi = hourly.array("us_aqi")
        val pm25 = hourly.array("pm2_5")
        val pm10 = hourly.array("pm10")
        val dust = hourly.array("dust")
        val ozone = hourly.array("ozone")
        val no2 = hourly.array("nitrogen_dioxide")
        val so2 = hourly.array("sulphur_dioxide")
        val co = hourly.array("carbon_monoxide")
        val nh3 = hourly.array("ammonia")
        val uv = hourly.array("uv_index")
        val olive = hourly.array("olive_pollen")
        val grass = hourly.array("grass_pollen")
        val birch = hourly.array("birch_pollen")
        val mugwort = hourly.array("mugwort_pollen")
        val ragweed = hourly.array("ragweed_pollen")
        val alder = hourly.array("alder_pollen")

        val nowEpoch = Instant.now().epochSecond
        var currentIdx = 0
        var bestDiff = Long.MAX_VALUE
        val hourlyPoints = ArrayList<HourlyAirPoint>(times.size)

        for (i in times.indices) {
            val epoch = times.longAt(i) ?: continue
            val diff = kotlin.math.abs(epoch - nowEpoch)
            if (diff < bestDiff) {
                bestDiff = diff
                currentIdx = i
            }
            hourlyPoints.add(
                HourlyAirPoint(
                    epochSeconds = epoch,
                    europeanAqi = eaqi.intAt(i),
                    pm25 = pm25.doubleAt(i),
                    pm10 = pm10.doubleAt(i),
                    dustUgM3 = dust.doubleAt(i),
                    ozone = ozone.doubleAt(i),
                    uvIndex = uv.doubleAt(i)
                )
            )
        }

        val currentEpoch = times.longAt(currentIdx) ?: nowEpoch
        AirQualitySnapshot(
            observedAtIso = formatIsoDateTime(currentEpoch),
            europeanAqi = eaqi.intAt(currentIdx),
            usAqi = usAqi.intAt(currentIdx),
            pm25 = pm25.doubleAt(currentIdx),
            pm10 = pm10.doubleAt(currentIdx),
            dustUgM3 = dust.doubleAt(currentIdx),
            ozone = ozone.doubleAt(currentIdx),
            no2 = no2.doubleAt(currentIdx),
            so2 = so2.doubleAt(currentIdx),
            co = co.doubleAt(currentIdx),
            nh3 = nh3.doubleAt(currentIdx),
            uvIndex = uv.doubleAt(currentIdx),
            olivePollen = olive.doubleAt(currentIdx),
            grassPollen = grass.doubleAt(currentIdx),
            birchPollen = birch.doubleAt(currentIdx),
            mugwortPollen = mugwort.doubleAt(currentIdx),
            ragweedPollen = ragweed.doubleAt(currentIdx),
            alderPollen = alder.doubleAt(currentIdx),
            hourlyPoints = hourlyPoints
        )
    }.getOrNull()

    suspend fun fetchEnsemble(lat: Double, lon: Double): List<EnsemblePoint> = runCatching {
        val url = "https://ensemble-api.open-meteo.com/v1/ensemble" +
            "?latitude=$lat&longitude=$lon&timezone=Europe%2FIstanbul&timeformat=unixtime" +
            "&forecast_days=10&models=icon_seamless&hourly=temperature_2m,precipitation"

        val root = HttpClientProvider.json.parseToJsonElement(HttpClientProvider.getString(url)).jsonObject
        val hourly = root["hourly"]?.jsonObject ?: return@runCatching emptyList()
        val times = hourly["time"]?.jsonArray ?: return@runCatching emptyList()

        val tempArrays = hourly.entries
            .filter { it.key.startsWith("temperature_2m") }
            .mapNotNull { it.value as? JsonArray }
        val precipArrays = hourly.entries
            .filter { it.key.startsWith("precipitation") }
            .mapNotNull { it.value as? JsonArray }

        if (times.isEmpty() || tempArrays.isEmpty()) return@runCatching emptyList()

        val result = ArrayList<EnsemblePoint>(times.size)
        for (i in times.indices) {
            val epoch = times.longAt(i) ?: continue
            val temps = tempArrays.mapNotNull { it.doubleAt(i) }.sorted()
            if (temps.isEmpty()) continue
            val precips = precipArrays.mapNotNull { it.doubleAt(i) }.sorted()

            result.add(
                EnsemblePoint(
                    epochSeconds = epoch,
                    tempP10 = percentile(temps, 0.10),
                    tempP50 = percentile(temps, 0.50),
                    tempP90 = percentile(temps, 0.90),
                    precipP10 = if (precips.isEmpty()) 0.0 else percentile(precips, 0.10),
                    precipP50 = if (precips.isEmpty()) 0.0 else percentile(precips, 0.50),
                    precipP90 = if (precips.isEmpty()) 0.0 else percentile(precips, 0.90)
                )
            )
        }
        result
    }.getOrDefault(emptyList())

    suspend fun searchLocations(query: String): List<SavedLocation> = runCatching {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runCatching emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=10&language=en&format=json"

        val root = HttpClientProvider.json.parseToJsonElement(HttpClientProvider.getString(url)).jsonObject
        val results = root["results"]?.jsonArray ?: return@runCatching emptyList()

        results.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj.longOrNull("id")?.toString() ?: return@mapNotNull null
            val name = obj.stringOrNull("name") ?: return@mapNotNull null
            val lat = obj.doubleOrNull("latitude") ?: return@mapNotNull null
            val lon = obj.doubleOrNull("longitude") ?: return@mapNotNull null
            val elevation = obj.doubleOrNull("elevation")?.roundToInt() ?: 0
            val admin2 = obj.stringOrNull("admin2").orEmpty()
            val admin1 = obj.stringOrNull("admin1").orEmpty()
            val country = obj.stringOrNull("country").orEmpty()
            val district = listOf(admin2, admin1, country).filter { it.isNotBlank() }.joinToString(", ")

            SavedLocation(
                id = "om_$id",
                name = name,
                district = district.ifBlank { name },
                latitude = lat,
                longitude = lon,
                elevationMeters = elevation
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun fetchModelSeries(
        lat: Double,
        lon: Double,
        forecastDays: Int,
        hourly: String,
        model: String,
        source: ForecastSource,
        elevationMeters: Int = 0
    ): ModelHourlySeries? = runCatching {
        val url = buildForecastUrl(
            lat = lat,
            lon = lon,
            forecastDays = forecastDays,
            hourly = hourly,
            daily = null,
            model = model,
            elevationMeters = elevationMeters
        )
        val root = HttpClientProvider.json.parseToJsonElement(HttpClientProvider.getString(url)).jsonObject
        val elevation = root.doubleOrNull("elevation")?.roundToInt()
        parseHourlySeries(root, source, model, elevation)
    }.getOrNull()

    private fun buildForecastUrl(
        lat: Double,
        lon: Double,
        forecastDays: Int,
        hourly: String,
        daily: String?,
        model: String,
        elevationMeters: Int = 0
    ): String {
        val sb = StringBuilder("https://api.open-meteo.com/v1/forecast")
            .append("?latitude=").append(lat)
            .append("&longitude=").append(lon)
            .append("&timezone=Europe%2FIstanbul")
            .append("&timeformat=unixtime")
            .append("&forecast_days=").append(forecastDays)
            .append("&hourly=").append(hourly)
        if (!daily.isNullOrBlank()) {
            sb.append("&daily=").append(daily)
        }
        if (elevationMeters > 0) {
            sb.append("&elevation=").append(elevationMeters)
        }
        sb.append("&models=").append(model)
        return sb.toString()
    }

    private fun parseHourlySeries(
        root: JsonObject,
        source: ForecastSource,
        modelRunInfo: String,
        elevationM: Int?
    ): ModelHourlySeries? {
        val hourly = root["hourly"]?.jsonObject ?: return null
        val times = hourly["time"]?.jsonArray ?: return null
        if (times.isEmpty()) return null

        val temp = hourly.array("temperature_2m")
        val rh = hourly.array("relative_humidity_2m")
        val dew = hourly.array("dew_point_2m")
        val apparent = hourly.array("apparent_temperature")
        val precipProb = hourly.array("precipitation_probability")
        val precip = hourly.array("precipitation")
        val rain = hourly.array("rain")
        val showers = hourly.array("showers")
        val wmo = hourly.array("weather_code")
        val pMsl = hourly.array("pressure_msl")
        val pSurf = hourly.array("surface_pressure")
        val cloud = hourly.array("cloud_cover")
        val cloudLow = hourly.array("cloud_cover_low")
        val cloudMid = hourly.array("cloud_cover_mid")
        val cloudHigh = hourly.array("cloud_cover_high")
        val vis = hourly.array("visibility")
        val et0 = hourly.array("et0_fao_evapotranspiration") ?: hourly.array("evapotranspiration")
        val vpd = hourly.array("vapour_pressure_deficit")
        val wind10 = hourly.array("wind_speed_10m")
        val wind80 = hourly.array("wind_speed_80m")
        val wind120 = hourly.array("wind_speed_120m")
        val windDir = hourly.array("wind_direction_10m")
        val gusts = hourly.array("wind_gusts_10m")
        val uv = hourly.array("uv_index")
        val uvClear = hourly.array("uv_index_clear_sky")
        val isDay = hourly.array("is_day")
        val sunshine = hourly.array("sunshine_duration")
        val swRad = hourly.array("shortwave_radiation")
        val dirRad = hourly.array("direct_radiation")
        val diffRad = hourly.array("diffuse_radiation")
        val cape = hourly.array("cape")
        val li = hourly.array("lifted_index")
        val cin = hourly.array("convective_inhibition")
        val freeze = hourly.array("freezing_level_height")
        val soil0 = hourly.array("soil_temperature_0cm")
        val soil6 = hourly.array("soil_temperature_6cm")
        val soilMoist = hourly.array("soil_moisture_0_to_1cm")

        val points = ArrayList<HourlyPoint>(times.size)
        for (i in times.indices) {
            val epoch = times.longAt(i) ?: continue
            val code = AdanaPresets.mapWmoCode(wmo.intAt(i)).first
            points.add(
                HourlyPoint(
                    epochSeconds = epoch,
                    isoTime = formatIsoDateTime(epoch),
                    tempC = temp.doubleAt(i),
                    apparentTempC = apparent.doubleAt(i),
                    dewPointC = dew.doubleAt(i),
                    humidityPct = rh.doubleAt(i),
                    precipMm = precip.doubleAt(i),
                    rainMm = rain.doubleAt(i),
                    showersMm = showers.doubleAt(i),
                    precipProbPct = precipProb.doubleAt(i),
                    windSpeedKmh = wind10.doubleAt(i),
                    windGustsKmh = gusts.doubleAt(i),
                    windDirDeg = windDir.doubleAt(i),
                    wind80mKmh = wind80.doubleAt(i),
                    wind120mKmh = wind120.doubleAt(i),
                    pressureMslHpa = pMsl.doubleAt(i),
                    surfacePressureHpa = pSurf.doubleAt(i),
                    cloudCoverPct = cloud.doubleAt(i),
                    cloudLowPct = cloudLow.doubleAt(i),
                    cloudMidPct = cloudMid.doubleAt(i),
                    cloudHighPct = cloudHigh.doubleAt(i),
                    visibilityM = vis.doubleAt(i),
                    uvIndex = uv.doubleAt(i),
                    uvClearSky = uvClear.doubleAt(i),
                    shortwaveRadWm2 = swRad.doubleAt(i),
                    directRadWm2 = dirRad.doubleAt(i),
                    diffuseRadWm2 = diffRad.doubleAt(i),
                    sunshineSec = sunshine.doubleAt(i),
                    capeJkg = cape.doubleAt(i),
                    liftedIndex = li.doubleAt(i),
                    cinJkg = cin.doubleAt(i),
                    freezingLevelM = freeze.doubleAt(i),
                    vpdKpa = vpd.doubleAt(i),
                    et0Mm = et0.doubleAt(i),
                    soilTemp0cm = soil0.doubleAt(i),
                    soilTemp6cm = soil6.doubleAt(i),
                    soilMoisture0to1 = soilMoist.doubleAt(i),
                    weatherCode = code,
                    isDay = (isDay.intAt(i) ?: 1) == 1
                )
            )
        }

        val trimmedPoints = points.dropLastWhile {
            it.tempC == null && it.precipMm == null && it.windSpeedKmh == null
        }

        return ModelHourlySeries(
            source = source,
            modelRunInfo = modelRunInfo,
            elevationM = elevationM,
            points = trimmedPoints
        )
    }

    private fun parseDailyForecasts(root: JsonObject): List<DailyForecast> {
        val daily = root["daily"]?.jsonObject ?: return emptyList()
        val times = daily["time"]?.jsonArray ?: return emptyList()
        if (times.isEmpty()) return emptyList()

        val wmo = daily.array("weather_code")
        val tMax = daily.array("temperature_2m_max")
        val tMin = daily.array("temperature_2m_min")
        val appMax = daily.array("apparent_temperature_max")
        val appMin = daily.array("apparent_temperature_min")
        val sunrise = daily.array("sunrise")
        val sunset = daily.array("sunset")
        val daylight = daily.array("daylight_duration")
        val uvMax = daily.array("uv_index_max")
        val precipSum = daily.array("precipitation_sum")
        val precipHours = daily.array("precipitation_hours")
        val precipProb = daily.array("precipitation_probability_max")
        val windMax = daily.array("wind_speed_10m_max")
        val gustsMax = daily.array("wind_gusts_10m_max")
        val windDir = daily.array("wind_direction_10m_dominant")
        val swSum = daily.array("shortwave_radiation_sum")
        val et0Sum = daily.array("et0_fao_evapotranspiration")

        val list = ArrayList<DailyForecast>(times.size)
        for (i in times.indices) {
            val epoch = times.longAt(i) ?: continue
            val maxC = tMax.doubleAt(i) ?: continue
            val minC = tMin.doubleAt(i) ?: continue
            val (code, textEn, textTr) = AdanaPresets.mapWmoCode(wmo.intAt(i))
            val sunriseEpoch = sunrise.longAt(i)
            val sunsetEpoch = sunset.longAt(i)

            list.add(
                DailyForecast(
                    dateIso = formatIsoDate(epoch),
                    weatherCode = code,
                    conditionTextEn = textEn,
                    conditionTextTr = textTr,
                    tempMaxC = maxC,
                    tempMinC = minC,
                    apparentMaxC = appMax.doubleAt(i),
                    apparentMinC = appMin.doubleAt(i),
                    precipSumMm = precipSum.doubleAt(i) ?: 0.0,
                    precipHours = precipHours.doubleAt(i),
                    precipProbMaxPct = precipProb.intAt(i),
                    windMaxKmh = windMax.doubleAt(i),
                    windGustsMaxKmh = gustsMax.doubleAt(i),
                    windDirDeg = windDir.doubleAt(i),
                    uvMax = uvMax.doubleAt(i),
                    sunriseIso = sunriseEpoch?.let { formatIsoDateTime(it) },
                    sunsetIso = sunsetEpoch?.let { formatIsoDateTime(it) },
                    daylightSeconds = daylight.doubleAt(i),
                    et0SumMm = et0Sum.doubleAt(i),
                    shortwaveRadSumMj = swSum.doubleAt(i)
                )
            )
        }
        return list
    }

    private fun formatIsoDate(epochSeconds: Long): String =
        isoDateFormatter.format(Instant.ofEpochSecond(epochSeconds))

    private fun formatIsoDateTime(epochSeconds: Long): String =
        isoDateTimeFormatter.format(Instant.ofEpochSecond(epochSeconds))

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted[0]
        val index = p * (sorted.size - 1)
        val lower = floor(index).toInt()
        val upper = ceil(index).toInt()
        if (lower == upper) return sorted[lower]
        val fraction = index - lower
        return sorted[lower] + (sorted[upper] - sorted[lower]) * fraction
    }

    private fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.doubleOrNull(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.longOrNull(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonArray?.doubleAt(index: Int): Double? =
        (this?.getOrNull(index) as? JsonPrimitive)?.doubleOrNull

    private fun JsonArray?.intAt(index: Int): Int? =
        (this?.getOrNull(index) as? JsonPrimitive)?.intOrNull

    private fun JsonArray?.longAt(index: Int): Long? =
        (this?.getOrNull(index) as? JsonPrimitive)?.longOrNull
}
