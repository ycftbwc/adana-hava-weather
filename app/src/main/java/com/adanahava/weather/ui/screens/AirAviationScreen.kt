package com.adanahava.weather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Masks
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.AirQualitySnapshot
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.AviationReport
import com.adanahava.weather.domain.model.HourlyAirPoint
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.SourceStatus
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.theme.CitrusOrange
import com.adanahava.weather.ui.theme.CoralAlert
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.LavenderModel
import com.adanahava.weather.ui.theme.MintEmerald
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AirAviationScreen(
    report: HybridMicroclimateReport?,
    settings: UserSettings,
    modifier: Modifier = Modifier
) {
    val lang = settings.language

    if (report == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = WeatherFormatting.tr(
                    "Loading air quality & aviation telemetry...",
                    "Hava kalitesi ve havacılık verileri yükleniyor...",
                    lang
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Air Quality Hero Card + Saharan/Syrian Dust Alert Card
        item {
            AirQualityHeroSection(
                airQuality = report.airQuality,
                lang = lang
            )
        }

        // 2. Particulate & Gas Grid
        item {
            ParticulateGasGridCard(
                airQuality = report.airQuality,
                lang = lang
            )
        }

        // 3. Çukurova Pollen & Allergy Card
        item {
            PollenAllergyCard(
                airQuality = report.airQuality,
                lang = lang
            )
        }

        // 4. Hourly Air Quality & Dust trend strip (up to 72h)
        item {
            HourlyAirTrendCard(
                hourlyPoints = report.airQuality?.hourlyPoints.orEmpty().take(72),
                lang = lang
            )
        }

        // 5. Live Aviation Weather Section (LTAF & LTAG)
        item {
            AviationSection(
                reports = report.aviationReports,
                settings = settings
            )
        }

        // 6. Data Source Health Diagnostics Card
        item {
            SourceHealthDiagnosticsCard(
                statuses = report.sourceStatuses,
                lang = lang
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AirQualityHeroSection(
    airQuality: AirQualitySnapshot?,
    lang: AppLanguage
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.45f
    val euAqi = airQuality?.europeanAqi
    val usAqi = airQuality?.usAqi
    val dust = airQuality?.dustUgM3

    val (euLabel, euColor) = europeanAqiCategory(euAqi, lang)
    val (usLabel, usColor) = usAqiCategory(usAqi, lang)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Masks,
                        contentDescription = null,
                        tint = SeyhanCyan
                    )
                    Text(
                        text = WeatherFormatting.tr(
                            "Air Quality Index",
                            "Hava Kalitesi İndeksi",
                            lang
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AqiGaugeBox(
                            title = WeatherFormatting.tr("European AQI", "Avrupa AQI", lang),
                            value = euAqi?.toString() ?: "--",
                            category = euLabel,
                            accent = euColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AqiGaugeBox(
                            title = WeatherFormatting.tr("US AQI", "ABD AQI", lang),
                            value = usAqi?.toString() ?: "--",
                            category = usLabel,
                            accent = usColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AqiGaugeBox(
                            title = WeatherFormatting.tr("European AQI", "Avrupa AQI", lang),
                            value = euAqi?.toString() ?: "--",
                            category = euLabel,
                            accent = euColor,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        AqiGaugeBox(
                            title = WeatherFormatting.tr("US AQI", "ABD AQI", lang),
                            value = usAqi?.toString() ?: "--",
                            category = usLabel,
                            accent = usColor,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Saharan / Syrian Dust Alert Card
        val (dustStatus, dustColor, dustDesc) = dustCategory(dust, lang)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = dustColor.copy(alpha = 0.12f)
            ),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, dustColor.copy(alpha = 0.5f))
        ) {
            if (isLargeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(dustColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Grain,
                                contentDescription = null,
                                tint = dustColor
                            )
                        }
                        Text(
                            text = WeatherFormatting.tr(
                                "Saharan / Syrian Dust Transport",
                                "Sahra / Suriye Toz Taşınımı",
                                lang
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = dustDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = dust?.let { "${it.roundToInt()} µg/m³" } ?: "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = dustColor
                        )
                        Surface(
                            color = dustColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = dustStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = dustColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(dustColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Grain,
                            contentDescription = null,
                            tint = dustColor
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = WeatherFormatting.tr(
                                "Saharan / Syrian Dust Transport",
                                "Sahra / Suriye Toz Taşınımı",
                                lang
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = dustDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = dust?.let { "${it.roundToInt()} µg/m³" } ?: "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = dustColor
                        )
                        Surface(
                            color = dustColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = dustStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = dustColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AqiGaugeBox(
    title: String,
    value: String,
    category: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ParticulateGasGridCard(
    airQuality: AirQualitySnapshot?,
    lang: AppLanguage
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.45f
    val columns = if (isLargeFont) 1 else 2
    val items = listOf(
        Triple("PM2.5", formatPollutant(airQuality?.pm25, "µg/m³"), SeyhanCyan),
        Triple("PM10", formatPollutant(airQuality?.pm10, "µg/m³"), CukurovaAmber),
        Triple(WeatherFormatting.tr("Ozone (O₃)", "Ozon (O₃)", lang), formatPollutant(airQuality?.ozone, "µg/m³"), MintEmerald),
        Triple("NO₂", formatPollutant(airQuality?.no2, "µg/m³"), CitrusOrange),
        Triple("SO₂", formatPollutant(airQuality?.so2, "µg/m³"), LavenderModel),
        Triple("CO", formatPollutant(airQuality?.co, "µg/m³"), SeyhanCyan),
        Triple("NH₃", formatPollutant(airQuality?.nh3, "µg/m³"), CukurovaAmber),
        Triple(
            WeatherFormatting.tr("UV Index", "UV İndeksi", lang),
            airQuality?.uvIndex?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            CoralAlert
        )
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = WeatherFormatting.tr(
                    "Particulates & Trace Gases",
                    "Partikül Maddeler ve Gazlar",
                    lang
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { (label, value, color) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PollenAllergyCard(
    airQuality: AirQualitySnapshot?,
    lang: AppLanguage
) {
    val pollens = listOf(
        WeatherFormatting.tr("Olive", "Zeytin", lang) to airQuality?.olivePollen,
        WeatherFormatting.tr("Grass", "Çimen", lang) to airQuality?.grassPollen,
        WeatherFormatting.tr("Birch", "Huş", lang) to airQuality?.birchPollen,
        WeatherFormatting.tr("Alder", "Kızılağaç", lang) to airQuality?.alderPollen,
        WeatherFormatting.tr("Mugwort", "Pelin", lang) to airQuality?.mugwortPollen,
        WeatherFormatting.tr("Ragweed", "Kanarya Otu", lang) to airQuality?.ragweedPollen
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Grass,
                    contentDescription = null,
                    tint = MintEmerald
                )
                Text(
                    text = WeatherFormatting.tr(
                        "Çukurova Pollen & Allergy",
                        "Çukurova Polen ve Alerji",
                        lang
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            pollens.forEach { (name, value) ->
                val v = value ?: 0.0
                val progress = (v / 120.0).toFloat().coerceIn(0f, 1f)
                val barColor = when {
                    v >= 80.0 -> CoralAlert
                    v >= 30.0 -> CukurovaAmber
                    else -> MintEmerald
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = value?.let {
                                "${it.roundToInt()} ${WeatherFormatting.tr("grains/m³", "tane/m³", lang)}"
                            } ?: "--",
                            style = MaterialTheme.typography.labelMedium,
                            color = barColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyAirTrendCard(
    hourlyPoints: List<HourlyAirPoint>,
    lang: AppLanguage
) {
    val hoursLabel = if (hourlyPoints.isNotEmpty()) hourlyPoints.size else 72
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Air,
                    contentDescription = null,
                    tint = SeyhanCyan
                )
                Text(
                    text = WeatherFormatting.tr(
                        "${hoursLabel}h Air Quality & Dust Trend",
                        "$hoursLabel Saatlik Hava Kalitesi ve Toz Trendi",
                        lang
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (hourlyPoints.isEmpty()) {
                Text(
                    text = WeatherFormatting.tr(
                        "Hourly air quality forecast unavailable.",
                        "Saatlik hava kalitesi tahmini mevcut değil.",
                        lang
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(hourlyPoints) { pt ->
                        val (_, aqiColor) = europeanAqiCategory(pt.europeanAqi, lang)
                        val dust = pt.dustUgM3
                        val dustColor = when {
                            dust == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            dust > 80.0 -> CoralAlert
                            dust >= 30.0 -> CukurovaAmber
                            else -> MintEmerald
                        }
                        Surface(
                            modifier = Modifier.widthIn(min = 84.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = WeatherFormatting.formatShortDayTag(pt.epochSeconds, lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SeyhanCyan,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = WeatherFormatting.formatHour(pt.epochSeconds),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "AQI ${pt.europeanAqi ?: "--"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = aqiColor
                                )
                                Text(
                                    text = dust?.let { "${it.roundToInt()} µg" } ?: "--",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = dustColor
                                )
                                Text(
                                    text = "PM2.5 ${pt.pm25?.roundToInt() ?: "--"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AviationSection(
    reports: List<AviationReport>,
    settings: UserSettings
) {
    val lang = settings.language
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Flight,
                contentDescription = null,
                tint = SeyhanCyan
            )
            Text(
                text = WeatherFormatting.tr(
                    "Live Aviation Weather (METAR / TAF)",
                    "Canlı Havacılık Hava Durumu (METAR / TAF)",
                    lang
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (reports.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "No METAR/TAF reports available for LTAF / LTAG.",
                        "LTAF / LTAG için METAR/TAF raporu bulunamadı.",
                        lang
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            reports.forEach { av ->
                AviationStationCard(report = av, settings = settings)
            }
        }
    }
}

@Composable
private fun AviationStationCard(
    report: AviationReport,
    settings: UserSettings
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.45f
    val columns = if (isLargeFont) 1 else 2
    val lang = settings.language
    val flightCat = report.flightCategory?.uppercase(Locale.US) ?: "UNK"
    val catColor = when (flightCat) {
        "VFR" -> MintEmerald
        "MVFR" -> SeyhanCyan
        "IFR" -> CoralAlert
        "LIFR" -> LavenderModel
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val windKmh = report.windSpeedKt?.let { it * 1.852 }
    val windText = buildString {
        append(WeatherFormatting.compassDir(report.windDirDeg?.toDouble()))
        append(" ")
        append(WeatherFormatting.formatWind(windKmh, settings.windUnit))
        if (report.windGustKt != null) {
            append(" G")
            append(WeatherFormatting.formatWind(report.windGustKt * 1.852, settings.windUnit))
        }
    }

    val decodedMetrics = listOf(
        WeatherFormatting.tr("Wind", "Rüzgar", lang) to windText,
        WeatherFormatting.tr("Temp / Dew", "Sıcaklık / Çiy", lang) to
            "${WeatherFormatting.formatTempShort(report.tempC, settings.tempUnit)} / ${WeatherFormatting.formatTempShort(report.dewPointC, settings.tempUnit)}",
        WeatherFormatting.tr("Altimeter", "Altimetre", lang) to
            (report.altimeterHpa?.let { "${it.roundToInt()} hPa" } ?: "--"),
        WeatherFormatting.tr("Visibility", "Görüş", lang) to (report.visibilityStr ?: "--")
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLargeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${report.icao} · ${report.stationName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = report.observedIso,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = catColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, catColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = flightCat,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${report.icao} · ${report.stationName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = report.observedIso,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = catColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, catColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = flightCat,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Decoded metrics grid
            decodedMetrics.chunked(columns).forEach { rowMetrics ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowMetrics.forEach { (label, value) ->
                        DecodedAvCell(
                            label = label,
                            value = value,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            DecodedAvCell(
                label = WeatherFormatting.tr("Clouds", "Bulutlar", lang),
                value = report.cloudsSummary ?: "--",
                modifier = Modifier.fillMaxWidth()
            )

            // Raw METAR
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "METAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = SeyhanCyan
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = report.rawMetar,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
            }

            // Raw TAF
            if (!report.rawTaf.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TAF",
                        style = MaterialTheme.typography.labelMedium,
                        color = CukurovaAmber
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = report.rawTaf,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecodedAvCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SourceHealthDiagnosticsCard(
    statuses: List<SourceStatus>,
    lang: AppLanguage
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.45f
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = WeatherFormatting.tr(
                    "Data Source Health Diagnostics",
                    "Veri Kaynağı Sağlık Tanılama",
                    lang
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (statuses.isEmpty()) {
                Text(
                    text = WeatherFormatting.tr(
                        "No source telemetry recorded.",
                        "Kaynak telemetrisi kaydedilmedi.",
                        lang
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                statuses.forEachIndexed { index, status ->
                    if (isLargeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (status.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (status.ok) MintEmerald else CoralAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = status.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (status.detail.isNotBlank()) {
                                Text(
                                    text = status.detail,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${status.latencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status.ok) MintEmerald else CoralAlert
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (status.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (status.ok) MintEmerald else CoralAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = status.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (status.detail.isNotBlank()) {
                                        Text(
                                            text = status.detail,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${status.latencyMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status.ok) MintEmerald else CoralAlert
                            )
                        }
                    }
                    if (index < statuses.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    }
                }
            }
        }
    }
}

private fun europeanAqiCategory(aqi: Int?, lang: AppLanguage): Pair<String, Color> {
    if (aqi == null) return WeatherFormatting.tr("N/A", "Yok", lang) to Color(0xFF94A3B8)
    return when {
        aqi <= 20 -> WeatherFormatting.tr("Good", "İyi", lang) to MintEmerald
        aqi <= 40 -> WeatherFormatting.tr("Fair", "Orta", lang) to SeyhanCyan
        aqi <= 60 -> WeatherFormatting.tr("Moderate", "Hassas", lang) to CukurovaAmber
        aqi <= 80 -> WeatherFormatting.tr("Poor", "Kötü", lang) to CitrusOrange
        aqi <= 100 -> WeatherFormatting.tr("Very Poor", "Çok Kötü", lang) to CoralAlert
        else -> WeatherFormatting.tr("Extremely Poor", "Tehlikeli", lang) to LavenderModel
    }
}

private fun usAqiCategory(aqi: Int?, lang: AppLanguage): Pair<String, Color> {
    if (aqi == null) return WeatherFormatting.tr("N/A", "Yok", lang) to Color(0xFF94A3B8)
    return when {
        aqi <= 50 -> WeatherFormatting.tr("Good", "İyi", lang) to MintEmerald
        aqi <= 100 -> WeatherFormatting.tr("Moderate", "Orta", lang) to CukurovaAmber
        aqi <= 150 -> WeatherFormatting.tr("Sensitive", "Hassas", lang) to CitrusOrange
        aqi <= 200 -> WeatherFormatting.tr("Unhealthy", "Sağlıksız", lang) to CoralAlert
        aqi <= 300 -> WeatherFormatting.tr("Very Unhealthy", "Çok Sağlıksız", lang) to LavenderModel
        else -> WeatherFormatting.tr("Hazardous", "Tehlikeli", lang) to CoralAlert
    }
}

private fun dustCategory(dustUgM3: Double?, lang: AppLanguage): Triple<String, Color, String> {
    if (dustUgM3 == null) {
        return Triple(
            WeatherFormatting.tr("Unknown", "Bilinmiyor", lang),
            SeyhanCyan,
            WeatherFormatting.tr("Dust telemetry unavailable", "Toz verisi mevcut değil", lang)
        )
    }
    return when {
        dustUgM3 < 30.0 -> Triple(
            WeatherFormatting.tr("Normal", "Normal", lang),
            MintEmerald,
            WeatherFormatting.tr("Low Saharan/Syrian dust load (<30 µg/m³)", "Düşük Sahra/Suriye toz yükü (<30 µg/m³)", lang)
        )
        dustUgM3 <= 80.0 -> Triple(
            WeatherFormatting.tr("Elevated", "Yüksek", lang),
            CukurovaAmber,
            WeatherFormatting.tr("Moderate dust haze (30–80 µg/m³)", "Orta düzey toz pusluluğu (30–80 µg/m³)", lang)
        )
        else -> Triple(
            WeatherFormatting.tr("Dust Plume", "Toz Bulutu", lang),
            CoralAlert,
            WeatherFormatting.tr("Heavy dust plume (>80 µg/m³) — limit outdoor exertion", "Yoğun toz taşınımı (>80 µg/m³) — dış mekan eforunu sınırlayın", lang)
        )
    }
}

private fun formatPollutant(value: Double?, unit: String): String {
    if (value == null) return "--"
    return String.format(Locale.US, "%.1f %s", value, unit)
}
