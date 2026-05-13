package com.example.weatherforecastapp.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.weatherforecastapp.data.UserPreferencesRepository
import com.example.weatherforecastapp.data.WeatherRepository
import com.example.weatherforecastapp.network.models.ForecastItem
import com.example.weatherforecastapp.network.models.TomorrowForecast
import com.example.weatherforecastapp.network.models.WeatherResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class WeatherUiState(
    val searchQuery: String = "",
    val savedCities: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val homeWeather: WeatherResponse? = null,
    val homeForecast: List<ForecastItem> = emptyList(),
    val tomorrowForecast: TomorrowForecast? = null,
    val searchWeather: WeatherResponse? = null,
    val searchForecast: List<ForecastItem> = emptyList(),
    val isLoading: Boolean = false,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val hasLocationPermission: Boolean = false
)

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        preferencesRepository.getCachedWeather().let { cachedWeather ->
        WeatherUiState(
            searchQuery = "",
            savedCities = preferencesRepository.getSavedCities(),
            recentSearches = preferencesRepository.getRecentSearches(),
                homeWeather = cachedWeather?.weather,
                homeForecast = cachedWeather?.forecast.orEmpty()
        )
        }
    )
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _uiState.update {
            val isEditingLoadedSearch = it.searchWeather?.name.equals(query.trim(), ignoreCase = true)
            it.copy(
                searchQuery = query,
                searchWeather = if (isEditingLoadedSearch) it.searchWeather else null,
                searchForecast = if (isEditingLoadedSearch) it.searchForecast else emptyList(),
                errorMessage = null
            )
        }
    }

    fun updateLocationPermission(hasPermission: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = hasPermission) }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun saveCurrentCity() {
        val city = _uiState.value.searchWeather?.name ?: _uiState.value.searchQuery.trim()
        if (city.isBlank()) {
            showError("Search for a city before saving it.")
            return
        }

        preferencesRepository.saveCity(city)
        _uiState.update {
            it.copy(savedCities = preferencesRepository.getSavedCities(), errorMessage = null)
        }
    }

    fun removeSavedCity(city: String) {
        preferencesRepository.removeCity(city)
        val removedActiveSearch = _uiState.value.searchQuery.equals(city, ignoreCase = true) ||
            _uiState.value.searchWeather?.name.equals(city, ignoreCase = true)
        _uiState.update {
            if (removedActiveSearch) {
                it.copy(
                    searchQuery = "",
                    savedCities = preferencesRepository.getSavedCities(),
                    searchWeather = null,
                    searchForecast = emptyList()
                )
            } else {
                it.copy(savedCities = preferencesRepository.getSavedCities())
            }
        }
    }

    fun useSavedCity(city: String) {
        updateSearchQuery(city)
        fetchWeatherByCity()
    }

    fun fetchWeatherByCity() {
        val state = _uiState.value
        val city = state.searchQuery.trim()

        if (city.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a city or location name.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, errorMessage = null) }
            runCatching {
                repository.getWeatherByCity(city)
            }.onSuccess { response ->
                preferencesRepository.saveRecentSearch(response.first.name)
                _uiState.update {
                    it.copy(
                        searchQuery = response.first.name,
                        searchWeather = response.first,
                        searchForecast = response.second.list,
                        recentSearches = preferencesRepository.getRecentSearches(),
                        isSearching = false
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        errorMessage = error.toWeatherMessage()
                    )
                }
            }
        }
    }

    fun fetchHomeWeatherByCoordinates(lat: Double, lon: Double, locationName: String = "Current Location") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.getDetailedWeatherByCoordinates(lat, lon, locationName)
            }.onSuccess { response ->
                preferencesRepository.saveCachedWeather(response.weather, response.forecast.list)
                _uiState.update {
                    it.copy(
                        homeWeather = response.weather,
                        homeForecast = response.forecast.list,
                        tomorrowForecast = response.tomorrow,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.toWeatherMessage()
                    )
                }
            }
        }
    }

    private fun Throwable.toWeatherMessage(): String {
        return when (this) {
            is HttpException -> when (code()) {
                404 -> "No weather data was found for that location."
                429 -> "Weather service rate limit reached. Try again later."
                else -> "Weather service returned an error (${code()})."
            }
            is IOException -> "Network connection failed. Check internet access and try again."
            else -> message ?: "Could not load weather."
        }
    }
}
