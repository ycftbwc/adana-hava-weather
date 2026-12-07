package com.adanahava.weather.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.domain.model.WeatherCode
import com.adanahava.weather.domain.model.WindUnit
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.LavenderModel
import com.adanahava.weather.ui.theme.SeyhanCyan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object WeatherFormatting {
    private val istanbulZone: ZoneId = ZoneId.of("Europe/Istanbul")

    fun convertTemp(celsius: Double, unit: TempUnit): Double =
        if (unit == TempUnit.FAHRENHEIT) celsius * 9.0 / 5.0 + 32.0 else celsius

    fun formatTemp(celsius: Double?, unit: TempUnit, decimals: Int = 1): String {
        if (celsius == null) return "--"
        val v = convertTemp(celsius, unit)
        val suffix = if (unit == TempUnit.FAHRENHEIT) "°F" else "°C"
        return if (decimals == 0) "${v.roundToInt()}$suffix" else String.format(Locale.US, "%.${decimals}f%s", v, suffix)
    }

    fun formatTempShort(celsius: Double?, unit: TempUnit): String {
        if (celsius == null) return "--"
        return "${convertTemp(celsius, unit).roundToInt()}°"
    }

    fun formatWind(kmh: Double?, unit: WindUnit): String {
        if (kmh == null) return "--"
        return when (unit) {
            WindUnit.KMH -> "${kmh.roundToInt()} km/h"
            WindUnit.MS -> String.format(Locale.US, "%.1f m/s", kmh / 3.6)
            WindUnit.KNOTS -> "${(kmh / 1.852).roundToInt()} kt"
        }
    }

    fun compassDir(deg: Double?): String {
        if (deg == null) return "--"
        val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val idx = (((deg % 360.0) + 360.0) % 360.0 / 22.5).roundToInt() % 16
        return dirs[idx]
    }

    fun formatHour(epochSeconds: Long): String {
        return Instant.ofEpochSecond(epochSeconds)
            .atZone(istanbulZone)
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    fun formatShortDayTag(epochSeconds: Long, language: AppLanguage): String {
        val targetDate = Instant.ofEpochSecond(epochSeconds).atZone(istanbulZone).toLocalDate()
        val today = LocalDate.now(istanbulZone)
        return when (targetDate) {
            today -> if (language == AppLanguage.TR) "Bugün" else "Today"
            today.plusDays(1) -> if (language == AppLanguage.TR) "Yarın" else "Tomorrow"
            else -> {
                val locale = if (language == AppLanguage.TR) Locale("tr", "TR") else Locale.ENGLISH
                targetDate.format(DateTimeFormatter.ofPattern("EEE dd", locale))
            }
        }
    }

    fun formatDayAndHour(epochSeconds: Long, language: AppLanguage): String {
        return "${formatShortDayTag(epochSeconds, language)} ${formatHour(epochSeconds)}"
    }

    fun formatDayLabel(dateIso: String, language: AppLanguage): String {
        return runCatching {
            val d = LocalDate.parse(dateIso.take(10))
            val locale = if (language == AppLanguage.TR) Locale("tr", "TR") else Locale.ENGLISH
            d.format(DateTimeFormatter.ofPattern("EEE dd MMM", locale))
        }.getOrDefault(dateIso)
    }

    fun weatherIcon(code: WeatherCode): ImageVector = when (code) {
        WeatherCode.CLEAR -> Icons.Rounded.WbSunny
        WeatherCode.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
        WeatherCode.CLOUDY -> Icons.Rounded.Cloud
        WeatherCode.FOG, WeatherCode.HAZE -> Icons.Rounded.Dehaze
        WeatherCode.DRIZZLE -> Icons.Rounded.Grain
        WeatherCode.RAIN, WeatherCode.HEAVY_RAIN -> Icons.Rounded.WaterDrop
        WeatherCode.SLEET, WeatherCode.SNOW -> Icons.Rounded.AcUnit
        WeatherCode.HAIL, WeatherCode.THUNDERSTORM -> Icons.Rounded.Thunderstorm
        WeatherCode.WINDY -> Icons.Rounded.Air
    }

    fun weatherTint(code: WeatherCode): Color = when (code) {
        WeatherCode.CLEAR -> CukurovaAmber
        WeatherCode.PARTLY_CLOUDY -> Color(0xFFFCD34D)
        WeatherCode.CLOUDY -> Color(0xFF94A3B8)
        WeatherCode.FOG, WeatherCode.HAZE -> Color(0xFFCBD5E1)
        WeatherCode.DRIZZLE, WeatherCode.RAIN, WeatherCode.HEAVY_RAIN -> SeyhanCyan
        WeatherCode.SLEET, WeatherCode.SNOW -> Color(0xFFE0F2FE)
        WeatherCode.HAIL, WeatherCode.THUNDERSTORM -> LavenderModel
        WeatherCode.WINDY -> Color(0xFF34D399)
    }

    fun tr(en: String, tr: String, lang: AppLanguage): String =
        if (lang == AppLanguage.TR) tr else en
}
