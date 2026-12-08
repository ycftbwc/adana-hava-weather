package com.adanahava.weather

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adanahava.weather.ui.WeatherViewModel
import com.adanahava.weather.ui.components.WeatherFormatting.tr
import com.adanahava.weather.ui.screens.AiAgentScreen
import com.adanahava.weather.ui.screens.AirAviationScreen
import com.adanahava.weather.ui.screens.LocationPickerSheet
import com.adanahava.weather.ui.screens.ModelsHourlyScreen
import com.adanahava.weather.ui.screens.RadarStationsScreen
import com.adanahava.weather.ui.screens.SettingsSheet
import com.adanahava.weather.ui.screens.TodayScreen
import com.adanahava.weather.ui.theme.AdanaHavaTheme
import com.adanahava.weather.ui.theme.CukurovaAmber
import com.adanahava.weather.ui.theme.SeyhanCyan
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AdanaHavaTheme(darkTheme = true) {
                AdanaHavaApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdanaHavaApp(viewModel: WeatherViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val lang = state.settings.language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val ok = viewModel.useDeviceGpsLocation()
            showLocationSheet = false
            if (!ok) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        tr(
                            "No cached GPS fix yet; try selecting a zone or station.",
                            "GPS konumu henüz alınamadı; bölge veya istasyon seçebilirsiniz.",
                            lang
                        )
                    )
                }
            }
        }
    }

    val requestGps = {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            val ok = viewModel.useDeviceGpsLocation()
            showLocationSheet = false
            if (!ok) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        tr(
                            "No cached GPS fix yet; try selecting a zone or station.",
                            "GPS konumu henüz alınamadı; bölge veya istasyon seçebilirsiniz.",
                            lang
                        )
                    )
                }
            }
        } else {
            gpsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(
                        modifier = Modifier.clickable { showLocationSheet = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = if (state.activeLocation.isHybridZone) CukurovaAmber else SeyhanCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = state.activeLocation.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Change Location",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${state.activeLocation.district} · ${state.report?.resolvedElevationM ?: state.activeLocation.elevationMeters}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshWeather() }) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                        }
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        bottomBar = {
            val density = LocalDensity.current
            val cappedNavDensity = Density(
                density = density.density,
                fontScale = density.fontScale.coerceAtMost(1.2f)
            )
            CompositionLocalProvider(LocalDensity provides cappedNavDensity) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.WbSunny, contentDescription = null) },
                        label = {
                            Text(
                                text = tr("Today", "Bugün", lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.ShowChart, contentDescription = null) },
                        label = {
                            Text(
                                text = tr("Models", "Modeller", lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.CellTower, contentDescription = null) },
                        label = {
                            Text(
                                text = tr("Stations", "İstasyon", lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Rounded.Air, contentDescription = null) },
                        label = {
                            Text(
                                text = tr("Air/Met", "Hava/MET", lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                        label = {
                            Text(
                                text = tr("AI", "Yapay Zeka", lang),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (selectedTab) {
            0 -> TodayScreen(
                report = state.report,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                settings = state.settings,
                onRefresh = { viewModel.refreshWeather() },
                onOpenLocations = { showLocationSheet = true },
                onOpenAiAgent = { prefillPrompt ->
                    selectedTab = 4
                    if (prefillPrompt.isNotBlank() && state.settings.geminiApiKey.isNotBlank()) {
                        viewModel.sendAiMessage(prefillPrompt)
                    }
                },
                modifier = contentModifier
            )
            1 -> ModelsHourlyScreen(
                report = state.report,
                settings = state.settings,
                modifier = contentModifier
            )
            2 -> RadarStationsScreen(
                report = state.report,
                settings = state.settings,
                onSelectPinLocation = { lat, lon, label ->
                    viewModel.selectCustomPin(lat, lon, label)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            tr("Computing microclimate for $label...", "$label için mikroklima hesaplanıyor...", lang)
                        )
                    }
                },
                modifier = contentModifier
            )
            3 -> AirAviationScreen(
                report = state.report,
                settings = state.settings,
                modifier = contentModifier
            )
            4 -> AiAgentScreen(
                report = state.report,
                settings = state.settings,
                messages = state.chatMessages,
                isThinking = state.isAiThinking,
                suggestedPrompts = viewModel.suggestedPrompts(),
                onSendMessage = { viewModel.sendAiMessage(it) },
                onClearChat = { viewModel.clearChat() },
                onOpenSettings = { showSettingsSheet = true },
                modifier = contentModifier
            )
        }
    }

    if (showLocationSheet) {
        LocationPickerSheet(
            savedLocations = state.savedLocations,
            selectedLocationId = state.activeLocation.id,
            searchResults = state.searchResults,
            isSearching = state.isSearchingLocations,
            language = lang,
            onSearchQuery = { viewModel.searchLocations(it) },
            onSelectLocation = { loc ->
                viewModel.selectLocation(loc)
                showLocationSheet = false
            },
            onRequestGps = requestGps,
            onDismiss = { showLocationSheet = false }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = state.settings,
            onSaveGeminiConfig = { key, model ->
                viewModel.saveGeminiConfig(key, model)
                showSettingsSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar(
                        tr("Gemini AI settings saved", "Gemini yapay zeka ayarları kaydedildi", lang)
                    )
                }
            },
            onSaveAccuWeatherKey = { viewModel.setAccuWeatherKey(it) },
            onSetUnits = { t, w -> viewModel.setUnits(t, w) },
            onSetLanguage = { viewModel.setLanguage(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
