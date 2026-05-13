package com.example.weatherforecastapp.network.models

import com.squareup.moshi.Json

data class WeatherResponse(
    val name: String,
    val main: MainWeather,
    val weather: List<WeatherCondition>,
    val wind: Wind? = null
)

data class MainWeather(
    val temp: Double,
    @Json(name = "feels_like") val feelsLike: Double,
    val humidity: Int,
    val pressure: Int = 0
)

data class WeatherCondition(
    val main: String,
    val description: String,
    val icon: String
)

data class Wind(
    val speed: Double
)

data class ForecastResponse(
    val city: ForecastCity,
    val list: List<ForecastItem>
)

data class ForecastCity(
    val name: String
)

data class ForecastItem(
    @Json(name = "dt_txt") val dateText: String,
    val main: MainWeather,
    val weather: List<WeatherCondition>,
    val wind: Wind? = null,
    val rainProbability: Int? = null,
    val highTemp: Double? = null,
    val lowTemp: Double? = null
)

data class OpenMeteoForecastResponse(
    val latitude: Double,
    val longitude: Double,
    val current: OpenMeteoCurrent,
    val hourly: OpenMeteoHourly,
    val daily: OpenMeteoDaily
)

data class OpenMeteoCurrent(
    val time: String,
    @Json(name = "temperature_2m") val temperature: Double,
    @Json(name = "relative_humidity_2m") val humidity: Int,
    @Json(name = "apparent_temperature") val apparentTemperature: Double,
    @Json(name = "weather_code") val weatherCode: Int,
    @Json(name = "wind_speed_10m") val windSpeed: Double
)

data class OpenMeteoDaily(
    val time: List<String>,
    @Json(name = "weather_code") val weatherCode: List<Int>,
    @Json(name = "temperature_2m_max") val temperatureMax: List<Double>,
    @Json(name = "temperature_2m_min") val temperatureMin: List<Double>,
    @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int>,
    @Json(name = "wind_speed_10m_max") val windSpeedMax: List<Double>,
    val sunrise: List<String>,
    val sunset: List<String>
)

data class OpenMeteoHourly(
    val time: List<String>,
    @Json(name = "temperature_2m") val temperature: List<Double>,
    @Json(name = "weather_code") val weatherCode: List<Int>,
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int>,
    @Json(name = "wind_speed_10m") val windSpeed: List<Double>
)

data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

data class GeocodingResult(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null
) {
    val displayName: String
        get() = listOfNotNull(name, admin1, country).distinct().joinToString(", ")
}

data class HourlyForecastItem(
    val time: String,
    val temperature: Double,
    val weather: WeatherCondition,
    val rainProbability: Int,
    val windSpeed: Double
)

data class TomorrowForecast(
    val date: String,
    val highTemp: Double,
    val lowTemp: Double,
    val rainProbability: Int,
    val windSpeed: Double,
    val sunrise: String,
    val sunset: String,
    val weather: WeatherCondition,
    val hourly: List<HourlyForecastItem>
)
