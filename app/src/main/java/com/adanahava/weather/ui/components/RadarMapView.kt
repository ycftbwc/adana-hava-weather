package com.adanahava.weather.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adanahava.weather.data.remote.HttpClientProvider
import com.adanahava.weather.domain.model.MgmStationObservation
import com.adanahava.weather.domain.model.RadarInfo
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.ui.theme.AdanaNavyCard
import com.adanahava.weather.ui.theme.AdanaNavyDeep
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.SeyhanCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private object RadarTileCache {
    val baseTiles = LruCache<String, ImageBitmap>(120)
    val radarTiles = LruCache<String, ImageBitmap>(120)
}

private fun latLonToTileFraction(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val x = (lon + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

private fun tileFractionToLatLon(x: Double, y: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val lon = x / n * 360.0 - 180.0
    val latRad = atan(sinh(PI * (1.0 - 2.0 * y / n)))
    val lat = Math.toDegrees(latRad)
    return lat.coerceIn(-85.0511, 85.0511) to lon.coerceIn(-180.0, 180.0)
}

private suspend fun fetchTileBitmap(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AdanaHava/1.0")
            .build()
        HttpClientProvider.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }.getOrNull()
}

@Composable
fun AdanaRadarMapView(
    centerLat: Double,
    centerLon: Double,
    stations: List<MgmStationObservation>,
    radarInfo: RadarInfo?,
    activeFrameIndex: Int,
    showRadar: Boolean,
    tempUnit: TempUnit,
    onSelectCoordinate: (Double, Double, String) -> Unit,
    onSelectStation: (MgmStationObservation) -> Unit,
    modifier: Modifier = Modifier
) {
    var zoom by remember { mutableIntStateOf(11) }
    var mapCenterLat by remember(centerLat) { mutableDoubleStateOf(centerLat) }
    var mapCenterLon by remember(centerLon) { mutableDoubleStateOf(centerLon) }
    var tileTick by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val tileSizePx = with(density) { 220.dp.toPx() }

    val allFrames = remember(radarInfo) {
        if (radarInfo == null) emptyList()
        else radarInfo.pastFrames + radarInfo.nowcastFrames
    }
    val activeFrame = remember(allFrames, activeFrameIndex) {
        if (allFrames.isEmpty()) null
        else allFrames[activeFrameIndex.coerceIn(0, allFrames.lastIndex)]
    }

    val pulseTransition = rememberInfiniteTransition(label = "pin_pulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 8f,
        targetValue = 26f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AdanaNavyDeep)
            .border(1.dp, SeyhanCyan.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val (centerTileX, centerTileY) = latLonToTileFraction(mapCenterLat, mapCenterLon, zoom)
        val tilesHalfX = (widthPx / (2f * tileSizePx)).toInt() + 1
        val tilesHalfY = (heightPx / (2f * tileSizePx)).toInt() + 1
        val baseTileX = floor(centerTileX).toInt()
        val baseTileY = floor(centerTileY).toInt()
        val maxTileIndex = (1 shl zoom) - 1

        val visibleTiles = remember(baseTileX, baseTileY, tilesHalfX, tilesHalfY, zoom) {
            buildList {
                for (dx in -tilesHalfX..tilesHalfX) {
                    for (dy in -tilesHalfY..tilesHalfY) {
                        val tx = ((baseTileX + dx) % (maxTileIndex + 1) + (maxTileIndex + 1)) % (maxTileIndex + 1)
                        val ty = baseTileY + dy
                        if (ty in 0..maxTileIndex) {
                            add(Triple(baseTileX + dx, tx, ty))
                        }
                    }
                }
            }
        }

        LaunchedEffect(visibleTiles, zoom, showRadar, activeFrame?.path) {
            visibleTiles.forEach { (_, tx, ty) ->
                val baseKey = "$zoom/$tx/$ty"
                if (RadarTileCache.baseTiles.get(baseKey) == null) {
                    launch {
                        val bmp = fetchTileBitmap("https://a.basemaps.cartocdn.com/dark_all/$zoom/$tx/$ty.png")
                            ?: fetchTileBitmap("https://tile.openstreetmap.org/$zoom/$tx/$ty.png")
                        if (bmp != null) {
                            RadarTileCache.baseTiles.put(baseKey, bmp)
                            tileTick++
                        }
                    }
                }
                if (showRadar && radarInfo != null && activeFrame != null) {
                    val radarKey = "${activeFrame.path}/$zoom/$tx/$ty"
                    if (RadarTileCache.radarTiles.get(radarKey) == null) {
                        launch {
                            val host = radarInfo.host.trimEnd('/')
                            val url = "$host${activeFrame.path}/256/$zoom/$tx/$ty/2/1_1.png"
                            val bmp = fetchTileBitmap(url)
                            if (bmp != null) {
                                RadarTileCache.radarTiles.put(radarKey, bmp)
                                tileTick++
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val (cx, cy) = latLonToTileFraction(mapCenterLat, mapCenterLon, zoom)
                        val nx = cx - dragAmount.x / tileSizePx
                        val ny = cy - dragAmount.y / tileSizePx
                        val (nLat, nLon) = tileFractionToLatLon(nx, ny, zoom)
                        mapCenterLat = nLat
                        mapCenterLon = nLon
                    }
                }
                .pointerInput(zoom, mapCenterLat, mapCenterLon) {
                    detectTapGestures { offset ->
                        val (cx, cy) = latLonToTileFraction(mapCenterLat, mapCenterLon, zoom)
                        val tapX = cx + (offset.x - widthPx / 2f) / tileSizePx
                        val tapY = cy + (offset.y - heightPx / 2f) / tileSizePx
                        val (lat, lon) = tileFractionToLatLon(tapX, tapY, zoom)
                        onSelectCoordinate(lat, lon, "Custom Map Pin")
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Read tileTick to trigger redraw when async tiles finish loading
                @Suppress("UNUSED_VARIABLE")
                val tick = tileTick

                visibleTiles.forEach { (worldX, tx, ty) ->
                    val left = widthPx / 2f + (worldX - centerTileX).toFloat() * tileSizePx
                    val top = heightPx / 2f + (ty - centerTileY).toFloat() * tileSizePx
                    val dstOffset = IntOffset(left.roundToInt(), top.roundToInt())
                    val dstSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1)

                    val baseBmp = RadarTileCache.baseTiles.get("$zoom/$tx/$ty")
                    if (baseBmp != null) {
                        drawImage(
                            image = baseBmp,
                            dstOffset = dstOffset,
                            dstSize = dstSize
                        )
                    }

                    if (showRadar && activeFrame != null) {
                        val radarBmp = RadarTileCache.radarTiles.get("${activeFrame.path}/$zoom/$tx/$ty")
                        if (radarBmp != null) {
                            drawImage(
                                image = radarBmp,
                                dstOffset = dstOffset,
                                dstSize = dstSize,
                                alpha = 0.72f
                            )
                        }
                    }
                }

                // Active target pin (pulsing cyan crosshair)
                val (pinTx, pinTy) = latLonToTileFraction(centerLat, centerLon, zoom)
                val pinX = widthPx / 2f + (pinTx - centerTileX).toFloat() * tileSizePx
                val pinY = heightPx / 2f + (pinTy - centerTileY).toFloat() * tileSizePx
                if (pinX in -40f..(widthPx + 40f) && pinY in -40f..(heightPx + 40f)) {
                    val pinOffset = Offset(pinX, pinY)
                    drawCircle(
                        color = SeyhanCyan.copy(alpha = pulseAlpha),
                        radius = pulseRadius,
                        center = pinOffset,
                        style = Stroke(width = 2.5f)
                    )
                    drawCircle(
                        color = SeyhanCyan,
                        radius = 5.5f,
                        center = pinOffset
                    )
                    drawLine(
                        color = SeyhanCyan.copy(alpha = 0.85f),
                        start = Offset(pinX - 12f, pinY),
                        end = Offset(pinX + 12f, pinY),
                        strokeWidth = 1.8f
                    )
                    drawLine(
                        color = SeyhanCyan.copy(alpha = 0.85f),
                        start = Offset(pinX, pinY - 12f),
                        end = Offset(pinX, pinY + 12f),
                        strokeWidth = 1.8f
                    )
                }
            }

            // MGM Station Badges
            stations.forEach { station ->
                val (stX, stY) = latLonToTileFraction(station.latitude, station.longitude, zoom)
                val px = widthPx / 2f + (stX - centerTileX).toFloat() * tileSizePx
                val py = heightPx / 2f + (stY - centerTileY).toFloat() * tileSizePx

                if (px in 20f..(widthPx - 20f) && py in 20f..(heightPx - 20f)) {
                    val tempStr = if (station.tempC != null) {
                        val v = WeatherFormatting.convertTemp(station.tempC, tempUnit)
                        String.format(Locale.US, "%.1f°", v)
                    } else {
                        "--°"
                    }
                    Surface(
                        color = AdanaNavyCard.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset((px - 42).roundToInt(), (py - 14).roundToInt()) }
                            .border(1.dp, CukurovaAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable { onSelectStation(station) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${station.districtName.take(9)} $tempStr",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (station.windDirDeg != null) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Navigation,
                                    contentDescription = null,
                                    tint = SeyhanCyan,
                                    modifier = Modifier
                                        .size(11.dp)
                                        .rotate(station.windDirDeg.toFloat())
                                )
                            }
                        }
                    }
                }
            }

            // Zoom & Recenter Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                IconButton(
                    onClick = {
                        mapCenterLat = centerLat
                        mapCenterLon = centerLon
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AdanaNavyCard.copy(alpha = 0.9f))
                        .border(1.dp, SeyhanCyan.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Recenter",
                        tint = SeyhanCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { if (zoom < 13) zoom++ },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AdanaNavyCard.copy(alpha = 0.9f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Zoom in",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { if (zoom > 9) zoom-- },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AdanaNavyCard.copy(alpha = 0.9f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Zoom out",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
