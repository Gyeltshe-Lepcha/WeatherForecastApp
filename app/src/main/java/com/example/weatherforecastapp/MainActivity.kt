package com.example.weatherforecastapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.weatherforecastapp.data.UserPreferencesRepository
import com.example.weatherforecastapp.data.WeatherRepository
import com.example.weatherforecastapp.location.LocationHelper
import com.example.weatherforecastapp.network.GeocodingApiService
import com.example.weatherforecastapp.network.WeatherApiService
import com.example.weatherforecastapp.presentation.WeatherScreen
import com.example.weatherforecastapp.presentation.WeatherViewModel
import com.example.weatherforecastapp.presentation.WeatherViewModelFactory
import com.example.weatherforecastapp.ui.theme.WeatherForecastAppTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.updateLocationPermission(hasLocationPermission)
        if (hasLocationPermission) {
            loadWeatherForCurrentLocation()
        } else {
            viewModel.showError("Location permission is needed to load weather for your current location.")
        }
    }

    private lateinit var locationHelper: LocationHelper

    private val viewModel: WeatherViewModel by viewModels {
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        WeatherViewModelFactory(
            WeatherRepository(
                Retrofit.Builder()
                    .baseUrl("https://api.open-meteo.com/")
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                    .create(WeatherApiService::class.java),
                Retrofit.Builder()
                    .baseUrl("https://geocoding-api.open-meteo.com/")
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                    .create(GeocodingApiService::class.java)
            ),
            UserPreferencesRepository(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationHelper = LocationHelper(this)
        viewModel.updateLocationPermission(hasLocationPermission())
        requestCurrentLocationWeather()

        setContent {
            WeatherForecastAppTheme {
                WeatherScreen(
                    viewModel = viewModel,
                    onCurrentLocationClick = ::requestCurrentLocationWeather
                )
            }
        }
    }

    private fun requestCurrentLocationWeather() {
        if (hasLocationPermission()) {
            viewModel.updateLocationPermission(true)
            loadWeatherForCurrentLocation()
            return
        }

        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun loadWeatherForCurrentLocation() {
        lifecycleScope.launch {
            val location = locationHelper.getCurrentLocation()
            if (location == null) {
                viewModel.showError("Could not get your current location. Check location services and try again.")
                return@launch
            }
            viewModel.fetchHomeWeatherByCoordinates(
                location.latitude,
                location.longitude,
                locationHelper.getLocationName(location) ?: "Current Location"
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}
