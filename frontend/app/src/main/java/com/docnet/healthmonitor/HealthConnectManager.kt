package com.docnet.healthmonitor

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit

class HealthConnectManager(private val context: Context) {

    private val healthConnectClient by lazy {
        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    val permissions = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class)
    )

    suspend fun hasAllPermissions(): Boolean {
        val client = healthConnectClient ?: return false
        val granted = client.permissionController.getGrantedPermissions()
        return granted.containsAll(permissions)
    }

    suspend fun getLatestHeartRate(): Float {
        val client = healthConnectClient ?: return 0f
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    // Check past 24 hours instead of 30 minutes
                    timeRangeFilter = TimeRangeFilter.after(Instant.now().minus(24, ChronoUnit.HOURS))
                )
            )
            // Grab the newest sample from the newest record batch
            val latestRecord = response.records.lastOrNull()
            latestRecord?.samples?.lastOrNull()?.beatsPerMinute?.toFloat() ?: 0f
        } catch (e: Exception) {
            android.util.Log.e("DocNetHC", "Failed to read heart rate: ${e.message}")
            0f
        }
    }

    suspend fun getLatestSpo2(): Float {
        val client = healthConnectClient ?: return 0f
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = OxygenSaturationRecord::class,
                    // Check past 24 hours
                    timeRangeFilter = TimeRangeFilter.after(Instant.now().minus(24, ChronoUnit.HOURS))
                )
            )
            val percentage = response.records.lastOrNull()?.percentage?.value?.toFloat() ?: 0f
            if (percentage > 0f) percentage else 0f
        } catch (e: Exception) {
            android.util.Log.e("DocNetHC", "Failed to read SpO2: ${e.message}")
            0f
        }
    }

    suspend fun getLatestSteps(): Long {
        val client = healthConnectClient ?: return 0L
        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.after(Instant.now().minus(24, ChronoUnit.HOURS))
                )
            )
            response.records.sumOf { it.count }
        } catch (e: Exception) {
            android.util.Log.e("DocNetHC", "Failed to read steps: ${e.message}")
            0L
        }
    }
}