package com.docnet.healthmonitor

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import org.json.JSONObject

data class EmergencyPayload(
    val timestamp: Long,
    val latitude: Double,
    val longitude: Double,
    val triageStatus: String,
    val heartRate: Float,
    val spo2: Float,
    val hazardReason: String
) {
    fun toCompactString(): String {
        return "SOS|LAT:$latitude|LON:$longitude|TRIAGE:$triageStatus|HR:${heartRate.toInt()}|SPO2:${spo2.toInt()}|RSN:$hazardReason"
    }

    fun toJson(): String {
        return JSONObject().apply {
            put("timestamp", timestamp)
            put("lat", latitude)
            put("lon", longitude)
            put("triage", triageStatus)
            put("hr", heartRate)
            put("spo2", spo2)
            put("hazard", hazardReason)
        }.toString()
    }
}

class EmergencyBeaconManager(private val context: Context) {

    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    fun generateBeacon(
        triageStatus: String,
        heartRate: Float,
        spo2: Float,
        hazardReason: String
    ): EmergencyPayload {
        var bestLocation: Location? = null

        try {
            val providers = locationManager.getProviders(true)
            for (provider in providers) {
                val l = locationManager.getLastKnownLocation(provider) ?: continue
                if (bestLocation == null || l.accuracy < bestLocation.accuracy) {
                    bestLocation = l
                }
            }
        } catch (e: SecurityException) {
            android.util.Log.e("BeaconManager", "Location permission missing: ${e.message}")
        }

        // Fallback default coordinates if GPS hasn't locked or running in emulator
        val lat = bestLocation?.latitude ?: 12.9716
        val lon = bestLocation?.longitude ?: 77.5946

        return EmergencyPayload(
            timestamp = System.currentTimeMillis(),
            latitude = lat,
            longitude = lon,
            triageStatus = triageStatus,
            heartRate = heartRate,
            spo2 = spo2,
            hazardReason = hazardReason
        )
    }
}