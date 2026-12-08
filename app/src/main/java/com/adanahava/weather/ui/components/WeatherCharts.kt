package com.adanahava.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.EnsemblePoint
import com.adanahava.weather.domain.model.ForecastSource
import com.adanahava.weather.domain.model.HourlyPoint
import com.adanahava.weather.domain.model.ModelHourlySeries
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.domain.model.WindUnit
import com.adanahava.weather.ui.theme.CitrusOrange
import com.adanahava.weather.ui.theme.CoralAlert
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.LavenderModel
import com.adanahava.weather.ui.theme.MintEmerald
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val MetNorwayColor = Color(0xFFFB7185)
private val MgmColor = Color(0xFFF97316)

private fun sourceColor(source: ForecastSource): Color = when (source) {
    ForecastSource.CONSENSUS -> SeyhanCyan
    ForecastSource.UKMO_10KM -> Color(0xFF38BDF8)
    ForecastSource.DWD_ICON -> MintEmerald
    ForecastSource.METEO_FRANCE -> Color(0xFF60A5FA)
    ForecastSource.ECMWF_AIFS -> Color(0xFFE879F9)
    ForecastSource.ECMWF_IFS -> CukurovaAmber
    ForecastSource.JMA -> Color(0xFF2DD4BF)
    ForecastSource.ACCUWEATHER -> Color(0xFFFACC15)
    ForecastSource.MET_NORWAY -> MetNorwayColor
    ForecastSource.MGM -> MgmColor
    ForecastSource.NOAA_GFS -> LavenderModel
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiModelTempChart(
    consensus: List<HourlyPoint>,
    perModel: Map<ForecastSource, ModelHourlySeries>,
    visibleSources: Set<ForecastSource>,
    ensemble: List<EnsemblePoint>,
    tempUnit: TempUnit,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN,
    maxHours: Int = 72
) {
    val pointsShown = remember(consensus, maxHours) { consensus.take(maxHours) }
    val horizonHours = if (pointsShown.isNotEmpty()) pointsShown.size else maxHours
    var selectedIndex by remember(pointsShown) { mutableStateOf<Int?>(null) }

    val modelSeries = remember(perModel, visibleSources, pointsShown) {
        val sourcesToShow = listOf(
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
        ).filter { it in visibleSources }

        sourcesToShow.mapNotNull { src ->
            val series = perModel[src] ?: return@mapNotNull null
            val aligned = pointsShown.map { pt ->
                val nearest = series.points.minByOrNull { abs(it.epochSeconds - pt.epochSeconds) }
                if (nearest != null && abs(nearest.epochSeconds - pt.epochSeconds) <= 1800L) {
                    nearest.tempC
                } else {
                    null
                }
            }
            if (aligned.any { it != null }) src to aligned else null
        }
    }

    val ensembleByEpoch = remember(ensemble) { ensemble.associateBy { it.epochSeconds } }

    val allTempsC = remember(pointsShown, modelSeries, ensembleByEpoch) {
        buildList {
            pointsShown.forEach { pt ->
                pt.tempC?.let { add(it) }
                ensembleByEpoch[pt.epochSeconds]?.let {
                    add(it.tempP10)
                    add(it.tempP90)
                }
            }
            modelSeries.forEach { (_, list) ->
                list.forEach { t -> t?.let { add(it) } }
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "${horizonHours}h Multi-Model Temperature",
                        "${horizonHours}s Çoklu Model Sıcaklık",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (allTempsC.isNotEmpty()) {
                    val minT = WeatherFormatting.formatTempShort(allTempsC.minOrNull(), tempUnit)
                    val maxT = WeatherFormatting.formatTempShort(allTempsC.maxOrNull(), tempUnit)
                    Text(
                        text = "$minT .. $maxT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val selectedPt = selectedIndex?.let { idx -> pointsShown.getOrNull(idx) }
            if (selectedPt != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = WeatherFormatting.formatDayAndHour(selectedPt.epochSeconds, language),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SeyhanCyan
                            )
                            Text(
                                text = "${WeatherFormatting.tr("Consensus", "Konsensüs", language)}: ${WeatherFormatting.formatTemp(selectedPt.tempC, tempUnit)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val ens = ensembleByEpoch[selectedPt.epochSeconds]
                        if (ens != null) {
                            Text(
                                text = "P10–P90: ${WeatherFormatting.formatTempShort(ens.tempP10, tempUnit)} – ${WeatherFormatting.formatTempShort(ens.tempP90, tempUnit)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (pointsShown.isEmpty() || allTempsC.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = WeatherFormatting.tr("No temperature data", "Sıcaklık verisi yok", language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val minC = (allTempsC.minOrNull() ?: 0.0) - 1.5
                val maxC = (allTempsC.maxOrNull() ?: 30.0) + 1.5
                val rangeC = max(1.0, maxC - minC)
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .pointerInput(pointsShown) {
                            detectTapGestures { offset ->
                                if (pointsShown.size > 1) {
                                    val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                    selectedIndex = (ratio * (pointsShown.size - 1)).roundToInt()
                                }
                            }
                        }
                        .pointerInput(pointsShown) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    if (pointsShown.size > 1) {
                                        val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                        selectedIndex = (ratio * (pointsShown.size - 1)).roundToInt()
                                    }
                                },
                                onDragEnd = { },
                                onDragCancel = { }
                            )
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val padTop = 10f
                    val padBottom = 10f
                    val plotH = h - padTop - padBottom

                    fun xFor(index: Int): Float =
                        if (pointsShown.size <= 1) 0f else (index.toFloat() / (pointsShown.size - 1)) * w

                    fun yFor(tempC: Double): Float {
                        val norm = ((tempC - minC) / rangeC).toFloat().coerceIn(0f, 1f)
                        return padTop + plotH * (1f - norm)
                    }

                    // Horizontal grid lines
                    for (i in 0..3) {
                        val y = padTop + plotH * (i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                    }

                    // Ensemble P10-P90 ribbon
                    val upperPoints = mutableListOf<Offset>()
                    val lowerPoints = mutableListOf<Offset>()
                    pointsShown.forEachIndexed { idx, pt ->
                        val ens = ensembleByEpoch[pt.epochSeconds]
                        if (ens != null) {
                            val x = xFor(idx)
                            upperPoints.add(Offset(x, yFor(ens.tempP90)))
                            lowerPoints.add(Offset(x, yFor(ens.tempP10)))
                        }
                    }
                    if (upperPoints.size >= 2) {
                        val ribbonPath = Path().apply {
                            moveTo(upperPoints.first().x, upperPoints.first().y)
                            for (i in 1 until upperPoints.size) {
                                lineTo(upperPoints[i].x, upperPoints[i].y)
                            }
                            for (i in lowerPoints.indices.reversed()) {
                                lineTo(lowerPoints[i].x, lowerPoints[i].y)
                            }
                            close()
                        }
                        drawPath(
                            path = ribbonPath,
                            color = SeyhanCyan.copy(alpha = 0.14f)
                        )
                    }

                    // Overlaid model lines (dashed/thin)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    modelSeries.forEach { (source, temps) ->
                        val path = Path()
                        var started = false
                        temps.forEachIndexed { idx, t ->
                            if (t != null) {
                                val x = xFor(idx)
                                val y = yFor(t)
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
                                color = sourceColor(source).copy(alpha = 0.85f),
                                style = Stroke(
                                    width = 2.5f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                    pathEffect = dashEffect
                                )
                            )
                        }
                    }

                    // Bold Consensus line
                    val consensusPath = Path()
                    var cStarted = false
                    pointsShown.forEachIndexed { idx, pt ->
                        val t = pt.tempC
                        if (t != null) {
                            val x = xFor(idx)
                            val y = yFor(t)
                            if (!cStarted) {
                                consensusPath.moveTo(x, y)
                                cStarted = true
                            } else {
                                consensusPath.lineTo(x, y)
                            }
                        }
                    }
                    if (cStarted) {
                        drawPath(
                            path = consensusPath,
                            color = SeyhanCyan,
                            style = Stroke(
                                width = 5f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Scrubbing cursor
                    selectedIndex?.let { idx ->
                        val pt = pointsShown.getOrNull(idx)
                        if (pt != null) {
                            val x = xFor(idx)
                            drawLine(
                                color = Color.White.copy(alpha = 0.65f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 2f
                            )
                            pt.tempC?.let { t ->
                                val y = yFor(t)
                                drawCircle(
                                    color = SeyhanCyan,
                                    radius = 8f,
                                    center = Offset(x, y)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 4f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Time axis labels
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val labelIndices = listOf(0, pointsShown.size / 2, pointsShown.lastIndex)
                        .distinct()
                        .filter { it in pointsShown.indices }
                    labelIndices.forEach { idx ->
                        Text(
                            text = WeatherFormatting.formatDayAndHour(pointsShown[idx].epochSeconds, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact legend
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegendDot(WeatherFormatting.tr("Consensus", "Konsensüs", language), SeyhanCyan)
                    modelSeries.forEach { (src, _) ->
                        LegendDot(src.shortLabel, sourceColor(src))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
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
fun PrecipAndProbChart(
    hours: List<HourlyPoint>,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN,
    maxHours: Int = 72
) {
    val pointsShown = remember(hours, maxHours) { hours.take(maxHours) }
    val horizonHours = if (pointsShown.isNotEmpty()) pointsShown.size else maxHours
    val maxMm = remember(pointsShown) {
        max(5.0, pointsShown.maxOfOrNull { it.precipMm ?: 0.0 } ?: 5.0)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "${horizonHours}h Precipitation & Probability",
                        "${horizonHours}s Yağış & Olasılık",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegendDot("mm", SeyhanCyan)
                    LegendDot("%", CukurovaAmber)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (pointsShown.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = WeatherFormatting.tr("No precipitation data", "Yağış verisi yok", language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val barSlot = w / pointsShown.size
                    val barW = max(3f, barSlot * 0.58f)

                    for (i in 0..2) {
                        val y = h * (i / 2f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }

                    // Precip mm bars
                    pointsShown.forEachIndexed { idx, pt ->
                        val mm = (pt.precipMm ?: 0.0).coerceAtLeast(0.0)
                        val barH = ((mm / maxMm).toFloat() * h).coerceIn(0f, h)
                        if (barH > 0f) {
                            val x = idx * barSlot + (barSlot - barW) / 2f
                            drawRoundRect(
                                color = SeyhanCyan.copy(alpha = 0.78f),
                                topLeft = Offset(x, h - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }

                    // Probability curve (0..100%)
                    val probPath = Path()
                    var started = false
                    pointsShown.forEachIndexed { idx, pt ->
                        val prob = pt.precipProbPct
                        if (prob != null) {
                            val x = idx * barSlot + barSlot / 2f
                            val y = h * (1f - (prob.toFloat() / 100f).coerceIn(0f, 1f))
                            if (!started) {
                                probPath.moveTo(x, y)
                                started = true
                            } else {
                                probPath.lineTo(x, y)
                            }
                        }
                    }
                    if (started) {
                        drawPath(
                            path = probPath,
                            color = CukurovaAmber,
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val labelIndices = listOf(0, pointsShown.size / 2, pointsShown.lastIndex)
                        .distinct()
                        .filter { it in pointsShown.indices }
                    labelIndices.forEach { idx ->
                        Text(
                            text = WeatherFormatting.formatDayAndHour(pointsShown[idx].epochSeconds, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WindAndGustChart(
    hours: List<HourlyPoint>,
    windUnit: WindUnit,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.EN,
    maxHours: Int = 72
) {
    val pointsShown = remember(hours, maxHours) { hours.take(maxHours) }
    val horizonHours = if (pointsShown.isNotEmpty()) pointsShown.size else maxHours
    val maxWind = remember(pointsShown) {
        max(
            20.0,
            pointsShown.maxOfOrNull { max(it.windSpeedKmh ?: 0.0, it.windGustsKmh ?: 0.0) } ?: 20.0
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr(
                        "${horizonHours}h Wind & Gusts",
                        "${horizonHours}s Rüzgar & Hamle",
                        language
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegendDot(WeatherFormatting.tr("Wind", "Rüzgar", language), MintEmerald)
                    LegendDot(WeatherFormatting.tr("Gusts", "Hamle", language), CitrusOrange)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (pointsShown.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = WeatherFormatting.tr("No wind data", "Rüzgar verisi yok", language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                val arrowColor = MaterialTheme.colorScheme.onSurfaceVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val plotH = h - 26f

                    for (i in 0..2) {
                        val y = plotH * (i / 2f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }

                    fun xFor(idx: Int): Float =
                        if (pointsShown.size <= 1) 0f else (idx.toFloat() / (pointsShown.size - 1)) * w

                    fun yFor(kmh: Double): Float =
                        plotH * (1f - (kmh / maxWind).toFloat().coerceIn(0f, 1f))

                    // Gusts curve
                    val gustPath = Path()
                    var gStarted = false
                    pointsShown.forEachIndexed { idx, pt ->
                        pt.windGustsKmh?.let { g ->
                            val x = xFor(idx)
                            val y = yFor(g)
                            if (!gStarted) {
                                gustPath.moveTo(x, y)
                                gStarted = true
                            } else {
                                gustPath.lineTo(x, y)
                            }
                        }
                    }
                    if (gStarted) {
                        drawPath(
                            path = gustPath,
                            color = CitrusOrange,
                            style = Stroke(
                                width = 3f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            )
                        )
                    }

                    // Wind speed curve
                    val windPath = Path()
                    var wStarted = false
                    pointsShown.forEachIndexed { idx, pt ->
                        pt.windSpeedKmh?.let { ws ->
                            val x = xFor(idx)
                            val y = yFor(ws)
                            if (!wStarted) {
                                windPath.moveTo(x, y)
                                wStarted = true
                            } else {
                                windPath.lineTo(x, y)
                            }
                        }
                    }
                    if (wStarted) {
                        drawPath(
                            path = windPath,
                            color = MintEmerald,
                            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Directional arrows along bottom strip
                    val step = max(1, pointsShown.size / 9)
                    for (idx in pointsShown.indices step step) {
                        val dir = pointsShown[idx].windDirDeg ?: continue
                        drawWindArrow(
                            center = Offset(xFor(idx), h - 10f),
                            deg = dir,
                            color = arrowColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                val peakGust = pointsShown.maxOfOrNull { it.windGustsKmh ?: 0.0 }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = WeatherFormatting.formatDayAndHour(pointsShown.first().epochSeconds, language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${WeatherFormatting.tr("Peak gust", "Maks hamle", language)}: ${WeatherFormatting.formatWind(peakGust, windUnit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CitrusOrange
                    )
                    Text(
                        text = WeatherFormatting.formatDayAndHour(pointsShown.last().epochSeconds, language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWindArrow(center: Offset, deg: Double, color: Color) {
    val rad = Math.toRadians(deg - 90.0)
    val len = 8f
    val tip = Offset(
        center.x + (cos(rad) * len).toFloat(),
        center.y + (sin(rad) * len).toFloat()
    )
    val tail = Offset(
        center.x - (cos(rad) * len).toFloat(),
        center.y - (sin(rad) * len).toFloat()
    )
    drawLine(color = color, start = tail, end = tip, strokeWidth = 2f, cap = StrokeCap.Round)
    val leftWing = Offset(
        tip.x - (cos(rad - 0.5) * 4.5f).toFloat(),
        tip.y - (sin(rad - 0.5) * 4.5f).toFloat()
    )
    val rightWing = Offset(
        tip.x - (cos(rad + 0.5) * 4.5f).toFloat(),
        tip.y - (sin(rad + 0.5) * 4.5f).toFloat()
    )
    drawLine(color = color, start = tip, end = leftWing, strokeWidth = 2f, cap = StrokeCap.Round)
    drawLine(color = color, start = tip, end = rightWing, strokeWidth = 2f, cap = StrokeCap.Round)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SunPathCard(
    sunriseIso: String?,
    sunsetIso: String?,
    uvNow: Double?,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val sunriseEpoch = remember(sunriseIso) { parseIsoEpoch(sunriseIso) }
    val sunsetEpoch = remember(sunsetIso) { parseIsoEpoch(sunsetIso) }
    val nowEpoch = remember { Instant.now().epochSecond }

    val progress = remember(sunriseEpoch, sunsetEpoch, nowEpoch) {
        if (sunriseEpoch != null && sunsetEpoch != null && sunsetEpoch > sunriseEpoch) {
            ((nowEpoch - sunriseEpoch).toFloat() / (sunsetEpoch - sunriseEpoch).toFloat()).coerceIn(0f, 1f)
        } else {
            0.5f
        }
    }

    val uvColor = when {
        uvNow == null -> MaterialTheme.colorScheme.onSurfaceVariant
        uvNow < 3.0 -> MintEmerald
        uvNow < 6.0 -> CukurovaAmber
        uvNow < 8.0 -> CitrusOrange
        else -> CoralAlert
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = WeatherFormatting.tr("Sun & UV", "Güneş & UV", language),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = uvColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "UV ${uvNow?.roundToInt()?.toString() ?: "--"}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = uvColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 140.dp)
                    .height(116.dp)
            ) {
                val w = size.width
                val h = size.height
                val radius = max(12f, min(w * 0.42f, h - 18f))
                val center = Offset(w / 2f, h - 10f)

                // Horizon line
                drawLine(
                    color = trackColor,
                    start = Offset(center.x - radius - 12f, center.y),
                    end = Offset(center.x + radius + 12f, center.y),
                    strokeWidth = 2f
                )

                // Semicircular arc
                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )

                // Active sun arc
                drawArc(
                    brush = Brush.horizontalGradient(listOf(CukurovaAmber, CitrusOrange)),
                    startAngle = 180f,
                    sweepAngle = 180f * progress,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )

                // Sun marker
                val angleRad = PI * (1.0 - progress.toDouble())
                val sunX = center.x + (radius * cos(angleRad)).toFloat()
                val sunY = center.y - (radius * sin(angleRad)).toFloat()
                drawCircle(
                    color = CukurovaAmber.copy(alpha = 0.28f),
                    radius = 14f,
                    center = Offset(sunX, sunY)
                )
                drawCircle(
                    color = CukurovaAmber,
                    radius = 7f,
                    center = Offset(sunX, sunY)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = WeatherFormatting.tr("Sunrise", "Gün Doğumu", language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = sunriseEpoch?.let { WeatherFormatting.formatHour(it) } ?: "--:--",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = WeatherFormatting.tr("Sunset", "Gün Batımı", language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = sunsetEpoch?.let { WeatherFormatting.formatHour(it) } ?: "--:--",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun parseIsoEpoch(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return runCatching { Instant.parse(iso).epochSecond }
        .recoverCatching {
            LocalDateTime.parse(iso, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .atZone(ZoneId.of("Europe/Istanbul"))
                .toEpochSecond()
        }
        .getOrNull()
}
