package com.adanahava.weather.data.remote

import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ChatMessage
import com.adanahava.weather.domain.model.ChatRole
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

class GeminiWeatherAgent {

    fun buildWeatherContextPrompt(
        report: HybridMicroclimateReport,
        language: AppLanguage
    ): String = buildString {
        val loc = report.location
        val cur = report.blendedCurrent
        val isTr = language == AppLanguage.TR

        appendLine("=== ADANA HAVA LIVE METEOROLOGICAL BRIEFING ===")
        appendLine("Location: ${loc.name} (${loc.district}) | Lat: ${fmt(loc.latitude, 4)}, Lon: ${fmt(loc.longitude, 4)} | Elev: ${report.resolvedElevationM}m (station-blended elev: ${cur.elevationUsedM}m)")
        appendLine("Hybrid Current: ${fmt(cur.tempC, 1)}°C (Feels ${fmt(cur.feelsLikeC, 1)}°C, DewPt ${fmt(cur.dewPointC, 1)}°C), RH ${fmt(cur.humidityPct, 0)}%, Wind ${fmt(cur.windSpeedKmh, 1)} km/h @ ${fmt(cur.windDirDeg, 0)}° (Gusts ${fmtOpt(cur.windGustsKmh, 1)} km/h)")
        appendLine("Pressure: MSL ${fmtOpt(cur.pressureMslHpa, 1)} hPa | Cloud ${cur.cloudCoverPct ?: "-"}% | Precip now ${fmt(cur.precipNowMm, 1)}mm, 1h ${fmt(cur.precip1hMm, 1)}mm, 24h ${fmt(cur.precip24hMm, 1)}mm | UV ${fmtOpt(cur.uvIndex, 1)} | VPD ${fmtOpt(cur.vpdKpa, 2)} kPa")
        appendLine("Condition: ${if (isTr) cur.conditionTextTr else cur.conditionTextEn} | Observed: ${cur.observedAtIso}")
        appendLine("Microclimate Physics: Weights=[${cur.stationWeightsSummary}], LapseRate=${fmt(cur.lapseRateAppliedCPer100m, 2)}°C/100m, Inversion=${cur.inversionDetected}, StationSpread=${fmt(cur.stationSpreadC, 1)}°C, MGM BiasCorr=${fmt(report.mgmBiasCorrectionC, 2)}°C")

        if (report.allAdanaStations.isNotEmpty()) {
            appendLine()
            appendLine("--- LIVE MGM STATION NETWORK (${report.allAdanaStations.size} stations) ---")
            report.allAdanaStations.forEach { st ->
                appendLine(
                    "${st.districtName} (${st.elevationMeters}m, ${fmt(st.distanceKm, 1)}km, w=${fmt(st.weight, 2)}): " +
                        "T=${fmtOpt(st.tempC, 1)}°C, RH=${fmtOpt(st.humidityPct, 0)}%, " +
                        "Wind=${fmtOpt(st.windSpeedKmh, 1)}km/h@${fmtOpt(st.windDirDeg, 0)}°, " +
                        "Precip1h=${fmtOpt(st.precip1hMm, 1)}mm/24h=${fmtOpt(st.precip24hMm, 1)}mm, " +
                        "P=${fmtOpt(st.pressureMslHpa, 1)}hPa"
                )
            }
        }

        appendLine()
        appendLine("--- MULTI-MODEL COMPARISON (+6h, +12h, +24h, +48h) | Agreement: ${report.modelAgreementScore}% ---")
        if (report.modelSkillScores.isNotEmpty()) {
            val ranked = report.modelSkillScores.values.sortedByDescending { it.adaptiveWeightPct }
            val skillSummary = ranked.joinToString(" | ") { info ->
                val errStr = info.liveTempErrorC?.let { err ->
                    val sign = if (err >= 0) "+" else ""
                    ", live err ${sign}${fmt(err, 1)}°C"
                } ?: ""
                "${info.source.shortLabel}: ${info.adaptiveWeightPct}% wt, skill ${info.liveSkillScore}/100$errStr"
            }
            appendLine("Adaptive Skill Ranking: $skillSummary")
        }
        val models = listOf(
            ForecastSource.UKMO_10KM,
            ForecastSource.DWD_ICON,
            ForecastSource.METEO_FRANCE,
            ForecastSource.ECMWF_AIFS,
            ForecastSource.ECMWF_IFS,
            ForecastSource.JMA,
            ForecastSource.ACCUWEATHER,
            ForecastSource.MGM,
            ForecastSource.MET_NORWAY,
            ForecastSource.NOAA_GFS
        )
        val offsets = listOf(6, 12, 24, 48)
        models.forEach { src ->
            val series = report.perModelHourly[src]
            if (series != null && series.points.isNotEmpty()) {
                val baseEpoch = report.consensusHourly.firstOrNull()?.epochSeconds ?: series.points.first().epochSeconds
                val summary = offsets.joinToString(" | ") { h ->
                    val target = baseEpoch + h * 3600L
                    val pt = series.points.minByOrNull { kotlin.math.abs(it.epochSeconds - target) }
                    if (pt != null) {
                        "+${h}h: ${fmtOpt(pt.tempC, 1)}°C/${fmtOpt(pt.precipMm, 1)}mm/${fmtOpt(pt.windSpeedKmh, 0)}kmh"
                    } else {
                        "+${h}h: N/A"
                    }
                }
                appendLine("${src.shortLabel}: $summary")
            }
        }

        if (report.ensembleBand.isNotEmpty()) {
            val baseEpoch = report.ensembleBand.first().epochSeconds
            val ensSummary = offsets.joinToString(" | ") { h ->
                val target = baseEpoch + h * 3600L
                val pt = report.ensembleBand.minByOrNull { kotlin.math.abs(it.epochSeconds - target) }
                if (pt != null) {
                    "+${h}h T[P10=${fmt(pt.tempP10, 1)},P50=${fmt(pt.tempP50, 1)},P90=${fmt(pt.tempP90, 1)}]°C P[P10=${fmt(pt.precipP10, 1)},P90=${fmt(pt.precipP90, 1)}]mm"
                } else {
                    "+${h}h N/A"
                }
            }
            appendLine("Ensemble P10-P90: $ensSummary")
        }

        if (report.dailyForecasts.isNotEmpty()) {
            appendLine()
            appendLine("--- NEXT 10 DAYS DAILY SUMMARY ---")
            report.dailyForecasts.take(10).forEach { d ->
                val cond = if (isTr) d.conditionTextTr else d.conditionTextEn
                appendLine("${d.dateIso}: ${fmt(d.tempMinC, 1)}..${fmt(d.tempMaxC, 1)}°C, $cond, Precip=${fmt(d.precipSumMm, 1)}mm (${d.precipProbMaxPct ?: "-"}%), WindMax=${fmtOpt(d.windMaxKmh, 0)}km/h, UV=${fmtOpt(d.uvMax, 1)}, Agree=${d.modelAgreementPct}%")
            }
        }

        if (report.aviationReports.isNotEmpty()) {
            appendLine()
            appendLine("--- AVIATION METAR & TAF ---")
            report.aviationReports.forEach { av ->
                appendLine("${av.icao} (${av.stationName}) [${av.flightCategory ?: "-"}]: METAR: ${av.rawMetar}")
                if (!av.rawTaf.isNullOrBlank()) {
                    appendLine("  TAF: ${av.rawTaf}")
                }
            }
        }

        report.airQuality?.let { aq ->
            appendLine()
            appendLine("--- AIR QUALITY & POLLEN ---")
            appendLine("EU AQI=${aq.europeanAqi ?: "-"}, PM2.5=${fmtOpt(aq.pm25, 1)}µg/m³, PM10=${fmtOpt(aq.pm10, 1)}µg/m³, SaharanDust=${fmtOpt(aq.dustUgM3, 1)}µg/m³, O3=${fmtOpt(aq.ozone, 1)}µg/m³")
            appendLine("Pollen: Olive=${fmtOpt(aq.olivePollen, 1)}, Grass=${fmtOpt(aq.grassPollen, 1)}, Birch=${fmtOpt(aq.birchPollen, 1)}, Mugwort=${fmtOpt(aq.mugwortPollen, 1)}, Ragweed=${fmtOpt(aq.ragweedPollen, 1)}, Alder=${fmtOpt(aq.alderPollen, 1)}")
        }

        report.normals?.let { n ->
            appendLine()
            appendLine("--- CLIMATE NORMALS (${n.month}/${n.day}) ---")
            appendLine("Mean=${fmtOpt(n.meanC, 1)}°C, MeanMax=${fmtOpt(n.meanMaxC, 1)}°C, MeanMin=${fmtOpt(n.meanMinC, 1)}°C, RecordMax=${fmtOpt(n.recordMaxC, 1)}°C, RecordMin=${fmtOpt(n.recordMinC, 1)}°C")
        }
    }

