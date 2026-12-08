package com.adanahava.weather.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.HybridMicroclimateReport
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.theme.CitrusOrange
import com.adanahava.weather.ui.theme.CoralAlert
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.LavenderModel
import com.adanahava.weather.ui.theme.MintEmerald
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val MODEL_ORDER = listOf(
    ForecastSource.CONSENSUS,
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

private fun modelColor(source: ForecastSource): Color = when (source) {
    ForecastSource.CONSENSUS -> SeyhanCyan
    ForecastSource.UKMO_10KM -> Color(0xFF38BDF8)
    ForecastSource.DWD_ICON -> MintEmerald
    ForecastSource.METEO_FRANCE -> Color(0xFF60A5FA)
    ForecastSource.ECMWF_AIFS -> Color(0xFFE879F9)
    ForecastSource.ECMWF_IFS -> CukurovaAmber
    ForecastSource.JMA -> Color(0xFF2DD4BF)
    ForecastSource.ACCUWEATHER -> Color(0xFFFACC15)
    ForecastSource.MGM -> CoralAlert
    ForecastSource.MET_NORWAY -> CitrusOrange
    ForecastSource.NOAA_GFS -> LavenderModel
}

@Composable
fun ModelsHourlyScreen(
    report: HybridMicroclimateReport?,
    settings: UserSettings,
    modifier: Modifier = Modifier
) {
    val lang = settings.language

    if (report == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = WeatherFormatting.tr(
                    "Loading multi-model forecast data...",
                    "Çoklu model tahmin verileri yükleniyor...",
                    lang
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var activeModels by remember {
        mutableStateOf(ForecastSource.entries.toSet())
    }
    var selectedHorizonHours by remember { mutableIntStateOf(72) }
    var selectedHourIndex by remember { mutableIntStateOf(0) }
    var tableExpanded by remember { mutableStateOf(false) }

    val consensusHorizon = remember(report.consensusHourly, selectedHorizonHours) {
        report.consensusHourly.take(selectedHorizonHours)
    }
    val safeSelectedIdx = selectedHourIndex.coerceIn(0, (consensusHorizon.size - 1).coerceAtLeast(0))
    val selectedPoint = consensusHorizon.getOrNull(safeSelectedIdx)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Model Agreement & Bias Correction summary banner
        item {
            ModelAgreementBanner(report = report, lang = lang)
        }

        // 2. Interactive Model Toggle FilterChips
        item {
            ModelToggleChipsRow(
                activeModels = activeModels,
                availableModels = report.perModelHourly.keys + ForecastSource.CONSENSUS,
                onToggle = { source ->
                    activeModels = if (source in activeModels && activeModels.size > 1) {
                        activeModels - source
                    } else {
                        activeModels + source
                    }
                },
                lang = lang
            )
        }

        // 2b. Forecast Horizon FilterChips (24h, 48h, 72h, 120h)
        item {
            HorizonSelectorRow(
                selectedHours = selectedHorizonHours,
                onSelect = { hours ->
                    selectedHorizonHours = hours
                },
                lang = lang
            )
        }

        // 3a. MultiModelTempChart
        item {
            MultiModelTempChart(
                report = report,
                activeModels = activeModels,
                settings = settings,
                maxHours = selectedHorizonHours,
                language = lang
            )
        }

        // 3b. PrecipAndProbChart
        item {
            PrecipAndProbChart(
                points = consensusHorizon,
                maxHours = selectedHorizonHours,
                language = lang
            )
        }

        // 3c. WindAndGustChart
        item {
            WindAndGustChart(
                points = consensusHorizon,
                settings = settings,
                maxHours = selectedHorizonHours,
                language = lang
            )
        }

        // 4. Pro Meteorological Parameters section
        item {
            ProMeteorologicalSection(
                points = consensusHorizon,
                selectedIndex = safeSelectedIdx,
                selectedPoint = selectedPoint,
                onSelectHour = { selectedHourIndex = it },
                settings = settings
            )
        }

        // 5. Hour-by-hour expandable/scrollable comparison table
        item {
            ModelComparisonTableCard(
                report = report,
                settings = settings,
                maxHours = selectedHorizonHours,
                expanded = tableExpanded,
                onToggleExpand = { tableExpanded = !tableExpanded }
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelAgreementBanner(
    report: HybridMicroclimateReport,
    lang: AppLanguage
) {
    val agreement = report.modelAgreementScore.coerceIn(0, 100)
    val agreementColor = when {
        agreement >= 80 -> MintEmerald
        agreement >= 60 -> CukurovaAmber
        else -> CoralAlert
    }
    val biasSign = if (report.mgmBiasCorrectionC >= 0) "+" else ""
    val biasText = String.format(Locale.US, "%s%.1f°C", biasSign, report.mgmBiasCorrectionC)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.widthIn(min = 180.dp)) {
                    Text(
                        text = WeatherFormatting.tr(
                            "Model Agreement & Bias Correction",
                            "Model Uyumu ve Sapma Düzeltmesi",
                            lang
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = WeatherFormatting.tr(
                            "MGM Bias Correction: $biasText",
                            "MGM Sapma Düzeltmesi: $biasText",
                            lang
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = agreementColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$agreement%",
                            style = MaterialTheme.typography.titleLarge,
                            color = agreementColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = WeatherFormatting.tr("Agreement", "Uyum", lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = agreementColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val activeSources = MODEL_ORDER.filter {
                    it == ForecastSource.CONSENSUS || report.perModelHourly.containsKey(it)
                }
                activeSources.forEach { source ->
                    val c = modelColor(source)
                    Surface(
                        color = c.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            val weightPct = report.modelSkillScores[source]?.adaptiveWeightPct
                            val chipLabel = if (weightPct != null && weightPct > 0) {
                                "${source.shortLabel} ${weightPct}%"
                            } else {
                                source.shortLabel
                            }
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelToggleChipsRow(
    activeModels: Set<ForecastSource>,
    availableModels: Set<ForecastSource>,
    onToggle: (ForecastSource) -> Unit,
    lang: AppLanguage
) {
    Column {
        Text(
            text = WeatherFormatting.tr("Active Forecast Models", "Aktif Tahmin Modelleri", lang),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MODEL_ORDER.forEach { source ->
                val selected = source in activeModels
                val enabled = source in availableModels
                val c = modelColor(source)
                FilterChip(
                    selected = selected,
                    onClick = { onToggle(source) },
                    enabled = enabled,
                    label = {
                        Text(
                            text = source.displayName,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (selected) c else c.copy(alpha = 0.35f))
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.copy(alpha = 0.18f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    }
}

@Composable
private fun HorizonSelectorRow(
    selectedHours: Int,
    onSelect: (Int) -> Unit,
    lang: AppLanguage
) {
    val horizons = listOf(24, 48, 72, 120)
    Column {
        Text(
            text = WeatherFormatting.tr("Forecast Horizon", "Tahmin Aralığı", lang),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            horizons.forEach { hours ->
                val selected = hours == selectedHours
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(hours) },
                    label = {
                        Text(
                            text = "${hours}h",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SeyhanCyan.copy(alpha = 0.18f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    }
}

@Composable
private fun MultiModelTempChart(
    report: HybridMicroclimateReport,
    activeModels: Set<ForecastSource>,
    settings: UserSettings,
    maxHours: Int,
    language: AppLanguage
) {
    val refPoints = remember(report.consensusHourly, maxHours) {
        report.consensusHourly.take(maxHours)
    }
    val maxEpoch = refPoints.lastOrNull()?.epochSeconds
    val seriesMap = remember(report, activeModels, maxHours, maxEpoch) {
        buildMap {
            if (ForecastSource.CONSENSUS in activeModels && refPoints.isNotEmpty()) {
                put(ForecastSource.CONSENSUS, refPoints)
            }
            MODEL_ORDER.filter { it != ForecastSource.CONSENSUS && it in activeModels }.forEach { src ->
                val rawPts = report.perModelHourly[src]?.points
                val pts = if (maxEpoch != null) {
                    rawPts?.filter { it.epochSeconds <= maxEpoch }?.take(maxHours)
                } else {
                    rawPts?.take(maxHours)
                }
                if (!pts.isNullOrEmpty()) {
                    put(src, pts)
                }
            }
        }
    }

    val allTemps = seriesMap.values.flatten().mapNotNull { it.tempC }.map {
        WeatherFormatting.convertTemp(it, settings.tempUnit)
    }
    val minT = (allTemps.minOrNull() ?: 0.0) - 1.0
    val maxT = (allTemps.maxOrNull() ?: 30.0) + 1.0
    val rangeT = max(1.0, maxT - minT)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Multi-Model Temperature (${maxHours}h)",
                        "Çoklu Model Sıcaklık (${maxHours}s)",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${minT.roundToInt()}° .. ${maxT.roundToInt()}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                val w = size.width
                val h = size.height
                for (i in 0..3) {
                    val y = h * i / 3f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }

                seriesMap.forEach { (source, pts) ->
                    val color = modelColor(source)
                    val path = Path()
                    var started = false
                    val count = pts.size.coerceAtLeast(2)
                    pts.forEachIndexed { idx, pt ->
                        val temp = pt.tempC?.let { WeatherFormatting.convertTemp(it, settings.tempUnit) }
                        if (temp != null) {
                            val x = w * idx / (count - 1).toFloat()
                            val y = h - ((temp - minT) / rangeT).toFloat() * h
                            if (!started) {
                                path.moveTo(x, y)
                                started = true
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                    }
                    if (started) {
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = if (source == ForecastSource.CONSENSUS) 5f else 3f,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                }
            }

            if (refPoints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                ChartTimeAxis(points = refPoints, language = language)
            }
        }
    }
}

@Composable
private fun PrecipAndProbChart(
    points: List<HourlyPoint>,
    maxHours: Int,
    language: AppLanguage
) {
    val maxPrecip = max(2.0, points.mapNotNull { it.precipMm }.maxOrNull() ?: 2.0)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Precipitation & Probability (${maxHours}h)",
                        "Yağış ve Olasılık (${maxHours}s)",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = SeyhanCyan, label = "mm")
                    LegendDot(color = LavenderModel, label = "%")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val w = size.width
                val h = size.height
                drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f)

                val count = points.size.coerceAtLeast(1)
                val barW = (w / count) * 0.55f
                val probPath = Path()
                var started = false

                points.forEachIndexed { idx, pt ->
                    val xCenter = w * (idx + 0.5f) / count
                    val mm = (pt.precipMm ?: 0.0).coerceAtLeast(0.0)
                    val barH = ((mm / maxPrecip) * h).toFloat().coerceIn(0f, h)
                    if (barH > 0f) {
                        drawRect(
                            color = SeyhanCyan.copy(alpha = 0.75f),
                            topLeft = Offset(xCenter - barW / 2f, h - barH),
                            size = Size(barW, barH)
                        )
                    }

                    val prob = (pt.precipProbPct ?: 0.0).coerceIn(0.0, 100.0)
                    val yProb = h - (prob / 100.0 * h).toFloat()
                    if (!started) {
                        probPath.moveTo(xCenter, yProb)
                        started = true
                    } else {
                        probPath.lineTo(xCenter, yProb)
                    }
                }

                if (started) {
                    drawPath(
                        path = probPath,
                        color = LavenderModel,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }

            if (points.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                ChartTimeAxis(points = points, language = language)
            }
        }
    }
}

@Composable
private fun WindAndGustChart(
    points: List<HourlyPoint>,
    settings: UserSettings,
    maxHours: Int,
    language: AppLanguage
) {
    val maxWind = max(
        20.0,
        points.flatMap { listOfNotNull(it.windSpeedKmh, it.windGustsKmh) }.maxOrNull() ?: 20.0
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Wind & Gusts (${maxHours}h)",
                        "Rüzgar ve Hamle (${maxHours}s)",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(
                        color = MintEmerald,
                        label = WeatherFormatting.tr("Wind", "Rüzgar", language)
                    )
                    LegendDot(
                        color = CukurovaAmber,
                        label = WeatherFormatting.tr("Gust", "Hamle", language)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val w = size.width
                val h = size.height
                drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f)

                val count = points.size.coerceAtLeast(2)
                val windPath = Path()
                val gustPath = Path()
                var wStarted = false
                var gStarted = false

                points.forEachIndexed { idx, pt ->
                    val x = w * idx / (count - 1).toFloat()
                    pt.windSpeedKmh?.let { spd ->
                        val y = h - ((spd / maxWind) * h).toFloat().coerceIn(0f, h)
                        if (!wStarted) {
                            windPath.moveTo(x, y)
                            wStarted = true
                        } else {
                            windPath.lineTo(x, y)
                        }
                    }
                    pt.windGustsKmh?.let { gst ->
                        val y = h - ((gst / maxWind) * h).toFloat().coerceIn(0f, h)
                        if (!gStarted) {
                            gustPath.moveTo(x, y)
                            gStarted = true
                        } else {
                            gustPath.lineTo(x, y)
                        }
                    }
                }

                if (gStarted) {
                    drawPath(gustPath, CukurovaAmber, style = Stroke(3f, cap = StrokeCap.Round))
                }
                if (wStarted) {
                    drawPath(windPath, MintEmerald, style = Stroke(4f, cap = StrokeCap.Round))
                }
            }

            if (points.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                ChartTimeAxis(points = points, language = language)
            }
        }
    }
}

@Composable
private fun ChartTimeAxis(
    points: List<HourlyPoint>,
    language: AppLanguage
) {
    val indices = listOf(0, points.size / 4, points.size / 2, (points.size * 3) / 4, points.size - 1)
        .distinct()
        .filter { it in points.indices }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        indices.forEach { idx ->
            val epoch = points[idx].epochSeconds
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = WeatherFormatting.formatShortDayTag(epoch, language),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = WeatherFormatting.formatHour(epoch),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProMeteorologicalSection(
    points: List<HourlyPoint>,
    selectedIndex: Int,
    selectedPoint: HourlyPoint?,
    onSelectHour: (Int) -> Unit,
    settings: UserSettings
) {
    val lang = settings.language
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = WeatherFormatting.tr(
                    "Pro Meteorological Parameters",
                    "Profesyonel Meteoroloji Parametreleri",
                    lang
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(points) { idx, pt ->
                    FilterChip(
                        selected = idx == selectedIndex,
                        onClick = { onSelectHour(idx) },
                        label = {
                            Text(
                                text = WeatherFormatting.formatDayAndHour(pt.epochSeconds, lang),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedPoint == null) {
                Text(
                    text = WeatherFormatting.tr("No hourly data", "Saatlik veri yok", lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val p = selectedPoint
                val items = listOf(
                    "CAPE" to (p.capeJkg?.let { "${it.roundToInt()} J/kg" } ?: "--"),
                    WeatherFormatting.tr("Lifted Index", "Lifted İndeksi", lang) to
                        (p.liftedIndex?.let { String.format(Locale.US, "%.1f", it) } ?: "--"),
                    "CIN" to (p.cinJkg?.let { "${it.roundToInt()} J/kg" } ?: "--"),
                    WeatherFormatting.tr("Freezing Level", "Donma Seviyesi", lang) to
                        (p.freezingLevelM?.let { "${it.roundToInt()} m" } ?: "--"),
                    WeatherFormatting.tr("Wind 80m", "Rüzgar 80m", lang) to
                        WeatherFormatting.formatWind(p.wind80mKmh, settings.windUnit),
                    WeatherFormatting.tr("Wind 120m", "Rüzgar 120m", lang) to
                        WeatherFormatting.formatWind(p.wind120mKmh, settings.windUnit),
                    WeatherFormatting.tr("Clouds L/M/H", "Bulut A/O/Y", lang) to
                        "${p.cloudLowPct?.roundToInt() ?: "--"}/${p.cloudMidPct?.roundToInt() ?: "--"}/${p.cloudHighPct?.roundToInt() ?: "--"}%",
                    WeatherFormatting.tr("Shortwave Rad", "Kısa Dalga Rad.", lang) to
                        (p.shortwaveRadWm2?.let { "${it.roundToInt()} W/m²" } ?: "--"),
                    WeatherFormatting.tr("Direct Rad", "Doğrudan Rad.", lang) to
                        (p.directRadWm2?.let { "${it.roundToInt()} W/m²" } ?: "--"),
                    WeatherFormatting.tr("Diffuse Rad", "Yayınık Rad.", lang) to
                        (p.diffuseRadWm2?.let { "${it.roundToInt()} W/m²" } ?: "--"),
                    "ET0" to (p.et0Mm?.let { String.format(Locale.US, "%.2f mm", it) } ?: "--"),
                    WeatherFormatting.tr("Soil 0cm", "Toprak 0cm", lang) to
                        WeatherFormatting.formatTemp(p.soilTemp0cm, settings.tempUnit),
                    WeatherFormatting.tr("Soil 6cm", "Toprak 6cm", lang) to
                        WeatherFormatting.formatTemp(p.soilTemp6cm, settings.tempUnit),
                    WeatherFormatting.tr("Soil Moisture", "Toprak Nemi", lang) to
                        (p.soilMoisture0to1?.let { String.format(Locale.US, "%.2f m³/m³", it) } ?: "--"),
                    "VPD" to (p.vpdKpa?.let { String.format(Locale.US, "%.2f kPa", it) } ?: "--")
                )

                val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val singleColumn = fontScale > 1.45f
                if (singleColumn) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items.forEach { (label, value) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items.forEach { (label, value) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.widthIn(min = (104f * fontScale).dp)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelComparisonTableCard(
    report: HybridMicroclimateReport,
    settings: UserSettings,
    maxHours: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val lang = settings.language
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val timeColWidth = (116f * fontScale).dp
    val modelColWidth = (72f * fontScale).dp
    val rowsCount = if (expanded) min(maxHours, report.consensusHourly.size) else min(12, report.consensusHourly.size)
    val consensus = report.consensusHourly.take(rowsCount)
    val activeColumns = remember(report.perModelHourly) {
        listOf(
            ForecastSource.CONSENSUS,
            ForecastSource.UKMO_10KM,
            ForecastSource.DWD_ICON,
            ForecastSource.METEO_FRANCE,
            ForecastSource.ECMWF_AIFS,
            ForecastSource.ECMWF_IFS,
            ForecastSource.JMA,
            ForecastSource.ACCUWEATHER,
            ForecastSource.MET_NORWAY,
            ForecastSource.MGM,
            ForecastSource.NOAA_GFS
        ).filter { it == ForecastSource.CONSENSUS || report.perModelHourly.containsKey(it) }
    }
    val perModelByEpoch = remember(report.perModelHourly) {
        report.perModelHourly.mapValues { (_, series) ->
            series.points.associateBy { it.epochSeconds }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "Hourly Model Comparison",
                        "Saatlik Model Karşılaştırması",
                        lang
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onToggleExpand) {
                    Text(
                        text = if (expanded) {
                            WeatherFormatting.tr("Show 12h", "12s Göster", lang)
                        } else {
                            WeatherFormatting.tr("Show ${maxHours}h", "${maxHours}s Göster", lang)
                        }
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                // Header
                Row(
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell(WeatherFormatting.tr("Day / Hour", "Gün / Saat", lang), timeColWidth, FontWeight.Bold)
                    activeColumns.forEach { src ->
                        TableCell(src.shortLabel, modelColWidth, FontWeight.Bold, modelColor(src))
                    }
                }

                consensus.forEachIndexed { idx, cPt ->
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TableCell(
                            text = WeatherFormatting.formatDayAndHour(cPt.epochSeconds, lang),
                            width = timeColWidth,
                            weight = FontWeight.Medium
                        )
                        TableCell(
                            text = WeatherFormatting.formatTempShort(cPt.tempC, settings.tempUnit),
                            width = modelColWidth,
                            weight = FontWeight.SemiBold,
                            color = modelColor(ForecastSource.CONSENSUS)
                        )
                        activeColumns.filter { it != ForecastSource.CONSENSUS }.forEach { src ->
                            val exact = perModelByEpoch[src]?.get(cPt.epochSeconds)
                            val pt = exact ?: report.perModelHourly[src]?.points
                                ?.minByOrNull { abs(it.epochSeconds - cPt.epochSeconds) }
                                ?.takeIf { abs(it.epochSeconds - cPt.epochSeconds) <= 1800L }
                            TableCell(
                                text = WeatherFormatting.formatTempShort(pt?.tempC, settings.tempUnit),
                                width = modelColWidth
                            )
                        }
                    }
                    if (idx < consensus.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = weight,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}
