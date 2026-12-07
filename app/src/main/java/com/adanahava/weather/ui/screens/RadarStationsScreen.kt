package com.adanahava.weather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarStationsScreen(
    report: HybridMicroclimateReport?,
    settings: UserSettings,
    onSelectPinLocation: (Double, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = settings.language

    val stations = remember(report?.allAdanaStations) {
        report?.allAdanaStations.orEmpty().sortedWith(
            compareByDescending<MgmStationObservation> { isCoreTriangleStation(it.districtName) }
                .thenByDescending { it.weight }
                .thenBy { it.distanceKm }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = WeatherFormatting.tr(
                    "Adana Basin Station Matrix",
                    "Adana Havzası İstasyon Matrisi",
                    lang
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (report != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = WeatherFormatting.tr(
                        "Blend: ${report.blendedCurrent.stationWeightsSummary} · Spread ${String.format(Locale.US, "%.1f°C", report.blendedCurrent.stationSpreadC)}",
                        "Karışım: ${report.blendedCurrent.stationWeightsSummary} · Fark ${String.format(Locale.US, "%.1f°C", report.blendedCurrent.stationSpreadC)}",
                        lang
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Live MGM Basin Stations (${stations.size})",
                        "Canlı MGM Havza İstasyonları (${stations.size})",
                        lang
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Text(
                    text = WeatherFormatting.tr(
                        "Core: Seyhan • Çukurova • Sarıçam",
                        "Çekirdek: Seyhan • Çukurova • Sarıçam",
                        lang
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = CukurovaAmber,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        }

        if (stations.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = WeatherFormatting.tr(
                            "Waiting for live MGM station observations...",
                            "Canlı MGM istasyon gözlemleri bekleniyor...",
                            lang
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(stations, key = { "${it.merkezId}_${it.stationNo}" }) { station ->
                StationMatrixCard(
                    station = station,
                    settings = settings,
                    isCoreTriangle = isCoreTriangleStation(station.districtName),
                    onClick = {
                        onSelectPinLocation(
                            station.latitude,
                            station.longitude,
                            "${station.districtName} (MGM)"
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StationMatrixCard(
    station: MgmStationObservation,
    settings: UserSettings,
    isCoreTriangle: Boolean,
    onClick: () -> Unit
) {
    val lang = settings.language
    val borderColor = if (isCoreTriangle) {
        CukurovaAmber.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }
    val containerColor = if (isCoreTriangle) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isCoreTriangle) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isCoreTriangle) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(CukurovaAmber)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = station.districtName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            if (isCoreTriangle) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CukurovaAmber.copy(alpha = 0.2f),
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = WeatherFormatting.tr("CORE", "ÇEKİRDEK", lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CukurovaAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${station.elevationMeters} m • ${String.format(Locale.US, "%.1f", station.distanceKm)} km • " +
                                WeatherFormatting.tr("Weight", "Ağırlık", lang) +
                                " ${(station.weight * 100.0).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = WeatherFormatting.formatTemp(station.tempC, settings.tempUnit, decimals = 1),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isCoreTriangle) CukurovaAmber else SeyhanCyan
                    )
                    Text(
                        text = if (lang == com.adanahava.weather.domain.model.AppLanguage.TR) {
                            station.conditionTextTr
                        } else {
                            station.conditionTextEn
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            val observedTime = formatObservedTimeIstanbul(station.observedAtIso)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricCell(
                    label = WeatherFormatting.tr("Humidity", "Nem", lang),
                    value = station.humidityPct?.let { "${it.roundToInt()}%" } ?: "--"
                )
                MetricCell(
                    label = WeatherFormatting.tr("Dew Pt", "Çiğ Nok.", lang),
                    value = WeatherFormatting.formatTemp(station.dewPointC, settings.tempUnit, decimals = 1)
                )
                MetricCell(
                    label = WeatherFormatting.tr("Wind", "Rüzgar", lang),
                    value = "${WeatherFormatting.formatWind(station.windSpeedKmh, settings.windUnit)} ${WeatherFormatting.compassDir(station.windDirDeg)}"
                )
                MetricCell(
                    label = WeatherFormatting.tr("Pressure", "Basınç", lang),
                    value = station.pressureMslHpa?.let { "${it.roundToInt()} hPa" }
                        ?: station.pressureActualHpa?.let { "${it.roundToInt()} hPa" }
                        ?: "--"
                )
                MetricCell(
                    label = WeatherFormatting.tr("Rain 1h/24h", "Yağış 1s/24s", lang),
                    value = "${formatMm(station.precip1hMm)} / ${formatMm(station.precip24hMm)}"
                )
                MetricCell(
                    label = WeatherFormatting.tr("Hadise / Time", "Hadise / Saat", lang),
                    value = "${station.hadiseCode ?: "--"} • $observedTime"
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.widthIn(min = 90.dp)) {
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

private fun formatObservedTimeIstanbul(observedAtIso: String): String {
    val trimmed = observedAtIso.trim()
    if (trimmed.isEmpty()) return "--:--"
    return runCatching {
        WeatherFormatting.formatHour(Instant.parse(trimmed).epochSecond)
    }.recoverCatching {
        WeatherFormatting.formatHour(OffsetDateTime.parse(trimmed).toEpochSecond())
    }.getOrElse {
        trimmed.takeLast(8).take(5).ifBlank { "--:--" }
    }
}

private fun formatMm(mm: Double?): String {
    if (mm == null) return "--"
    return String.format(Locale.US, "%.1fmm", mm)
}

private fun isCoreTriangleStation(districtName: String): Boolean {
    val normalized = districtName.lowercase(Locale("tr", "TR"))
    return normalized.contains("seyhan") ||
        normalized.contains("çukurova") ||
        normalized.contains("cukurova") ||
        normalized.contains("sarıçam") ||
        normalized.contains("saricam")
}