    suspend fun askWeatherAgent(
        apiKey: String,
        model: String,
        userQuestion: String,
        history: List<ChatMessage>,
        report: HybridMicroclimateReport?,
        language: AppLanguage
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    if (language == AppLanguage.TR) {
                        "Gemini API anahtarı boş. Lütfen Ayarlar'dan geçerli bir API anahtarı girin."
                    } else {
                        "Gemini API key is empty. Please enter a valid API key in Settings."
                    }
                )
            )
        }

        val trimmedModel = model.trim().ifEmpty { "gemini-3.5-flash-lite" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$trimmedModel:generateContent?key=$trimmedKey"

        val systemText = buildString {
            append("You are Adana Hava's expert Mediterranean & Çukurova meteorologist. ")
            append("You deeply understand Adana's microclimates: Seyhan alluvial plain urban heat island, ")
            append("Çukurova elevated dam/Seyhan Reservoir lake breeze, Sarıçam foothills, ")
            append("Taurus Mountain orographic lift/foehn effects, convective thunderstorms, and Saharan dust transport. ")
            append("Give concise, actionable, data-backed answers citing the live stations, models, and aviation/AQI data when relevant. ")
            append(
                if (language == AppLanguage.TR) {
                    "Respond in natural, clear Turkish."
                } else {
                    "Respond in natural, clear English."
                }
            )
        }

        val contentsArray = buildJsonArray {
            history.filter { !it.isError && it.text.isNotBlank() }.forEach { msg ->
                val role = if (msg.role == ChatRole.USER) "user" else "model"
                add(
                    buildJsonObject {
                        put("role", role)
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.text) })
                        })
                    }
                )
            }

            val finalUserPrompt = buildString {
                if (report != null) {
                    appendLine(buildWeatherContextPrompt(report, language))
                    appendLine()
                }
                append("User Question: ")
                append(userQuestion.trim())
            }

            add(
                buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", finalUserPrompt) })
                    })
                }
            )
        }

        val requestBody = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemText) })
                })
            })
            put("contents", contentsArray)
            put("generationConfig", buildJsonObject {
                put("temperature", 0.4)
                put("maxOutputTokens", 1500)
            })
        }.toString()

        return try {
            val responseText = HttpClientProvider.postJson(url, requestBody)
            val root = HttpClientProvider.json.parseToJsonElement(responseText).jsonObject

            root["error"]?.let { errEl ->
                val errMsg = extractErrorMessage(errEl)
                return Result.failure(Exception(formatUserError(errMsg, language)))
            }

            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
            val parts = firstCandidate?.get("content")?.jsonObject?.get("parts")?.jsonArray
            val text = parts
                ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                ?.joinToString("")
                ?.trim()

            if (text.isNullOrEmpty()) {
                val finishReason = firstCandidate?.get("finishReason")?.jsonPrimitive?.content
                val fallback = if (language == AppLanguage.TR) {
                    "Gemini yanıtı boş döndü${finishReason?.let { " ($it)" } ?: ""}."
                } else {
                    "Gemini returned an empty response${finishReason?.let { " ($it)" } ?: ""}."
                }
                Result.failure(Exception(fallback))
            } else {
                Result.success(text)
            }
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            val parsedApiError = tryParseErrorFromException(rawMsg)
            Result.failure(Exception(formatUserError(parsedApiError ?: rawMsg, language), e))
        }
    }

    fun suggestedPrompts(language: AppLanguage): List<String> = if (language == AppLanguage.TR) {
        listOf(
            "Seyhan ovası ile Çukurova/Barajyolu arasındaki güncel sıcaklık ve nem farkı nedir?",
            "Bu gece yağmur ihtimali nedir ve modeller (MGM, ECMWF, ICON, GFS) nerede ayrışıyor?",
            "Rüzgar, Sahra tozu ve polen durumuna göre bugün araba yıkanır mı / dışarı çıkılır mı?",
            "LTAF Şakirpaşa ve LTAG İncirlik METAR/TAF raporları ile Toroslar çevresinde hava nasıl?",
            "Bu hafta sonu Adana ve çevresinde plan yapmak için en uygun gün ve saatler hangileri?"
        )
    } else {
        listOf(
            "What is the current hybrid microclimate difference between Seyhan plain and Çukurova/Barajyolu?",
            "What is tonight's rain chance and where do MGM, ECMWF, ICON, and GFS disagree?",
            "Based on wind, Saharan dust, and pollen, is today good for washing my car or outdoor sports?",
            "How do LTAF Şakirpaşa and LTAG İncirlik METAR/TAF look, and what's happening near the Taurus Mountains?",
            "Which day and hours this weekend are best for outdoor planning in Adana?"
        )
    }

    private fun tryParseErrorFromException(rawMessage: String): String? {
        val jsonStart = rawMessage.indexOf('{')
        if (jsonStart < 0) return null
        val jsonPart = rawMessage.substring(jsonStart)
        return try {
            val obj = HttpClientProvider.json.parseToJsonElement(jsonPart).jsonObject
            obj["error"]?.let { extractErrorMessage(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractErrorMessage(errorElement: JsonElement): String {
        val obj = errorElement as? JsonObject ?: return errorElement.toString()
        val msg = (obj["message"] as? JsonPrimitive)?.content
        val status = (obj["status"] as? JsonPrimitive)?.content
        return listOfNotNull(msg, status?.let { "[$it]" }).joinToString(" ").ifBlank { obj.toString() }
    }

    private fun formatUserError(raw: String, language: AppLanguage): String {
        val lower = raw.lowercase(Locale.US)
        val isTr = language == AppLanguage.TR
        return when {
            "api key" in lower || "api_key" in lower || "invalid_argument" in lower || "401" in lower || "403" in lower -> {
                if (isTr) {
                    "Gemini API anahtarı geçersiz veya yetkisiz. Lütfen Ayarlar'dan kontrol edin. ($raw)"
                } else {
                    "Gemini API key is invalid or unauthorized. Please check it in Settings. ($raw)"
                }
            }
            "quota" in lower || "resource_exhausted" in lower || "429" in lower -> {
                if (isTr) {
                    "Gemini API kotası aşıldı. Lütfen biraz sonra tekrar deneyin veya başka bir model seçin. ($raw)"
                } else {
                    "Gemini API quota exceeded. Please try again later or switch models. ($raw)"
                }
            }
            else -> raw.ifBlank {
                if (isTr) "Gemini isteği başarısız oldu." else "Gemini request failed."
            }
        }
    }

    private fun fmt(value: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)

    private fun fmtOpt(value: Double?, decimals: Int): String =
        value?.let { fmt(it, decimals) } ?: "-"
}
