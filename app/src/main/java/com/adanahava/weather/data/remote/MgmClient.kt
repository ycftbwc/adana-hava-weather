package com.adanahava.weather.data.remote

import com.adanahava.weather.data.AdanaPresets
import com.adanahava.weather.domain.model.AlertSeverity
import com.adanahava.weather.domain.model.ClimateNormals
import com.adanahava.weather.domain.model.DailyForecast
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.MgmStationMeta
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.WeatherAlert
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class MgmClient {

    private val mgmHeaders = mapOf(
        "Origin" to "https://www.mgm.gov.tr",
        "Referer" to "https://www.mgm.gov.tr/"
    )

    private val priorityDistricts = listOf(
        "Seyhan",
        "Çukurova",
        "Sarıçam",
        "Yüreğir",
        "Adana Şakirpaşa Havalimanı",
        "İncirlik Havalimanı",
        "Karaisalı",
        "Karataş",
        "Ceyhan",
        "Kozan",
        "İmamoğlu"
    )

    suspend fun fetchAdanaStations(): List<MgmStationMeta> {
        return try {
            val raw = HttpClientProvider.getString(
                url = "https://servis.mgm.gov.tr/web/merkezler/ililcesi?il=Adana",
                headers = mgmHeaders
            )
            val arr = HttpClientProvider.json.parseToJsonElement(raw).asArrayOrNull()
                ?: return AdanaPresets.fallbackMgmStations

            val parsed = arr.mapNotNull { elem ->
                val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                val merkezId = obj.intOrNull("merkezId") ?: return@mapNotNull null
                val districtName = obj.strOrNull("ilce")
                    ?: obj.strOrNull("ilceAdi")
                    ?: obj.strOrNull("merkezAdi")
                    ?: return@mapNotNull null
                val lat = obj.doubleOrNull("enlem") ?: return@mapNotNull null
                val lon = obj.doubleOrNull("boylam") ?: return@mapNotNull null
                val elev = obj.intOrNull("yukseklik") ?: 0
                val sondurumIstNo = obj.intOrNull("sondurumIstNo")
                val saatlikIstNo = obj.intOrNull("saatlikTahminIstNo") ?: obj.intOrNull("saatlikIstNo")
                val gunlukIstNo = obj.intOrNull("gunlukTahminIstNo") ?: obj.intOrNull("gunlukIstNo")

                MgmStationMeta(
                    merkezId = merkezId,
                    sondurumIstNo = sondurumIstNo,
                    saatlikIstNo = saatlikIstNo,
                    gunlukIstNo = gunlukIstNo,
                    districtName = districtName,
                    latitude = lat,
                    longitude = lon,
                    elevationMeters = elev
                )
            }
            parsed.ifEmpty { AdanaPresets.fallbackMgmStations }
        } catch (_: Exception) {
            AdanaPresets.fallbackMgmStations
        }
    }

    suspend fun fetchAllObservations(
        stations: List<MgmStationMeta>,
        targetLat: Double,
        targetLon: Double
    ): List<MgmStationObservation> = coroutineScope {
        val orderedStations = stations.sortedBy { station ->
            val idx = priorityDistricts.indexOfFirst {
                it.equals(station.districtName, ignoreCase = true)
            }
            if (idx >= 0) idx else Int.MAX_VALUE
        }

        orderedStations.map { station ->
            async {
                try {
                    val raw = HttpClientProvider.getString(
                        url = "https://servis.mgm.gov.tr/web/sondurumlar?merkezid=${station.merkezId}",
                        headers = mgmHeaders
                    )
                    val root = HttpClientProvider.json.parseToJsonElement(raw)
                    val obj = when (root) {
                        is JsonArray -> root.firstOrNull()?.asObjectOrNull()
                        is JsonObject -> root
                        else -> null
                    } ?: return@async null

                    val tempC = obj.doubleOrNull("sicaklik")
                    val feelsLikeC = obj.doubleOrNull("hissedilenSicaklik")
                    val humidityPct = obj.doubleOrNull("nem")
                    val windSpeedKmh = obj.doubleOrNull("ruzgarHiz")
                    val windDirDeg = obj.doubleOrNull("ruzgarYon")
                    val pressureActualHpa = obj.doubleOrNull("aktuelBasinc")
                    val pressureMslHpa = obj.doubleOrNull("denizeIndirgenmisBasinc")
                    val visibilityM = obj.doubleOrNull("gorus")
                    val cloudCoverOctas = obj.intOrNull("kapalilik")
                    val precipNowMm = obj.doubleOrNull("yagis00Now")
                    val precip10mMm = obj.doubleOrNull("yagis10Dk")
                    val precip1hMm = obj.doubleOrNull("yagis1Saat")
                    val precip6hMm = obj.doubleOrNull("yagis6Saat")
                    val precip12hMm = obj.doubleOrNull("yagis12Saat")
                    val precip24hMm = obj.doubleOrNull("yagis24Saat")
                    val hadiseCode = obj.strOrNull("hadiseKodu")
                    val observedAtIso = obj.strOrNull("veriZamani") ?: ""
                    val rawMetar = obj.strOrNull("rasatMetar")

                    val (weatherCode, condEn, condTr) = AdanaPresets.mapMgmHadiseCode(hadiseCode)
                    val dewPointC = computeMagnusDewPoint(tempC, humidityPct)
                    val distanceKm = haversineKm(targetLat, targetLon, station.latitude, station.longitude)

                    MgmStationObservation(
                        merkezId = station.merkezId,
                        stationNo = obj.intOrNull("istNo") ?: station.sondurumIstNo ?: station.merkezId,
                        districtName = station.districtName,
                        latitude = station.latitude,
                        longitude = station.longitude,
                        elevationMeters = station.elevationMeters,
                        observedAtIso = observedAtIso,
                        tempC = tempC,
                        feelsLikeC = feelsLikeC,
                        humidityPct = humidityPct,
                        dewPointC = dewPointC,
                        windSpeedKmh = windSpeedKmh,
                        windDirDeg = windDirDeg,
                        pressureActualHpa = pressureActualHpa,
                        pressureMslHpa = pressureMslHpa,
                        visibilityM = visibilityM,
                        cloudCoverOctas = cloudCoverOctas,
                        precipNowMm = precipNowMm,
                        precip10mMm = precip10mMm,
                        precip1hMm = precip1hMm,
                        precip6hMm = precip6hMm,
                        precip12hMm = precip12hMm,
                        precip24hMm = precip24hMm,
                        hadiseCode = hadiseCode,
                        weatherCode = weatherCode,
                        conditionTextEn = condEn,
                        conditionTextTr = condTr,
                        rawMetar = rawMetar,
                        distanceKm = distanceKm
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull().sortedBy { it.distanceKm }
    }

    suspend fun fetchHourlyForecast(istNo: Int = 17352): List<HourlyPoint> {
        return try {
            val raw = HttpClientProvider.getString(
                url = "https://servis.mgm.gov.tr/web/tahminler/saatlik?istno=$istNo",
                headers = mgmHeaders
            )
            val root = HttpClientProvider.json.parseToJsonElement(raw)
            val arr = when (root) {
                is JsonArray -> root
                is JsonObject -> root["tahmin"]?.asArrayOrNull() ?: return emptyList()
                else -> return emptyList()
            }

            arr.mapNotNull { elem ->
                val obj = elem.asObjectOrNull() ?: return@mapNotNull null
                val tarih = obj.strOrNull("tarih") ?: return@mapNotNull null
                val epochSec = try {
                    Instant.parse(tarih).epochSecond
                } catch (_: Exception) {
                    return@mapNotNull null
                }

                val hadise = obj.strOrNull("hadise")
                val (weatherCode, _, _) = AdanaPresets.mapMgmHadiseCode(hadise)

                HourlyPoint(
                    epochSeconds = epochSec,
                    isoTime = tarih,
                    tempC = obj.doubleOrNull("sicaklik"),
                    apparentTempC = obj.doubleOrNull("hissedilenSicaklik"),
                    humidityPct = obj.doubleOrNull("nem"),
                    windSpeedKmh = obj.doubleOrNull("ruzgarHizi"),
                    windGustsKmh = obj.doubleOrNull("maksimumRuzgarHizi"),
                    windDirDeg = obj.doubleOrNull("ruzgarYonu"),
                    weatherCode = weatherCode
                )
            }.sortedBy { it.epochSeconds }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchDailyForecast(istNo: Int = 90101): List<DailyForecast> {
        return try {
            val raw = HttpClientProvider.getString(
                url = "https://servis.mgm.gov.tr/web/tahminler/gunluk?istno=$istNo",
                headers = mgmHeaders
            )
            val root = HttpClientProvider.json.parseToJsonElement(raw)
            val obj = when (root) {
                is JsonArray -> root.firstOrNull()?.asObjectOrNull()
                is JsonObject -> root
                else -> null
            } ?: return emptyList()

            (0..5).mapNotNull { day ->
                val tarihRaw = obj.strOrNull("tarihGun$day") ?: return@mapNotNull null
                val dateIso = tarihRaw.take(10)
                if (dateIso.length < 10) return@mapNotNull null

                val minC = obj.doubleOrNull("enDusukGun$day")
                val maxC = obj.doubleOrNull("enYuksekGun$day")
                if (minC == null && maxC == null) return@mapNotNull null

                val resolvedMin = minC ?: maxC!!
                val resolvedMax = maxC ?: minC!!
                val hadise = obj.strOrNull("hadiseGun$day")
                val (weatherCode, condEn, condTr) = AdanaPresets.mapMgmHadiseCode(hadise)

                DailyForecast(
                    dateIso = dateIso,
                    weatherCode = weatherCode,
                    conditionTextEn = condEn,
                    conditionTextTr = condTr,
                    tempMaxC = resolvedMax,
                    tempMinC = resolvedMin,
                    apparentMaxC = null,
                    apparentMinC = null,
                    precipSumMm = 0.0,
                    precipHours = null,
                    precipProbMaxPct = null,
                    windMaxKmh = obj.doubleOrNull("ruzgarHizGun$day"),
                    windGustsMaxKmh = null,
                    windDirDeg = obj.doubleOrNull("ruzgarYonGun$day"),
                    uvMax = null,
                    sunriseIso = null,
                    sunsetIso = null,
                    daylightSeconds = null,
                    et0SumMm = null,
                    shortwaveRadSumMj = null,
                    mgmMinC = minC,
                    mgmMaxC = maxC
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchAlerts(stations: List<MgmStationMeta>): List<WeatherAlert> {
        val stationById = stations.associateBy { it.merkezId }
        val endpoints = listOf(
            "today" to "https://servis.mgm.gov.tr/web/meteoalarm/today",
            "tomorrow" to "https://servis.mgm.gov.tr/web/meteoalarm/tomorrow"
        )

        val collected = mutableListOf<WeatherAlert>()
        for ((dayTag, url) in endpoints) {
            try {
                val raw = HttpClientProvider.getString(url = url, headers = mgmHeaders)
                val root = HttpClientProvider.json.parseToJsonElement(raw)
                val items = when (root) {
                    is JsonArray -> root
                    is JsonObject -> root["alerts"]?.asArrayOrNull()
                        ?: root["data"]?.asArrayOrNull()
                        ?: JsonArray(listOf(root))
                    else -> continue
                }

                for (elem in items) {
                    val obj = elem.asObjectOrNull() ?: continue
                    val townsObj = obj["towns"]?.asObjectOrNull() ?: continue

                    val redIds = townsObj["red"]?.asIntList().orEmpty()
                    val orangeIds = townsObj["orange"]?.asIntList().orEmpty()
                    val yellowIds = townsObj["yellow"]?.asIntList().orEmpty()

                    val matchedRed = redIds.mapNotNull { stationById[it]?.districtName }
                    val matchedOrange = orangeIds.mapNotNull { stationById[it]?.districtName }
                    val matchedYellow = yellowIds.mapNotNull { stationById[it]?.districtName }

                    val (severity, colorHex, affected) = when {
                        matchedRed.isNotEmpty() -> Triple(AlertSeverity.EXTREME, 0xFFF94B65L, matchedRed)
                        matchedOrange.isNotEmpty() -> Triple(AlertSeverity.SEVERE, 0xFFFFC757L, matchedOrange)
                        matchedYellow.isNotEmpty() -> Triple(AlertSeverity.MODERATE, 0xFFFFF431L, matchedYellow)
                        else -> continue
                    }

                    val weatherType = obj.strOrNull("type")
                        ?: obj.strOrNull("phenomenon")
                        ?: obj.strOrNull("hadise")
                        ?: obj.strOrNull("code")
                        ?: "weather"
                    val headline = mapAlertHeadline(weatherType)
                    val description = obj.strOrNull("description")
                        ?: obj.strOrNull("aciklama")
                        ?: obj.strOrNull("message")
                        ?: "$headline advisory for Adana (${affected.distinct().joinToString(", ")})"
                    val startIso = obj.strOrNull("start") ?: obj.strOrNull("baslangic")
                    val endIso = obj.strOrNull("end") ?: obj.strOrNull("bitis")
                    val baseId = obj.strOrNull("id") ?: "${dayTag}_${weatherType.lowercase()}_${severity.name}"

                    collected.add(
                        WeatherAlert(
                            id = baseId,
                            title = headline,
                            description = description,
                            severity = severity,
                            startIso = startIso,
                            endIso = endIso,
                            source = "MGM MeteoAlarm",
                            colorHex = colorHex,
                            affectedDistricts = affected.distinct()
                        )
                    )
                }
            } catch (_: Exception) {
                // Ignore individual endpoint failure
            }
        }

        return collected.distinctBy { it.id }
    }

    suspend fun fetchNormals(merkezId: Int = 90101, month: Int, day: Int): ClimateNormals? {
        return try {
            val raw = HttpClientProvider.getString(
                url = "https://servis.mgm.gov.tr/web/ucdegerler?merkezid=$merkezId&ay=$month&gun=$day",
                headers = mgmHeaders
            )
            val root = HttpClientProvider.json.parseToJsonElement(raw)
            val obj = when (root) {
                is JsonArray -> root.firstOrNull()?.asObjectOrNull()
                is JsonObject -> root
                else -> null
            } ?: return null

            ClimateNormals(
                month = month,
                day = day,
                meanMaxC = obj.doubleOrNull("maxOrt"),
                meanMinC = obj.doubleOrNull("minOrt"),
                meanC = obj.doubleOrNull("ort"),
                recordMaxC = obj.doubleOrNull("max"),
                recordMinC = obj.doubleOrNull("min")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun mapAlertHeadline(code: String): String {
        return when (code.trim().lowercase()) {
            "wind" -> "Strong Wind Warning"
            "rain" -> "Heavy Rain Warning"
            "thunderstorm" -> "Thunderstorm Warning"
            "dust" -> "Dust / Sand Storm Warning"
            "hot" -> "Extreme Heat Warning"
            "cold" -> "Extreme Cold Warning"
            "fog" -> "Dense Fog Warning"
            "ice" -> "Icing / Frost Warning"
            "agricultural" -> "Agricultural Frost Warning"
            "snow" -> "Heavy Snow Warning"
            "avalanche" -> "Avalanche Warning"
            "snowmelt" -> "Snowmelt Flood Warning"
            else -> "MGM Weather Warning"
        }
    }

    private fun computeMagnusDewPoint(tempC: Double?, humidityPct: Double?): Double? {
        if (tempC == null || humidityPct == null || humidityPct <= 0.0) return null
        val a = 17.625
        val b = 243.04
        val alpha = ln(humidityPct / 100.0) + (a * tempC) / (b + tempC)
        return (b * alpha) / (a - alpha)
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    private fun JsonElement.asObjectOrNull(): JsonObject? =
        if (this is JsonObject) this else null

    private fun JsonElement.asArrayOrNull(): JsonArray? =
        if (this is JsonArray) this else null

    private fun JsonElement.asIntList(): List<Int> =
        if (this is JsonArray) {
            mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        } else {
            emptyList()
        }

    private fun JsonObject.strOrNull(key: String): String? {
        val elem = this[key] ?: return null
        if (elem is JsonNull) return null
        val prim = elem as? JsonPrimitive ?: return null
        return prim.content.takeIf { it.isNotBlank() && it != "null" && it != "-9999" }
    }

    private fun JsonObject.doubleOrNull(key: String): Double? {
        val elem = this[key] ?: return null
        if (elem is JsonNull) return null
        val v = (elem as? JsonPrimitive)?.doubleOrNull ?: return null
        return if (v <= -9998.0) null else v
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val elem = this[key] ?: return null
        if (elem is JsonNull) return null
        val v = (elem as? JsonPrimitive)?.intOrNull ?: return null
        return if (v <= -9998) null else v
    }
}
