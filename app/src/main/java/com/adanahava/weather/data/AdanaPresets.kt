package com.adanahava.weather.data

import com.adanahava.weather.domain.model.MgmStationMeta
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.WeatherCode

object AdanaPresets {

    val defaultLocations: List<SavedLocation> = listOf(
        SavedLocation(
            id = "seyhan_cukurova_barajyolu",
            name = "Seyhan – Çukurova Border (Barajyolu / Duygu)",
            district = "Seyhan / Çukurova",
            neighborhood = "Barajyolu · Duygu Kafe · Mahfesığmaz South",
            latitude = 37.0185,
            longitude = 35.3025,
            elevationMeters = 52,
            isHybridZone = true,
            note = "Transitional urban-ridge corridor between flat Seyhan (20m) and elevated Çukurova (165m)."
        ),
        SavedLocation(
            id = "seyhan_cukurova_turgutozal",
            name = "Turgut Özal – Tellidere Border",
            district = "Çukurova / Seyhan",
            neighborhood = "Turgut Özal Blv · Tellidere · Gürselpaşa",
            latitude = 37.0320,
            longitude = 35.2910,
            elevationMeters = 85,
            isHybridZone = true,
            note = "Mid-slope ridge exposed to Seyhan Dam lake breeze and urban heat gradient."
        ),
        SavedLocation(
            id = "cukurova_kurttepe",
            name = "Çukurova (Kurttepe / Toros / Güzelyalı)",
            district = "Çukurova",
            neighborhood = "Kurttepe · Toros · Güzelyalı",
            latitude = 37.0520,
            longitude = 35.2710,
            elevationMeters = 145,
            isHybridZone = false,
            note = "Elevated northern plateau adjacent to Seyhan Dam Lake; often 1.5–2.5°C cooler than Seyhan."
        ),
        SavedLocation(
            id = "cukurova_saricam_balcali",
            name = "Balcalı / ÇÜ Campus (Çukurova – Sarıçam)",
            district = "Sarıçam / Çukurova",
            neighborhood = "Balcalı · Çukurova Üniversitesi",
            latitude = 37.0580,
            longitude = 35.3530,
            elevationMeters = 110,
            isHybridZone = true,
            note = "Lakeside university ridge straddling Çukurova and Sarıçam across Seyhan Reservoir."
        ),
        SavedLocation(
            id = "saricam_merkez",
            name = "Sarıçam (Sofulu / Gültepe / Osmangazi)",
            district = "Sarıçam",
            neighborhood = "Sofulu · Gültepe · Osmangazi",
            latitude = 37.0397,
            longitude = 35.3669,
            elevationMeters = 80,
            isHybridZone = false,
            note = "Eastern foothills with faster nocturnal cooling and stronger northerly drainage winds."
        ),
        SavedLocation(
            id = "saricam_yuregir_buruk",
            name = "Sarıçam – Yüreğir Border (Buruk / İncirlik)",
            district = "Sarıçam / Yüreğir",
            neighborhood = "Buruk · İncirlik · Yeşiltepe",
            latitude = 37.0200,
            longitude = 35.3950,
            elevationMeters = 58,
            isHybridZone = true,
            note = "Eastern plain corridor bridging Sarıçam foothills and Yüreğir/İncirlik."
        ),
        SavedLocation(
            id = "seyhan_merkez",
            name = "Seyhan Merkez (Atatürk Parkı / Reşatbey)",
            district = "Seyhan",
            neighborhood = "Reşatbey · Cemalpaşa · Kuruköprü",
            latitude = 36.9910,
            longitude = 35.3250,
            elevationMeters = 24,
            isHybridZone = false,
            note = "Dense urban core on the Seyhan alluvial plain; strongest daytime heat island."
        ),
        SavedLocation(
            id = "yuregir_merkez",
            name = "Yüreğir Merkez",
            district = "Yüreğir",
            neighborhood = "Sinanpaşa · Yavuzlar · Akıncılar",
            latitude = 36.9950,
            longitude = 35.3490,
            elevationMeters = 23,
            isHybridZone = false,
            note = "East bank of Seyhan River; flat plain station with full pressure & rain sensors."
        )
    )

    // Fallback catalog of Adana MGM stations in case ililcesi endpoint is temporarily unreachable
    val fallbackMgmStations: List<MgmStationMeta> = listOf(
        MgmStationMeta(90101, 19272, 17352, 90101, "Seyhan", 36.9838, 35.2980, 20),
        MgmStationMeta(90107, 18268, 17352, 90101, "Çukurova", 37.0578, 35.2614, 165),
        MgmStationMeta(90115, 18270, 17352, 90101, "Sarıçam", 37.0397, 35.3669, 80),
        MgmStationMeta(90104, 17351, 17352, 90101, "Yüreğir", 37.0041, 35.3443, 23),
        MgmStationMeta(90116, 17352, 17352, 90101, "Adana Şakirpaşa Havalimanı", 36.9838, 35.2980, 20),
        MgmStationMeta(90117, 17350, 17352, 90101, "İncirlik Havalimanı", 37.0041, 35.3443, 65),
        MgmStationMeta(90110, 17936, null, 90110, "Karaisalı", 37.2506, 35.0628, 240),
        MgmStationMeta(90106, 17960, null, 90106, "Ceyhan", 37.0153, 35.7955, 30),
        MgmStationMeta(90111, 17981, null, 90111, "Karataş", 36.5683, 35.3894, 22),
        MgmStationMeta(90112, 17908, null, 90112, "Kozan", 37.4337, 35.8188, 112),
        MgmStationMeta(90109, 18055, null, 90109, "İmamoğlu", 37.2425, 35.6444, 89)
    )

