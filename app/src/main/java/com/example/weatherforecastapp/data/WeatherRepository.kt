package com.example.weatherforecastapp.data

import com.example.weatherforecastapp.network.GeocodingApiService
import com.example.weatherforecastapp.network.WeatherApiService
import com.example.weatherforecastapp.network.models.ForecastResponse
import com.example.weatherforecastapp.network.models.ForecastCity
import com.example.weatherforecastapp.network.models.ForecastItem
import com.example.weatherforecastapp.network.models.GeocodingResult
import com.example.weatherforecastapp.network.models.HourlyForecastItem
import com.example.weatherforecastapp.network.models.OpenMeteoForecastResponse
import com.example.weatherforecastapp.network.models.WeatherResponse
import com.example.weatherforecastapp.network.models.MainWeather
import com.example.weatherforecastapp.network.models.TomorrowForecast
import com.example.weatherforecastapp.network.models.WeatherCondition
import com.example.weatherforecastapp.network.models.Wind

class WeatherRepository(
    private val weatherApi: WeatherApiService,
    private val geocodingApi: GeocodingApiService
) {
    suspend fun getWeatherByCoordinates(
        lat: Double,
        lon: Double,
        locationName: String = "Current Location"
    ): Pair<WeatherResponse, ForecastResponse> {
        val bundle = getDetailedWeatherByCoordinates(lat, lon, locationName)
        return bundle.weather to bundle.forecast
    }

    suspend fun getDetailedWeatherByCoordinates(
        lat: Double,
        lon: Double,
        locationName: String = "Current Location"
    ): WeatherBundle {
        val response = weatherApi.getForecast(
            latitude = lat,
            longitude = lon,
            current = CURRENT_VARIABLES,
            hourly = HOURLY_VARIABLES,
            daily = DAILY_VARIABLES,
            timezone = "auto"
        )

        return mapWeatherBundle(response, locationName)
    }

    private fun mapWeatherBundle(
        response: OpenMeteoForecastResponse,
        locationName: String
    ): WeatherBundle {
        val weather = WeatherResponse(
            name = locationName,
            main = MainWeather(
                temp = response.current.temperature,
                feelsLike = response.current.apparentTemperature,
                humidity = response.current.humidity
            ),
            weather = listOf(weatherCondition(response.current.weatherCode)),
            wind = Wind(response.current.windSpeed)
        )

        val forecastItems = response.daily.time.mapIndexed { index, date ->
            val high = response.daily.temperatureMax.getOrNull(index) ?: response.current.temperature
            val low = response.daily.temperatureMin.getOrNull(index) ?: high
            val code = response.daily.weatherCode.getOrNull(index) ?: response.current.weatherCode
            val rainProbability = response.daily.precipitationProbabilityMax.getOrNull(index)
            val windSpeed = response.daily.windSpeedMax.getOrNull(index) ?: response.current.windSpeed

            ForecastItem(
                dateText = date,
                main = MainWeather(
                    temp = (high + low) / 2.0,
                    feelsLike = high,
                    humidity = response.current.humidity
                ),
                weather = listOf(weatherCondition(code)),
                wind = Wind(windSpeed),
                rainProbability = rainProbability,
                highTemp = high,
                lowTemp = low
            )
        }

        val forecast = ForecastResponse(
            city = ForecastCity(locationName),
            list = forecastItems
        )

        return WeatherBundle(
            weather = weather,
            forecast = forecast,
            tomorrow = buildTomorrowForecast(response, forecastItems)
        )
    }

    suspend fun getWeatherByCity(city: String): Pair<WeatherResponse, ForecastResponse> {
        val location = searchLocations(city).firstOrNull()
            ?: throw IllegalArgumentException("No location was found for \"$city\".")
        return getWeatherByCoordinates(
            lat = location.latitude,
            lon = location.longitude,
            locationName = location.displayName
        )
    }

    suspend fun searchLocations(query: String): List<GeocodingResult> {
        if (query.isBlank()) return emptyList()
        return geocodingApi.searchLocations(
            name = query.trim(),
            count = 5,
            language = "en",
            format = "json"
        ).results.orEmpty()
    }

    private fun weatherCondition(code: Int): WeatherCondition {
        val description = when (code) {
            0 -> "clear sky"
            1, 2 -> "partly cloudy"
            3 -> "overcast"
            45, 48 -> "fog"
            51, 53, 55 -> "drizzle"
            56, 57 -> "freezing drizzle"
            61, 63, 65 -> "rain"
            66, 67 -> "freezing rain"
            71, 73, 75 -> "snow"
            77 -> "snow grains"
            80, 81, 82 -> "rain showers"
            85, 86 -> "snow showers"
            95 -> "thunderstorm"
            96, 99 -> "thunderstorm with hail"
            else -> "weather unavailable"
        }

        return WeatherCondition(
            main = description.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
            description = description,
            icon = code.toString()
        )
    }

    private fun buildTomorrowForecast(
        response: OpenMeteoForecastResponse,
        forecast: List<ForecastItem>
    ): TomorrowForecast? {
        val tomorrow = forecast.getOrNull(1) ?: return null
        val tomorrowDate = tomorrow.dateText
        val hourly = response.hourly.time.mapIndexedNotNull { index, time ->
            if (!time.startsWith(tomorrowDate)) return@mapIndexedNotNull null

            HourlyForecastItem(
                time = time,
                temperature = response.hourly.temperature.getOrNull(index) ?: return@mapIndexedNotNull null,
                weather = weatherCondition(response.hourly.weatherCode.getOrNull(index) ?: -1),
                rainProbability = response.hourly.precipitationProbability.getOrNull(index) ?: 0,
                windSpeed = response.hourly.windSpeed.getOrNull(index) ?: 0.0
            )
        }

        return TomorrowForecast(
            date = tomorrow.dateText,
            highTemp = tomorrow.highTemp ?: tomorrow.main.feelsLike,
            lowTemp = tomorrow.lowTemp ?: tomorrow.main.temp,
            rainProbability = tomorrow.rainProbability ?: 0,
            windSpeed = tomorrow.wind?.speed ?: 0.0,
            sunrise = response.daily.sunrise.getOrNull(1).orEmpty(),
            sunset = response.daily.sunset.getOrNull(1).orEmpty(),
            weather = tomorrow.weather.firstOrNull() ?: weatherCondition(-1),
            hourly = hourly
        )
    }

    companion object {
        private const val CURRENT_VARIABLES =
            "temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
        private const val HOURLY_VARIABLES =
            "temperature_2m,weather_code,precipitation_probability,wind_speed_10m"
        private const val DAILY_VARIABLES =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max,sunrise,sunset"
    }
}

data class WeatherBundle(
    val weather: WeatherResponse,
    val forecast: ForecastResponse,
    val tomorrow: TomorrowForecast?
)

