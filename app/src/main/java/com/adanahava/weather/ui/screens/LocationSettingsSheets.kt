package com.adanahava.weather.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.adanahava.weather.domain.model.AppLanguage
import com.adanahava.weather.domain.model.SavedLocation
import com.adanahava.weather.domain.model.TempUnit
import com.adanahava.weather.domain.model.UserSettings
import com.adanahava.weather.domain.model.WindUnit
import com.adanahava.weather.ui.components.WeatherFormatting
import com.adanahava.weather.ui.components.WeatherFormatting.tr
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.SeyhanCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
    savedLocations: List<SavedLocation>,
    selectedLocationId: String,
    searchResults: List<SavedLocation>,
    isSearching: Boolean,
    language: AppLanguage,
    onSearchQuery: (String) -> Unit,
    onSelectLocation: (SavedLocation) -> Unit,
    onRequestGps: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Adana Zones & Locations", "Adana Bölgeleri ve Konumlar", language),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = onRequestGps,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Use Current GPS Position (Exact Microclimate)", "Mevcut GPS Konumunu Kullan", language))
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onSearchQuery(it)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(tr("Search neighborhood, district, or city...", "Mahalle, ilçe veya şehir ara...", language))
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (query.isNotBlank() && searchResults.isNotEmpty()) {
                    item {
                        Text(
                            text = tr("Search Results", "Arama Sonuçları", language),
                            style = MaterialTheme.typography.labelMedium,
                            color = SeyhanCyan
                        )
                    }
                    items(searchResults, key = { "search_${it.id}" }) { loc ->
                        LocationRowCard(
                            location = loc,
                            selected = loc.id == selectedLocationId,
                            language = language,
                            onClick = { onSelectLocation(loc) }
                        )
                    }
                    item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }
                }

                item {
                    Text(
                        text = tr("Adana Hybrid & District Presets", "Adana Hibrit ve İlçe Noktaları", language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(savedLocations, key = { it.id }) { loc ->
                    LocationRowCard(
                        location = loc,
                        selected = loc.id == selectedLocationId,
                        language = language,
                        onClick = { onSelectLocation(loc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationRowCard(
    location: SavedLocation,
    selected: Boolean,
    language: AppLanguage,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (location.isHybridZone) Icons.Rounded.Layers else Icons.Rounded.Place,
                contentDescription = null,
                tint = if (location.isHybridZone) CukurovaAmber else SeyhanCyan
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = location.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (location.neighborhood.isNotBlank()) {
                    Text(
                        text = location.neighborhood,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${String.format("%.4f", location.latitude)}, ${String.format("%.4f", location.longitude)} · ${location.elevationMeters}m" +
                        if (location.isHybridZone) " · ${tr("Hybrid Zone", "Hibrit Bölge", language)}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (location.isHybridZone) CukurovaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = SeyhanCyan)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: UserSettings,
    onSaveGeminiConfig: (String, String) -> Unit,
    onSaveAccuWeatherKey: (String) -> Unit = {},
    onSetUnits: (TempUnit, WindUnit) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var apiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var model by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var showKey by remember { mutableStateOf(false) }
    var accuKey by remember(settings.accuWeatherApiKey) { mutableStateOf(settings.accuWeatherApiKey) }
    var showAccuKey by remember { mutableStateOf(false) }

    val modelPresets = listOf("gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.5-pro")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Settings & AI Key", "Ayarlar ve Yapay Zeka Anahtarı", settings.language),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Text(
                text = tr("Gemini Weather AI (Bring Your Own Key)", "Gemini Hava Asistanı (Kendi Anahtarın)", settings.language),
                style = MaterialTheme.typography.titleMedium,
                color = SeyhanCyan
            )
            Text(
                text = tr(
                    "Stored locally on your device. Free keys are available at aistudio.google.com.",
                    "Yalnızca cihazınızda saklanır. Ücretsiz anahtarı aistudio.google.com adresinden alabilirsiniz.",
                    settings.language
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Gemini API Key") },
                placeholder = { Text("AIza...") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    AssistChip(
                        onClick = { showKey = !showKey },
                        label = { Text(if (showKey) "Hide" else "Show") }
                    )
                }
            )

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(tr("Gemini Model", "Gemini Modeli", settings.language)) }
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                modelPresets.forEach { preset ->
                    FilterChip(
                        selected = model.trim() == preset,
                        onClick = { model = preset },
                        label = { Text(preset) }
                    )
                }
            }

            Button(
                onClick = {
                    onSaveGeminiConfig(apiKey, model)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(tr("Save Gemini Config", "Gemini Ayarını Kaydet", settings.language))
            }

            HorizontalDivider()

            Text(
                text = tr("Units & Language", "Birimler ve Dil", settings.language),
                style = MaterialTheme.typography.titleMedium
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.tempUnit == TempUnit.CELSIUS,
                    onClick = { onSetUnits(TempUnit.CELSIUS, settings.windUnit) },
                    label = { Text("°C") }
                )
                FilterChip(
                    selected = settings.tempUnit == TempUnit.FAHRENHEIT,
                    onClick = { onSetUnits(TempUnit.FAHRENHEIT, settings.windUnit) },
                    label = { Text("°F") }
                )
                FilterChip(
                    selected = settings.windUnit == WindUnit.KMH,
                    onClick = { onSetUnits(settings.tempUnit, WindUnit.KMH) },
                    label = { Text("km/h") }
                )
                FilterChip(
                    selected = settings.windUnit == WindUnit.MS,
                    onClick = { onSetUnits(settings.tempUnit, WindUnit.MS) },
                    label = { Text("m/s") }
                )
                FilterChip(
                    selected = settings.windUnit == WindUnit.KNOTS,
                    onClick = { onSetUnits(settings.tempUnit, WindUnit.KNOTS) },
                    label = { Text("kt") }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.language == AppLanguage.EN,
                    onClick = { onSetLanguage(AppLanguage.EN) },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = settings.language == AppLanguage.TR,
                    onClick = { onSetLanguage(AppLanguage.TR) },
                    label = { Text("Türkçe") }
                )
            }

            HorizontalDivider()

            Text(
                text = WeatherFormatting.tr(
                    "AccuWeather API Key (Optional Override)",
                    "AccuWeather API Anahtarı (İsteğe Bağlı)",
                    settings.language
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = WeatherFormatting.tr(
                    "Breezy Weather's public Enterprise key is active by default. Enter your own key only if you want to override it.",
                    "Breezy Weather'ın herkese açık Enterprise anahtarı varsayılan olarak etkindir. Yalnızca üzerine yazmak isterseniz kendi anahtarınızı girin.",
                    settings.language
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = accuKey,
                onValueChange = { accuKey = it },
                label = {
                    Text(
                        WeatherFormatting.tr(
                            "AccuWeather API Key",
                            "AccuWeather API Anahtarı",
                            settings.language
                        )
                    )
                },
                singleLine = true,
                visualTransformation = if (showAccuKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showAccuKey = !showAccuKey }) {
                        Icon(
                            imageVector = if (showAccuKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSaveAccuWeatherKey(accuKey.trim()) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    WeatherFormatting.tr(
                        "Save AccuWeather Key",
                        "AccuWeather Anahtarını Kaydet",
                        settings.language
                    )
                )
            }
        }
    }
}
