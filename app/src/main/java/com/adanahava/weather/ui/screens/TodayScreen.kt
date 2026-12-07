package com.adanahava.weather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ClimateNormals
import com.adanahava.weather.domain.model.DailyForecast
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.HybridCurrentCondition
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.theme.CoralAlert
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.MintEmerald
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TodayScreen(
    report: HybridMicroclimateReport?,
    isLoading: Boolean,
    errorMessage: String?,
    settings: UserSettings,
    onRefresh: () -> Unit,
    onOpenLocations: () -> Unit,
    onOpenAiAgent: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = settings.language

    if (report == null && isLoading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = WeatherFormatting.tr(
                        "Blending Adana microclimate stations...",
                        "Adana mikroklima istasyonları harmanlanıyor...",
                        lang
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (report == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = errorMessage ?: WeatherFormatting.tr(
                            "No weather data available yet.",
                            "Henüz hava durumu verisi yok.",
                            lang
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(WeatherFormatting.tr("Retry", "Tekrar Dene", lang))
                    }
                }
            }
        }
        return
    }

    val firstDay = report.dailyForecasts.firstOrNull()
    val globalMinC = report.dailyForecasts.minOfOrNull { it.tempMinC } ?: (report.blendedCurrent.tempC - 5.0)
    val globalMaxC = report.dailyForecasts.maxOfOrNull { it.tempMaxC } ?: (report.blendedCurrent.tempC + 5.0)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Location & Refresh Bar
        item {
            TopLocationBar(
                locationName = report.location.name,
                district = report.location.district,
                isLoading = isLoading,
                onOpenLocations = onOpenLocations,
                onRefresh = onRefresh
            )
        }

        // Inline error banner if refresh failed while cached report is shown
        if (!errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = CoralAlert.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = CoralAlert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // 1. Hero Hybrid Microclimate Card
        item {
            HeroMicroclimateCard(
                current = report.blendedCurrent,
                todayForecast = firstDay,
                modelAgreementPct = report.modelAgreementScore,
                settings = settings,
                onOpenAiAgent = {
                    val prompt = WeatherFormatting.tr(
                        "Explain the current microclimate in ${report.location.name} (${WeatherFormatting.formatTemp(report.blendedCurrent.tempC, settings.tempUnit)}, ${report.blendedCurrent.conditionTextEn}) and what to expect over the next 24 hours.",
                        "${report.location.name} için şu anki mikroklimayı (${WeatherFormatting.formatTemp(report.blendedCurrent.tempC, settings.tempUnit)}, ${report.blendedCurrent.conditionTextTr}) ve önümüzdeki 24 saati yorumla.",
                        lang
                    )
                    onOpenAiAgent(prompt)
                }
            )
        }

        // 2. 72-Hour Horizontal Quick Strip
        if (report.consensusHourly.isNotEmpty()) {
            item {
                SectionTitle(
                    title = WeatherFormatting.tr("Next 72 Hours", "Önümüzdeki 72 Saat", lang)
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(report.consensusHourly.take(72), key = { it.epochSeconds }) { hour ->
                        HourlyQuickCard(point = hour, settings = settings)
                    }
                }
            }
        }

        // 5. Detailed Atmospheric Metrics Grid (2-column cards)
        item {
            SectionTitle(
                title = WeatherFormatting.tr("Atmospheric Details", "Atmosferik Detaylar", lang)
            )
            Spacer(modifier = Modifier.height(8.dp))
            AtmosphericMetricsGrid(
                current = report.blendedCurrent,
                normals = report.normals,
                settings = settings
            )
        }

        // 6. SunPathCard
        if (firstDay != null) {
            item {
                SunPathCard(
                    sunriseIso = firstDay.sunriseIso,
                    sunsetIso = firstDay.sunsetIso,
                    uvIndex = report.blendedCurrent.uvIndex,
                    lang = lang
                )
            }
        }

        // 7. 14-Day Daily Forecast list
        if (report.dailyForecasts.isNotEmpty()) {
            item {
                SectionTitle(
                    title = WeatherFormatting.tr("14-Day Forecast", "14 Günlük Tahmin", lang)
                )
            }
            items(report.dailyForecasts, key = { it.dateIso }) { day ->
                DailyForecastRow(
                    day = day,
                    globalMinC = globalMinC,
                    globalMaxC = globalMaxC,
                    settings = settings
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TopLocationBar(
    locationName: String,
    district: String,
    isLoading: Boolean,
    onOpenLocations: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            onClick = onOpenLocations,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = locationName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = district,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        IconButton(onClick = onRefresh, enabled = !isLoading) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroMicroclimateCard(
    current: HybridCurrentCondition,
    todayForecast: DailyForecast?,
    modelAgreementPct: Int,
    settings: UserSettings,
    onOpenAiAgent: () -> Unit
) {
    val lang = settings.language
    val conditionText = if (lang == AppLanguage.TR) current.conditionTextTr else current.conditionTextEn
    val fontScale = LocalDensity.current.fontScale
    val feelsText = WeatherFormatting.tr(
        "Feels like ${WeatherFormatting.formatTemp(current.feelsLikeC, settings.tempUnit, 0)}",
        "Hissedilen ${WeatherFormatting.formatTemp(current.feelsLikeC, settings.tempUnit, 0)}",
        lang
    )
    val hiLoText = if (todayForecast != null) {
        "  ·  H: ${WeatherFormatting.formatTempShort(todayForecast.tempMaxC, settings.tempUnit)} / L: ${WeatherFormatting.formatTempShort(todayForecast.tempMinC, settings.tempUnit)}"
    } else ""

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top badges row: Elevation + Model Agreement
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BadgeChip(
                        text = WeatherFormatting.tr(
                            "Elev: ${current.elevationUsedM}m",
                            "Rakım: ${current.elevationUsedM}m",
                            lang
                        ),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )

                    BadgeChip(
                        text = WeatherFormatting.tr(
                            "Model Agreement: $modelAgreementPct%",
                            "Model Uyumu: %$modelAgreementPct",
                            lang
                        ),
                        containerColor = MintEmerald.copy(alpha = 0.18f),
                        contentColor = MintEmerald
                    )
                }

                // Main temperature + weather icon
                if (fontScale > 1.35f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = WeatherFormatting.formatTempShort(current.tempC, settings.tempUnit),
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = WeatherFormatting.weatherIcon(current.weatherCode),
                                contentDescription = conditionText,
                                tint = WeatherFormatting.weatherTint(current.weatherCode),
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Text(
                            text = conditionText,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = feelsText + hiLoText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = WeatherFormatting.formatTempShort(current.tempC, settings.tempUnit),
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = conditionText,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = feelsText + hiLoText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Icon(
                            imageVector = WeatherFormatting.weatherIcon(current.weatherCode),
                            contentDescription = conditionText,
                            tint = WeatherFormatting.weatherTint(current.weatherCode),
                            modifier = Modifier.size(68.dp)
                        )
                    }
                }

                // Hybrid station blend chip
                if (current.stationWeightsSummary.isNotBlank()) {
                    BadgeChip(
                        text = current.stationWeightsSummary,
                        containerColor = SeyhanCyan.copy(alpha = 0.14f),
                        contentColor = SeyhanCyan
                    )
                }

                // Seyhan vs Çukurova spread badge if >= 1.0°C + Ask AI button
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (current.stationSpreadC >= 1.0) {
                        val spreadStr = String.format(Locale.US, "%.1f°C", current.stationSpreadC)
                        BadgeChip(
                            text = WeatherFormatting.tr(
                                "Seyhan–Çukurova Δ $spreadStr",
                                "Seyhan–Çukurova Farkı $spreadStr",
                                lang
                            ),
                            containerColor = CukurovaAmber.copy(alpha = 0.18f),
                            contentColor = CukurovaAmber
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenAiAgent,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = WeatherFormatting.tr("Ask AI", "AI'ya Sor", lang),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HourlyQuickCard(
    point: HourlyPoint,
    settings: UserSettings
) {
    val istanbulZone = ZoneId.of("Europe/Istanbul")
    val targetDate = Instant.ofEpochSecond(point.epochSeconds).atZone(istanbulZone).toLocalDate()
    val today = LocalDate.now(istanbulZone)
    val dayTagColor = when (targetDate) {
        today -> SeyhanCyan
        today.plusDays(1) -> CukurovaAmber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 86.dp)
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = WeatherFormatting.formatShortDayTag(point.epochSeconds, settings.language),
                style = MaterialTheme.typography.labelSmall,
                color = dayTagColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = WeatherFormatting.formatHour(point.epochSeconds),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Icon(
                imageVector = WeatherFormatting.weatherIcon(point.weatherCode),
                contentDescription = null,
                tint = WeatherFormatting.weatherTint(point.weatherCode),
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = WeatherFormatting.formatTempShort(point.tempC, settings.tempUnit),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            val probText = point.precipProbPct?.let { "${it.roundToInt()}%" } ?: "--"
            Text(
                text = probText,
                style = MaterialTheme.typography.labelMedium,
                color = SeyhanCyan
            )
            Text(
                text = WeatherFormatting.formatWind(point.windSpeedKmh, settings.windUnit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AtmosphericMetricsGrid(
    current: HybridCurrentCondition,
    normals: ClimateNormals?,
    settings: UserSettings
) {
    val lang = settings.language
    val stackSingleColumn = LocalDensity.current.fontScale > 1.55f

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (stackSingleColumn) {
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.WaterDrop,
                title = WeatherFormatting.tr("Humidity & Dew", "Nem & Çiğ Noktası", lang),
                value = "${current.humidityPct.roundToInt()}%",
                subtitle = WeatherFormatting.tr(
                    "Dew point: ${WeatherFormatting.formatTemp(current.dewPointC, settings.tempUnit)}",
                    "Çiğ noktası: ${WeatherFormatting.formatTemp(current.dewPointC, settings.tempUnit)}",
                    lang
                )
            )
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Air,
                title = WeatherFormatting.tr("Wind & Gusts", "Rüzgar & Hamle", lang),
                value = WeatherFormatting.formatWind(current.windSpeedKmh, settings.windUnit),
                subtitle = WeatherFormatting.tr(
                    "${WeatherFormatting.compassDir(current.windDirDeg)} (${current.windDirDeg.roundToInt()}°) · Gust ${WeatherFormatting.formatWind(current.windGustsKmh, settings.windUnit)}",
                    "${WeatherFormatting.compassDir(current.windDirDeg)} (${current.windDirDeg.roundToInt()}°) · Hamle ${WeatherFormatting.formatWind(current.windGustsKmh, settings.windUnit)}",
                    lang
                )
            )
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Compress,
                title = WeatherFormatting.tr("Pressure", "Basınç", lang),
                value = current.pressureMslHpa?.let { "${it.roundToInt()} hPa" } ?: "--",
                subtitle = WeatherFormatting.tr(
                    "Surface: ${current.pressureActualHpa?.let { "${it.roundToInt()} hPa" } ?: "--"}",
                    "Yüzey: ${current.pressureActualHpa?.let { "${it.roundToInt()} hPa" } ?: "--"}",
                    lang
                )
            )
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Visibility,
                title = WeatherFormatting.tr("Visibility & Cloud", "Görüş & Bulut", lang),
                value = current.visibilityM?.let { String.format(Locale.US, "%.1f km", it / 1000.0) } ?: "--",
                subtitle = WeatherFormatting.tr(
                    "Cloud cover: ${current.cloudCoverPct?.let { "$it%" } ?: "--"}",
                    "Bulutluluk: ${current.cloudCoverPct?.let { "%$it" } ?: "--"}",
                    lang
                )
            )
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.WaterDrop,
                title = WeatherFormatting.tr("Rain Now / 1h / 24h", "Yağış Anlık / 1s / 24s", lang),
                value = String.format(Locale.US, "%.1f mm", current.precipNowMm),
                subtitle = String.format(Locale.US, "1h: %.1f mm · 24h: %.1f mm", current.precip1hMm, current.precip24hMm)
            )
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.WbSunny,
                title = WeatherFormatting.tr("UV Index & VPD", "UV İndeksi & VPD", lang),
                value = current.uvIndex?.let { String.format(Locale.US, "UV %.1f", it) } ?: "--",
                subtitle = current.vpdKpa?.let { String.format(Locale.US, "VPD: %.2f kPa", it) } ?: "VPD: --"
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.WaterDrop,
                    title = WeatherFormatting.tr("Humidity & Dew", "Nem & Çiğ Noktası", lang),
                    value = "${current.humidityPct.roundToInt()}%",
                    subtitle = WeatherFormatting.tr(
                        "Dew point: ${WeatherFormatting.formatTemp(current.dewPointC, settings.tempUnit)}",
                        "Çiğ noktası: ${WeatherFormatting.formatTemp(current.dewPointC, settings.tempUnit)}",
                        lang
                    )
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.Air,
                    title = WeatherFormatting.tr("Wind & Gusts", "Rüzgar & Hamle", lang),
                    value = WeatherFormatting.formatWind(current.windSpeedKmh, settings.windUnit),
                    subtitle = WeatherFormatting.tr(
                        "${WeatherFormatting.compassDir(current.windDirDeg)} (${current.windDirDeg.roundToInt()}°) · Gust ${WeatherFormatting.formatWind(current.windGustsKmh, settings.windUnit)}",
                        "${WeatherFormatting.compassDir(current.windDirDeg)} (${current.windDirDeg.roundToInt()}°) · Hamle ${WeatherFormatting.formatWind(current.windGustsKmh, settings.windUnit)}",
                        lang
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.Compress,
                    title = WeatherFormatting.tr("Pressure", "Basınç", lang),
                    value = current.pressureMslHpa?.let { "${it.roundToInt()} hPa" } ?: "--",
                    subtitle = WeatherFormatting.tr(
                        "Surface: ${current.pressureActualHpa?.let { "${it.roundToInt()} hPa" } ?: "--"}",
                        "Yüzey: ${current.pressureActualHpa?.let { "${it.roundToInt()} hPa" } ?: "--"}",
                        lang
                    )
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.Visibility,
                    title = WeatherFormatting.tr("Visibility & Cloud", "Görüş & Bulut", lang),
                    value = current.visibilityM?.let { String.format(Locale.US, "%.1f km", it / 1000.0) } ?: "--",
                    subtitle = WeatherFormatting.tr(
                        "Cloud cover: ${current.cloudCoverPct?.let { "$it%" } ?: "--"}",
                        "Bulutluluk: ${current.cloudCoverPct?.let { "%$it" } ?: "--"}",
                        lang
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.WaterDrop,
                    title = WeatherFormatting.tr("Rain Now / 1h / 24h", "Yağış Anlık / 1s / 24s", lang),
                    value = String.format(Locale.US, "%.1f mm", current.precipNowMm),
                    subtitle = String.format(Locale.US, "1h: %.1f mm · 24h: %.1f mm", current.precip1hMm, current.precip24hMm)
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    icon = Icons.Rounded.WbSunny,
                    title = WeatherFormatting.tr("UV Index & VPD", "UV İndeksi & VPD", lang),
                    value = current.uvIndex?.let { String.format(Locale.US, "UV %.1f", it) } ?: "--",
                    subtitle = current.vpdKpa?.let { String.format(Locale.US, "VPD: %.2f kPa", it) } ?: "VPD: --"
                )
            }
        }

        if (normals != null) {
            val meanMax = WeatherFormatting.formatTemp(normals.meanMaxC, settings.tempUnit, 1)
            val meanMin = WeatherFormatting.formatTemp(normals.meanMinC, settings.tempUnit, 1)
            val recMax = WeatherFormatting.formatTemp(normals.recordMaxC, settings.tempUnit, 1)
            val recMin = WeatherFormatting.formatTemp(normals.recordMinC, settings.tempUnit, 1)
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Thermostat,
                title = WeatherFormatting.tr("MGM Climate Normals (Adana)", "MGM İklim Normalleri (Adana)", lang),
                value = WeatherFormatting.tr(
                    "Avg Max $meanMax · Avg Min $meanMin",
                    "Ort. En Yüksek $meanMax · Ort. En Düşük $meanMin",
                    lang
                ),
                subtitle = WeatherFormatting.tr(
                    "Historical Record: High $recMax / Low $recMin",
                    "Tarihi Rekor: En Yüksek $recMax / En Düşük $recMin",
                    lang
                )
            )
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SunPathCard(
    sunriseIso: String?,
    sunsetIso: String?,
    uvIndex: Double?,
    lang: AppLanguage
) {
    val sunriseTime = formatIsoTime(sunriseIso)
    val sunsetTime = formatIsoTime(sunsetIso)
    val progress = computeSunProgress(sunriseIso, sunsetIso)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr("Sun Path & UV", "Güneş Yörüngesi & UV", lang),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                BadgeChip(
                    text = uvIndex?.let { String.format(Locale.US, "UV %.1f", it) } ?: "UV --",
                    containerColor = CukurovaAmber.copy(alpha = 0.18f),
                    contentColor = CukurovaAmber
                )
            }

            val arcColor = MaterialTheme.colorScheme.outline
            val activeColor = CukurovaAmber
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
            ) {
                val w = size.width
                val h = size.height
                val horizonY = h - 10f
                val radiusX = (w - 40f) / 2f
                val radiusY = h - 22f
                val centerX = w / 2f

                // Horizon dashed line
                drawLine(
                    color = arcColor,
                    start = Offset(16f, horizonY),
                    end = Offset(w - 16f, horizonY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )

                // Sun arc
                drawArc(
                    color = arcColor.copy(alpha = 0.6f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(centerX - radiusX, horizonY - radiusY),
                    size = androidx.compose.ui.geometry.Size(radiusX * 2f, radiusY * 2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                // Sun position dot
                val angleRad = PI * (1.0 - progress.coerceIn(0f, 1f))
                val sunX = centerX + (radiusX * cos(angleRad)).toFloat()
                val sunY = horizonY - (radiusY * sin(angleRad)).toFloat()
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = 14f,
                    center = Offset(sunX, sunY)
                )
                drawCircle(
                    color = activeColor,
                    radius = 7f,
                    center = Offset(sunX, sunY)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = WeatherFormatting.tr("Sunrise: $sunriseTime", "Gün Doğumu: $sunriseTime", lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = WeatherFormatting.tr("Sunset: $sunsetTime", "Gün Batımı: $sunsetTime", lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DailyForecastRow(
    day: DailyForecast,
    globalMinC: Double,
    globalMaxC: Double,
    settings: UserSettings
) {
    val span = (globalMaxC - globalMinC).coerceAtLeast(1.0)
    val startFrac = ((day.tempMinC - globalMinC) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((day.tempMaxC - globalMinC) / span).toFloat().coerceIn(startFrac, 1f)
    val fontScale = LocalDensity.current.fontScale
    val dayLabel = WeatherFormatting.formatDayLabel(day.dateIso, settings.language)
    val precipText = buildString {
        day.precipProbMaxPct?.let { append("$it%") }
        if (day.precipSumMm > 0.1) {
            if (isNotEmpty()) append(" · ")
            append(String.format(Locale.US, "%.1fmm", day.precipSumMm))
        }
    }
    val minTempText = WeatherFormatting.formatTempShort(day.tempMinC, settings.tempUnit)
    val maxTempText = WeatherFormatting.formatTempShort(day.tempMaxC, settings.tempUnit)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (fontScale > 1.3f) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Icon(
                        imageVector = WeatherFormatting.weatherIcon(day.weatherCode),
                        contentDescription = null,
                        tint = WeatherFormatting.weatherTint(day.weatherCode),
                        modifier = Modifier.size(22.dp)
                    )

                    Text(
                        text = precipText.ifEmpty { "--" },
                        style = MaterialTheme.typography.labelMedium,
                        color = SeyhanCyan,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = minTempText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Temperature range bar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(endFrac)
                                .padding(start = (startFrac * 60).dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SeyhanCyan, CukurovaAmber)
                                    )
                                )
                        )
                    }

                    Text(
                        text = maxTempText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(96.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Icon(
                        imageVector = WeatherFormatting.weatherIcon(day.weatherCode),
                        contentDescription = null,
                        tint = WeatherFormatting.weatherTint(day.weatherCode),
                        modifier = Modifier.size(22.dp)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = precipText.ifEmpty { "--" },
                        style = MaterialTheme.typography.labelMedium,
                        color = SeyhanCyan,
                        modifier = Modifier.width(68.dp),
                        maxLines = 1
                    )

                    Text(
                        text = minTempText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp)
                    )

                    // Temperature range bar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(endFrac)
                                .padding(start = (startFrac * 60).dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SeyhanCyan, CukurovaAmber)
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = maxTempText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }

            if (day.mgmMinC != null && day.mgmMaxC != null) {
                Text(
                    text = "MGM: ${WeatherFormatting.formatTempShort(day.mgmMinC, settings.tempUnit)} / ${WeatherFormatting.formatTempShort(day.mgmMaxC, settings.tempUnit)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold
    )
}

private fun formatIsoTime(iso: String?): String {
    if (iso.isNullOrBlank()) return "--:--"
    return runCatching {
        if (iso.length >= 16) iso.substring(11, 16) else iso
    }.getOrDefault("--:--")
}

private fun computeSunProgress(sunriseIso: String?, sunsetIso: String?): Float {
    if (sunriseIso.isNullOrBlank() || sunsetIso.isNullOrBlank()) return 0.5f
    return runCatching {
        val zone = ZoneId.of("Europe/Istanbul")
        val now = ZonedDateTime.now(zone).toLocalTime()
        val rise = LocalDateTime.parse(sunriseIso.take(19), DateTimeFormatter.ISO_LOCAL_DATE_TIME).toLocalTime()
        val set = LocalDateTime.parse(sunsetIso.take(19), DateTimeFormatter.ISO_LOCAL_DATE_TIME).toLocalTime()
        val total = (set.toSecondOfDay() - rise.toSecondOfDay()).coerceAtLeast(1)
        val elapsed = now.toSecondOfDay() - rise.toSecondOfDay()
        (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }.getOrDefault(0.5f)
}
