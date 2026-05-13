package com.example.weatherforecastapp.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.weatherforecastapp.network.models.ForecastItem
import com.example.weatherforecastapp.network.models.HourlyForecastItem
import com.example.weatherforecastapp.network.models.TomorrowForecast
import com.example.weatherforecastapp.network.models.WeatherResponse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class WeatherTab(val label: String) {
    Home("Home"),
    Search("Search"),
    Tomorrow("Tomorrow")
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun WeatherScreen(
    viewModel: WeatherViewModel,
    onCurrentLocationClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableStateOf(WeatherTab.Home) }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedWeatherBackground(state.homeWeather?.weather?.firstOrNull()?.description)
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                WeatherBottomBar(selectedTab = selectedTab, onTabSelected = { selectedTab = it })
            }
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = onCurrentLocationClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.errorMessage != null) {
                        ErrorMessage(state.errorMessage)
                    }

                    AnimatedVisibility(
                        visible = state.isLoading || state.isSearching,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        label = "weather-tab",
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally { it / 6 })
                                .togetherWith(fadeOut(tween(160)) + slideOutHorizontally { -it / 6 })
                        }
                    ) { tab ->
                        when (tab) {
                            WeatherTab.Home -> HomeScreen(
                                state = state,
                                onRefresh = onCurrentLocationClick
                            )
                            WeatherTab.Search -> SearchScreen(
                                state = state,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSearch = viewModel::fetchWeatherByCity,
                                onSaveCity = viewModel::saveCurrentCity,
                                onUseCity = viewModel::useSavedCity,
                                onRemoveCity = viewModel::removeSavedCity
                            )
                            WeatherTab.Tomorrow -> TomorrowScreen(
                                tomorrow = state.tomorrowForecast,
                                isLoading = state.isLoading,
                                onRefresh = onCurrentLocationClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherBottomBar(
    selectedTab: WeatherTab,
    onTabSelected: (WeatherTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 8.dp
    ) {
        WeatherTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selectedTab == tab,
                onClick = { onTabSelected(tab) },
                label = { Text(tab.label) },
                icon = { Text(tab.label.take(1), fontWeight = FontWeight.Bold) }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    state: WeatherUiState,
    onRefresh: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Current location", currentDateTime())

        if (state.homeWeather == null && state.isLoading) {
            LoadingSkeleton()
        } else if (state.homeWeather == null) {
            EmptyState(
                title = "Location weather is not loaded",
                message = if (state.hasLocationPermission) {
                    "Refresh to detect your position and load weather."
                } else {
                    "Allow location access to load your home weather automatically."
                },
                action = "Load current location",
                onAction = onRefresh
            )
        } else {
            LargeWeatherCard(weather = state.homeWeather, label = "Home dashboard")
            ForecastStrip(title = "Next days", forecast = state.homeForecast.take(5))
            OutlinedButton(onClick = onRefresh) {
                Text("Refresh current location")
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SearchScreen(
    state: WeatherUiState,
    onSearchChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSaveCity: () -> Unit,
    onUseCity: (String) -> Unit,
    onRemoveCity: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Search", "Check weather anywhere without changing your home dashboard")

        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("City or location") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSearch,
                        enabled = !state.isSearching && state.searchQuery.isNotBlank()
                    ) {
                        Text("Search")
                    }
                    OutlinedButton(
                        onClick = onSaveCity,
                        enabled = state.searchWeather != null
                    ) {
                        Text("Save")
                    }
                }
            }
        }

        if (state.isSearching) {
            LoadingSkeleton()
        }

        if (state.recentSearches.isNotEmpty()) {
            ChipGroup(
                title = "Recent searches",
                values = state.recentSearches,
                selected = state.searchQuery,
                onClick = onUseCity,
                onRemove = null
            )
        } else if (state.searchWeather == null) {
            EmptyState(
                title = "No recent searches",
                message = "Search for a city to see its weather and keep it in your history."
            )
        }

        if (state.savedCities.isNotEmpty()) {
            ChipGroup(
                title = "Saved locations",
                values = state.savedCities,
                selected = state.searchQuery,
                onClick = onUseCity,
                onRemove = onRemoveCity
            )
        }

        state.searchWeather?.let { weather ->
            LargeWeatherCard(weather = weather, label = "Search result")
            ForecastStrip(title = "Forecast", forecast = state.searchForecast.take(5))
        }
    }
}

@Composable
private fun TomorrowScreen(
    tomorrow: TomorrowForecast?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Tomorrow", "Detailed forecast for your current location")

        when {
            tomorrow != null -> {
                TomorrowHero(tomorrow)
                HourlyChart(tomorrow.hourly)
                HourlyForecastList(tomorrow.hourly)
                OutlinedButton(onClick = onRefresh) {
                    Text("Refresh tomorrow forecast")
                }
            }
            isLoading -> LoadingSkeleton()
            else -> EmptyState(
                title = "Tomorrow forecast is not ready",
                message = "Allow location access or refresh current location to load details.",
                action = "Load forecast",
                onAction = onRefresh
            )
        }
    }
}

@Composable
private fun LargeWeatherCard(weather: WeatherResponse, label: String) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    Text(
                        weather.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        weather.weather.firstOrNull()?.description.orEmpty().title(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedWeatherIcon(weather.weather.firstOrNull()?.description)
            }

            Text(
                "${weather.main.temp.toInt()} C",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold
            )

            FlowMetrics(
                listOf(
                    "Feels ${weather.main.feelsLike.toInt()} C",
                    "Humidity ${weather.main.humidity}%",
                    "Wind ${weather.wind?.speed ?: 0.0} m/s"
                )
            )
        }
    }
}

