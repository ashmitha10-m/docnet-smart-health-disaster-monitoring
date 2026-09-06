package com.docnet.healthmonitor

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WeatherBroadcastManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    data class RegionalAlert(
        val headline: String,
        val severity: String,
        val areaDesc: String,
        val isEmergency: Boolean
    )

    /**
     * Polls the weather/disaster broadcast API.
     * Replace URL with your NDMA / Open-Meteo disaster bulletin endpoint.
     */
    suspend fun fetchLatestAdvisories(lat: Double = 12.9716, lon: Double = 77.5946): RegionalAlert? {
        return withContext(Dispatchers.IO) {
            try {
                // Public open weather & hazard fallback endpoint (or NDMA CAP proxy)
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code&timezone=auto"
                val request = Request.Builder().url(url).build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val json = JSONObject(body)
                    val current = json.getJSONObject("current")
                    val temp = current.getDouble("temperature_2m")

                    val (severity, headline, isEmergency) = when {
                        temp >= 42.0 -> Triple("EXTREME", "Severe Heatwave Bulletin Active", true)
                        temp >= 38.0 -> Triple("WARNING", "High Temperature Advisory", false)
                        else -> Triple("INFO", "Normal Meteorological Conditions", false)
                    }

                    RegionalAlert(
                        headline = headline,
                        severity = severity,
                        areaDesc = "Regional Sector ($lat, $lon)",
                        isEmergency = isEmergency
                    )
                }
            } catch (e: Exception) {
                // In offline disaster settings, gracefully return null
                null
            }
        }
    }
}