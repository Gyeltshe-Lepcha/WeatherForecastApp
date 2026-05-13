package com.example.weatherforecastapp.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.weatherforecastapp.NotificationHelper
import com.example.weatherforecastapp.data.WeatherRepository
import com.example.weatherforecastapp.network.GeocodingApiService
import com.example.weatherforecastapp.network.WeatherApiService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class FetchWeatherWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val city = inputData.getString(KEY_CITY)?.trim().orEmpty()
        if (city.isBlank()) return Result.failure()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val repository = WeatherRepository(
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
        )

        return runCatching {
            repository.getWeatherByCity(city).first
        }.fold(
            onSuccess = { weather ->
                NotificationHelper.showNotification(
                    applicationContext,
                    "Weather in ${weather.name}",
                    "${weather.main.temp.toInt()} C, ${weather.weather.firstOrNull()?.description.orEmpty()}"
                )
                Result.success()
            },
            onFailure = { Result.retry() }
        )
    }

    companion object {
        const val KEY_CITY = "city"
    }
}
