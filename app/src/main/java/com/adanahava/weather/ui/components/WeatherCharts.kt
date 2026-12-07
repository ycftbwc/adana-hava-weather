package com.adanahava.weather.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val MetNorwayColor = Color(0xFFFB7185)
private val MgmColor = Color(0xFFF97316)

private fun sourceColor(source: ForecastSource): Color = when (source) {
    ForecastSource.CONSENSUS -> SeyhanCyan
    ForecastSource.ECMWF_IFS -> CukurovaAmber
    ForecastSource.DWD_ICON -> MintEmerald
    ForecastSource.NOAA_GFS -> LavenderModel
    ForecastSource.MET_NORWAY -> MetNorwayColor
    ForecastSource.MGM -> MgmColor
    ForecastSource.METEO_FRANCE -> Color(0xFF60A5FA)
}

@Composable
fun MultiModelTempChart(
    consensus: List<HourlyPoint>,
    perModel: Map<ForecastSource, ModelHourlySeries>,
    visibleSources: Set<ForecastSource>,
    ensemble: List<EnsemblePoint>,
    tempUnit: TempUnit,
    modifier: Modifier = Modifier
) {
    val points48 = remember(consensus) { consensus.take(48) }
    var selectedIndex by remember(points48) { mutableStateOf<Int?>(null) }

    val modelSeries48 = remember(perModel, visibleSources, points48) {
        val sourcesToShow = listOf(
            ForecastSource.ECMWF_IFS,
            ForecastSource.DWD_ICON,
            ForecastSource.NOAA_GFS,
            ForecastSource.MET_NORWAY,
            ForecastSource.MGM
        ).filter { it in visibleSources }

        sourcesToShow.mapNotNull { src ->
            val series = perModel[src] ?: return@mapNotNull null
            val byEpoch = series.points.associateBy { it.epochSeconds }
            val aligned = points48.map { pt -> byEpoch[pt.epochSeconds]?.tempC }
            if (aligned.any { it != null }) src to aligned else null
        }
    }

    val ensembleByEpoch = remember(ensemble) { ensemble.associateBy { it.epochSeconds } }

    val allTempsC = remember(points48, modelSeries48, ensembleByEpoch) {
        buildList {
            points48.forEach { pt ->
                pt.tempC?.let { add(it) }
                ensembleByEpoch[pt.epochSeconds]?.let {
                    add(it.tempP10)
                    add(it.tempP90)
                }
            }
            modelSeries48.forEach { (_, list) ->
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "48h Multi-Model Temperature",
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

            val selectedPt = selectedIndex?.let { idx -> points48.getOrNull(idx) }
            if (selectedPt != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = WeatherFormatting.formatHour(selectedPt.epochSeconds),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SeyhanCyan
                            )
                            Text(
                                text = "Consensus: ${WeatherFormatting.formatTemp(selectedPt.tempC, tempUnit)}",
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

            if (points48.isEmpty() || allTempsC.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No temperature data",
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
                        .pointerInput(points48) {
                            detectTapGestures { offset ->
                                if (points48.size > 1) {
                                    val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                    selectedIndex = (ratio * (points48.size - 1)).roundToInt()
                                }
                            }
                        }
                        .pointerInput(points48) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    if (points48.size > 1) {
                                        val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                        selectedIndex = (ratio * (points48.size - 1)).roundToInt()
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
                        if (points48.size <= 1) 0f else (index.toFloat() / (points48.size - 1)) * w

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
                    points48.forEachIndexed { idx, pt ->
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
                    modelSeries48.forEach { (source, temps) ->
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
                    points48.forEachIndexed { idx, pt ->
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
                        val pt = points48.getOrNull(idx)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val labelIndices = listOf(0, points48.size / 3, (points48.size * 2) / 3, points48.lastIndex)
                        .distinct()
                        .filter { it in points48.indices }
                    labelIndices.forEach { idx ->
                        Text(
                            text = WeatherFormatting.formatHour(points48[idx].epochSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("Consensus", SeyhanCyan)
                    modelSeries48.take(4).forEach { (src, _) ->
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

@Composable
fun PrecipAndProbChart(
    hours: List<HourlyPoint>,
    modifier: Modifier = Modifier
) {
    val points36 = remember(hours) { hours.take(36) }
    val maxMm = remember(points36) {
        max(5.0, points36.maxOfOrNull { it.precipMm ?: 0.0 } ?: 5.0)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "36h Precipitation & Probability",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot("mm", SeyhanCyan)
                    LegendDot("%", CukurovaAmber)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (points36.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No precipitation data",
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
                    val barSlot = w / points36.size
                    val barW = max(3f, barSlot * 0.58f)

                    for (i in 0..2) {
                        val y = h * (i / 2f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }

                    // Precip mm bars
                    points36.forEachIndexed { idx, pt ->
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
                    points36.forEachIndexed { idx, pt ->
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val labelIndices = listOf(0, points36.size / 2, points36.lastIndex)
                        .distinct()
                        .filter { it in points36.indices }
                    labelIndices.forEach { idx ->
                        Text(
                            text = WeatherFormatting.formatHour(points36[idx].epochSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WindAndGustChart(
    hours: List<HourlyPoint>,
    windUnit: WindUnit,
    modifier: Modifier = Modifier
) {
    val points36 = remember(hours) { hours.take(36) }
    val maxWind = remember(points36) {
        max(
            20.0,
            points36.maxOfOrNull { max(it.windSpeedKmh ?: 0.0, it.windGustsKmh ?: 0.0) } ?: 20.0
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wind & Gusts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot("Wind", MintEmerald)
                    LegendDot("Gusts", CitrusOrange)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (points36.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No wind data",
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
                        if (points36.size <= 1) 0f else (idx.toFloat() / (points36.size - 1)) * w

                    fun yFor(kmh: Double): Float =
                        plotH * (1f - (kmh / maxWind).toFloat().coerceIn(0f, 1f))

                    // Gusts curve
                    val gustPath = Path()
                    var gStarted = false
                    points36.forEachIndexed { idx, pt ->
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
                    points36.forEachIndexed { idx, pt ->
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
                    val step = max(1, points36.size / 9)
                    for (idx in points36.indices step step) {
                        val dir = points36[idx].windDirDeg ?: continue
                        drawWindArrow(
                            center = Offset(xFor(idx), h - 10f),
                            deg = dir,
                            color = arrowColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                val peakGust = points36.maxOfOrNull { it.windGustsKmh ?: 0.0 }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = WeatherFormatting.formatHour(points36.first().epochSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Peak gust: ${WeatherFormatting.formatWind(peakGust, windUnit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CitrusOrange
                    )
                    Text(
                        text = WeatherFormatting.formatHour(points36.last().epochSeconds),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                    .height(110.dp)
            ) {
                val w = size.width
                val h = size.height
                val radius = min(w * 0.42f, h - 18f)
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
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
                Column(horizontalAlignment = Alignment.End) {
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
