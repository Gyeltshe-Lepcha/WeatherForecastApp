package com.example.weatherforecastapp.data

import android.content.Context
import com.example.weatherforecastapp.network.models.ForecastItem
import com.example.weatherforecastapp.network.models.WeatherResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class UserPreferencesRepository(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val weatherAdapter = moshi.adapter(WeatherResponse::class.java)
    private val forecastAdapter = moshi.adapter<List<ForecastItem>>(
        Types.newParameterizedType(List::class.java, ForecastItem::class.java)
    )

    fun getSavedCities(): List<String> {
        return preferences.getStringSet(KEY_SAVED_CITIES, emptySet()).orEmpty().sorted()
    }

    fun getRecentSearches(): List<String> {
        return preferences.getString(KEY_RECENT_SEARCHES, "").orEmpty()
            .split(RECENT_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    fun saveRecentSearch(city: String) {
        val normalizedCity = city.trim()
        if (normalizedCity.isBlank()) return

        val recent = (listOf(normalizedCity) + getRecentSearches().filterNot {
            it.equals(normalizedCity, ignoreCase = true)
        }).take(6)

        preferences.edit().putString(KEY_RECENT_SEARCHES, recent.joinToString(RECENT_SEPARATOR)).apply()
    }

    fun saveCity(city: String) {
        val normalizedCity = city.trim()
        if (normalizedCity.isBlank()) return

        val cities = getSavedCities().toMutableSet()
        cities.add(normalizedCity)
        preferences.edit().putStringSet(KEY_SAVED_CITIES, cities).apply()
    }

    fun removeCity(city: String) {
        val cities = getSavedCities().toMutableSet()
        cities.remove(city)
        preferences.edit().putStringSet(KEY_SAVED_CITIES, cities).apply()
    }

    fun getCachedWeather(): CachedWeather? {
        val weatherJson = preferences.getString(KEY_CACHED_WEATHER, null) ?: return null
        val forecastJson = preferences.getString(KEY_CACHED_FORECAST, null).orEmpty()

        return runCatching {
            val weather = weatherAdapter.fromJson(weatherJson) ?: return null
            val forecast = forecastAdapter.fromJson(forecastJson).orEmpty()
            CachedWeather(weather, forecast)
        }.getOrNull()
    }

    fun saveCachedWeather(weather: WeatherResponse, forecast: List<ForecastItem>) {
        preferences.edit()
            .putString(KEY_CACHED_WEATHER, weatherAdapter.toJson(weather))
            .putString(KEY_CACHED_FORECAST, forecastAdapter.toJson(forecast))
            .apply()
    }

    companion object {
        private const val PREFERENCES_NAME = "weather_user_preferences"
        private const val KEY_SAVED_CITIES = "saved_cities"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_CACHED_WEATHER = "cached_weather"
        private const val KEY_CACHED_FORECAST = "cached_forecast"
        private const val RECENT_SEPARATOR = "|||"
    }
}

data class CachedWeather(
    val weather: WeatherResponse,
    val forecast: List<ForecastItem>
)
