package com.adanahava.weather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.RadarFrame
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.ui.components.AdanaRadarMapView
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.MintEmerald
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun RadarStationsScreen(
    report: HybridMicroclimateReport?,
    settings: UserSettings,
    onSelectPinLocation: (Double, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = settings.language
    var showRadarLayer by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var frameIndex by remember { mutableIntStateOf(0) }

    val pastFrames = report?.radarInfo?.pastFrames.orEmpty()
    val nowcastFrames = report?.radarInfo?.nowcastFrames.orEmpty()
    val allFrames: List<RadarFrame> = remember(pastFrames, nowcastFrames) {
        pastFrames + nowcastFrames
    }

    LaunchedEffect(allFrames.size) {
        if (allFrames.isNotEmpty()) {
            frameIndex = (pastFrames.size - 1).coerceIn(0, allFrames.lastIndex)
        } else {
            frameIndex = 0
            isPlaying = false
        }
    }

    LaunchedEffect(isPlaying, allFrames) {
        while (isPlaying && allFrames.isNotEmpty()) {
            delay(700L)
            frameIndex = (frameIndex + 1) % allFrames.size
        }
    }

    val currentFrame = allFrames.getOrNull(frameIndex)
    val isNowcastFrame = frameIndex >= pastFrames.size && nowcastFrames.isNotEmpty()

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
                    "Adana Basin Radar & Station Matrix",
                    "Adana Havzası Radar ve İstasyon Matrisi",
                    lang
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    ) {
                        AdanaRadarMapView(
                            centerLat = report?.location?.latitude ?: 37.012,
                            centerLon = report?.location?.longitude ?: 35.325,
                            stations = stations,
                            radarInfo = report?.radarInfo,
                            activeFrameIndex = frameIndex,
                            showRadar = showRadarLayer,
                            tempUnit = settings.tempUnit,
                            onSelectCoordinate = onSelectPinLocation,
                            onSelectStation = { st ->
                                onSelectPinLocation(
                                    st.latitude,
                                    st.longitude,
                                    "${st.districtName} (MGM)"
                                )
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        FilterChip(
                            selected = showRadarLayer,
                            onClick = { showRadarLayer = !showRadarLayer },
                            label = {
                                Text(
                                    text = WeatherFormatting.tr("Radar", "Radar", lang),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SeyhanCyan.copy(alpha = 0.25f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        )
                    }

                    if (allFrames.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { isPlaying = !isPlaying },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = WeatherFormatting.tr("Play/Pause", "Oynat/Duraklat", lang)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currentFrame?.let { WeatherFormatting.formatHour(it.timeEpochSec) } ?: "--:--",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isNowcastFrame) {
                                            CukurovaAmber.copy(alpha = 0.2f)
                                        } else {
                                            SeyhanCyan.copy(alpha = 0.2f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isNowcastFrame) {
                                                WeatherFormatting.tr("Nowcast", "Tahmin", lang)
                                            } else {
                                                WeatherFormatting.tr("Observed", "Gözlem", lang)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isNowcastFrame) CukurovaAmber else SeyhanCyan,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Slider(
                                    value = frameIndex.toFloat(),
                                    onValueChange = {
                                        isPlaying = false
                                        frameIndex = it.roundToInt().coerceIn(0, allFrames.lastIndex)
                                    },
                                    valueRange = 0f..allFrames.lastIndex.coerceAtLeast(1).toFloat(),
                                    steps = (allFrames.size - 2).coerceAtLeast(0),
                                    colors = SliderDefaults.colors(
                                        thumbColor = SeyhanCyan,
                                        activeTrackColor = SeyhanCyan
                                    ),
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, SeyhanCyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = SeyhanCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = WeatherFormatting.tr(
                            "Tap anywhere on the map between Seyhan, Çukurova & Sarıçam to compute microclimate at that exact coordinate",
                            "Seyhan, Çukurova ve Sarıçam arasında haritada herhangi bir yere dokunarak o koordinatın mikroklimasını hesaplayın",
                            lang
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Live MGM Basin Stations (${stations.size})",
                        "Canlı MGM Havza İstasyonları (${stations.size})",
                        lang
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = WeatherFormatting.tr(
                        "Core: Seyhan • Çukurova • Sarıçam",
                        "Çekirdek: Seyhan • Çukurova • Sarıçam",
                        lang
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = CukurovaAmber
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
                    isCoreTriangle = isCoreTriangleStation(station.districtName)
                )
            }
        }
    }
}

@Composable
private fun StationMatrixCard(
    station: MgmStationObservation,
    settings: UserSettings,
    isCoreTriangle: Boolean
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
        modifier = Modifier.fillMaxWidth()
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = station.districtName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isCoreTriangle) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CukurovaAmber.copy(alpha = 0.2f)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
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
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                    value = "${station.hadiseCode ?: "--"} • ${station.observedAtIso.takeLast(8).take(5)}"
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String
) {
    Column {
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