    fun mapMgmHadiseCode(code: String?): Triple<WeatherCode, String, String> {
        return when (code?.trim()?.uppercase()) {
            "A" -> Triple(WeatherCode.CLEAR, "Clear Sky", "Açık")
            "AB" -> Triple(WeatherCode.PARTLY_CLOUDY, "Mostly Clear", "Az Bulutlu")
            "PB" -> Triple(WeatherCode.PARTLY_CLOUDY, "Partly Cloudy", "Parçalı Bulutlu")
            "CB" -> Triple(WeatherCode.CLOUDY, "Mostly Cloudy", "Çok Bulutlu")
            "HY" -> Triple(WeatherCode.DRIZZLE, "Light Rain", "Hafif Yağmurlu")
            "Y", "HHY" -> Triple(WeatherCode.RAIN, "Rain", "Yağmurlu")
            "KY" -> Triple(WeatherCode.HEAVY_RAIN, "Heavy Rain", "Kuvvetli Yağmurlu")
            "KKY" -> Triple(WeatherCode.SLEET, "Sleet", "Karla Karışık Yağmurlu")
            "HKY" -> Triple(WeatherCode.SNOW, "Light Snow", "Hafif Kar Yağışlı")
            "K" -> Triple(WeatherCode.SNOW, "Snow", "Kar Yağışlı")
            "KYK", "YKY" -> Triple(WeatherCode.SNOW, "Heavy Snow", "Yoğun Kar Yağışlı")
            "HSY" -> Triple(WeatherCode.DRIZZLE, "Light Showers", "Hafif Sağanak Yağışlı")
            "SY", "MSY" -> Triple(WeatherCode.RAIN, "Rain Showers", "Sağanak Yağışlı")
            "KSY" -> Triple(WeatherCode.HEAVY_RAIN, "Heavy Showers", "Kuvvetli Sağanak Yağışlı")
            "DY" -> Triple(WeatherCode.HAIL, "Hail", "Dolu")
            "GSY" -> Triple(WeatherCode.THUNDERSTORM, "Thunderstorm", "Gökgürültülü Sağanak")
            "KGY" -> Triple(WeatherCode.THUNDERSTORM, "Severe Thunderstorm", "Kuvvetli Gökgürültülü Sağanak")
            "SIS" -> Triple(WeatherCode.FOG, "Fog", "Sisli")
            "PUS" -> Triple(WeatherCode.HAZE, "Mist", "Puslu")
            "DNM" -> Triple(WeatherCode.HAZE, "Haze / Smoke", "Dumanlı")
            "KF" -> Triple(WeatherCode.WINDY, "Dust / Sand Storm", "Toz veya Kum Fırtınası")
            "R", "GKR", "KKR" -> Triple(WeatherCode.WINDY, "Windy", "Rüzgarlı")
            "SCK" -> Triple(WeatherCode.CLEAR, "Hot", "Sıcak")
            "SGK" -> Triple(WeatherCode.CLOUDY, "Cold", "Soğuk")
            else -> Triple(WeatherCode.PARTLY_CLOUDY, "Variable", "Değişken")
        }
    }

    fun mapWmoCode(code: Int?): Triple<WeatherCode, String, String> {
        return when (code) {
            0 -> Triple(WeatherCode.CLEAR, "Clear Sky", "Açık")
            1 -> Triple(WeatherCode.PARTLY_CLOUDY, "Mainly Clear", "Az Bulutlu")
            2 -> Triple(WeatherCode.PARTLY_CLOUDY, "Partly Cloudy", "Parçalı Bulutlu")
            3 -> Triple(WeatherCode.CLOUDY, "Overcast", "Çok Bulutlu")
            45, 48 -> Triple(WeatherCode.FOG, "Fog", "Sisli")
            51, 53, 55, 56, 57 -> Triple(WeatherCode.DRIZZLE, "Drizzle", "Çisenti")
            61, 63, 80, 81 -> Triple(WeatherCode.RAIN, "Rain", "Yağmurlu")
            65, 82 -> Triple(WeatherCode.HEAVY_RAIN, "Heavy Rain", "Kuvvetli Yağmur")
            66, 67 -> Triple(WeatherCode.SLEET, "Freezing Rain", "Dondurucu Yağmur")
            71, 73, 75, 77, 85, 86 -> Triple(WeatherCode.SNOW, "Snow", "Kar Yağışlı")
            95 -> Triple(WeatherCode.THUNDERSTORM, "Thunderstorm", "Gökgürültülü Sağanak")
            96, 99 -> Triple(WeatherCode.HAIL, "Thunderstorm with Hail", "Dolu / Fırtına")
            else -> Triple(WeatherCode.PARTLY_CLOUDY, "Partly Cloudy", "Parçalı Bulutlu")
        }
    }
}