@Composable
private fun TomorrowHero(tomorrow: TomorrowForecast) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tomorrow.date, style = MaterialTheme.typography.titleMedium)
                    Text(tomorrow.weather.description.title(), style = MaterialTheme.typography.headlineSmall)
                }
                AnimatedWeatherIcon(tomorrow.weather.description)
            }

            Text(
                "${tomorrow.lowTemp.toInt()} C / ${tomorrow.highTemp.toInt()} C",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )

            FlowMetrics(
                listOf(
                    "Rain ${tomorrow.rainProbability}%",
                    "Wind ${tomorrow.windSpeed} m/s",
                    "Sunrise ${tomorrow.sunrise.takeLast(5)}",
                    "Sunset ${tomorrow.sunset.takeLast(5)}"
                )
            )
        }
    }
}

@Composable
private fun HourlyChart(hourly: List<HourlyForecastItem>) {
    if (hourly.isEmpty()) return

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Hourly temperature", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                val min = hourly.minOf { it.temperature }
                val max = hourly.maxOf { it.temperature }
                hourly.filterIndexed { index, _ -> index % 2 == 0 }.forEach { item ->
                    val fraction = ((item.temperature - min) / ((max - min).coerceAtLeast(1.0))).toFloat()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight((0.22f + fraction * 0.78f).coerceIn(0.22f, 1f))
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyForecastList(hourly: List<HourlyForecastItem>) {
    if (hourly.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Hourly forecast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        hourly.filterIndexed { index, _ -> index % 3 == 0 }.forEach { item ->
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(item.time.takeLast(5), fontWeight = FontWeight.SemiBold)
                        Text(item.weather.description.title(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${item.temperature.toInt()} C")
                    Text("${item.rainProbability}% rain")
                }
            }
        }
    }
}

@Composable
private fun ForecastStrip(title: String, forecast: List<ForecastItem>) {
    if (forecast.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        forecast.forEach { item ->
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.dateText.take(10), fontWeight = FontWeight.SemiBold)
                        Text(item.weather.firstOrNull()?.description.orEmpty().title())
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${(item.lowTemp ?: item.main.temp).toInt()} / ${(item.highTemp ?: item.main.feelsLike).toInt()} C")
                        Text("${item.rainProbability ?: 0}% rain", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ChipGroup(
    title: String,
    values: List<String>,
    selected: String,
    onClick: (String) -> Unit,
    onRemove: ((String) -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            values.forEach { value ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = selected.equals(value, ignoreCase = true),
                        onClick = { onClick(value) },
                        label = { Text(value) }
                    )
                    if (onRemove != null) {
                        TextButton(onClick = { onRemove(value) }) {
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (it == 0) 170.dp else 74.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                shape = RoundedCornerShape(24.dp)
            ) {}
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    message: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null && onAction != null) {
                Button(onClick = onAction) {
                    Text(action)
                }
            }
        }
    }
}

@Composable
private fun ErrorMessage(message: String?) {
    if (message == null) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            content()
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun FlowMetrics(values: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        values.forEach { value ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(value, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun AnimatedWeatherBackground(condition: String?) {
    val normalized = condition.orEmpty().lowercase(Locale.US)
    val colors = when {
        "rain" in normalized || "drizzle" in normalized -> listOf(Color(0xFF23395D), Color(0xFF5B7FA3))
        "snow" in normalized -> listOf(Color(0xFFEAF5FF), Color(0xFF8EB8D8))
        "cloud" in normalized || "overcast" in normalized -> listOf(Color(0xFF596C7C), Color(0xFFB9C7D3))
        "thunder" in normalized -> listOf(Color(0xFF1C1B2D), Color(0xFF50466D))
        else -> listOf(Color(0xFFFFC371), Color(0xFFFFF4C7))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors))
    ) {
        WeatherParticles(normalized)
    }
}

@Composable
private fun WeatherParticles(condition: String) {
    val transition = rememberInfiniteTransition(label = "weather-particles")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Restart),
        label = "progress"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        when {
            "rain" in condition || "drizzle" in condition -> {
                repeat(32) { index ->
                    val x = (size.width / 32f) * index + 12f
                    val y = ((progress * size.height * 1.4f) + index * 41f) % size.height
                    drawLine(
                        color = Color.White.copy(alpha = 0.42f),
                        start = Offset(x, y),
                        end = Offset(x - 18f, y + 42f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
            }
            "snow" in condition -> {
                repeat(38) { index ->
                    val x = (size.width / 38f) * index + ((index % 3) * 15f)
                    val y = ((progress * size.height) + index * 53f) % size.height
                    drawCircle(Color.White.copy(alpha = 0.72f), radius = 4f + (index % 4), center = Offset(x, y))
                }
            }
            "cloud" in condition || "overcast" in condition -> {
                repeat(5) { index ->
                    val x = ((progress * size.width * 0.5f) + index * size.width / 4f) % (size.width + 180f) - 90f
                    val y = 90f + index * 42f
                    drawCircle(Color.White.copy(alpha = 0.22f), radius = 66f, center = Offset(x, y))
                    drawCircle(Color.White.copy(alpha = 0.18f), radius = 46f, center = Offset(x + 60f, y + 12f))
                }
            }
            "thunder" in condition -> {
                val alpha = if (progress < 0.08f || progress in 0.54f..0.62f) 0.48f else 0.04f
                drawRect(Color.White.copy(alpha = alpha))
            }
            else -> {
                drawCircle(
                    color = Color.White.copy(alpha = 0.26f + progress * 0.16f),
                    radius = 170f + progress * 34f,
                    center = Offset(size.width * 0.78f, size.height * 0.18f),
                    style = Stroke(width = 24f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.34f),
                    radius = 96f,
                    center = Offset(size.width * 0.78f, size.height * 0.18f)
                )
            }
        }
    }
}

@Composable
private fun AnimatedWeatherIcon(condition: String?) {
    val transition = rememberInfiniteTransition(label = "weather-icon")
    val pulse by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "pulse"
    )
    val normalized = condition.orEmpty().lowercase(Locale.US)
    val color = when {
        "rain" in normalized -> Color(0xFF4DA3FF)
        "snow" in normalized -> Color(0xFFE9F8FF)
        "thunder" in normalized -> Color(0xFFFFE066)
        "cloud" in normalized || "overcast" in normalized -> Color(0xFFDCE4EA)
        else -> Color(0xFFFFC857)
    }

    Canvas(modifier = Modifier.size(78.dp)) {
        drawCircle(color.copy(alpha = 0.22f), radius = size.minDimension * 0.48f * pulse)
        drawCircle(color, radius = size.minDimension * 0.28f * pulse)
        if ("cloud" in normalized || "rain" in normalized || "snow" in normalized) {
            drawCircle(Color.White.copy(alpha = 0.86f), radius = size.minDimension * 0.18f, center = Offset(size.width * 0.35f, size.height * 0.58f))
            drawCircle(Color.White.copy(alpha = 0.82f), radius = size.minDimension * 0.22f, center = Offset(size.width * 0.55f, size.height * 0.54f))
            drawLine(Color.White.copy(alpha = 0.74f), Offset(size.width * 0.24f, size.height * 0.72f), Offset(size.width * 0.78f, size.height * 0.72f), strokeWidth = 16f, cap = StrokeCap.Round)
        }
    }
}

private fun String.title(): String {
    return replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

private fun currentDateTime(): String {
    return SimpleDateFormat("EEE, MMM d - HH:mm", Locale.getDefault()).format(Date())
}
