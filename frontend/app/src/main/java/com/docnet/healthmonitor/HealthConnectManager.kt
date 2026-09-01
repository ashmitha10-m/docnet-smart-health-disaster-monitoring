package com.docnet.healthmonitor

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit

class HealthConnectManager(private val context: Context) {
    private val healthConnectClient: HealthConnectClient? by lazy {
        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else null
    }

    val permissions = setOf(
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class)
    )

    suspend fun hasPermissions(): Boolean {
        val granted = healthConnectClient?.permissionController?.getGrantedPermissions() ?: emptySet()
        return granted.containsAll(permissions)
    }

    // Reads the latest heart rate recorded in the last 15 minutes
    suspend fun getLatestHeartRate(): Float {
        val client = healthConnectClient ?: return 72f // fallback default
        val startTime = Instant.now().minus(15, ChronoUnit.MINUTES)
        val endTime = Instant.now()

        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = HeartRateRecord::class,
                timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
            )
        )
        val latestRecord = response.records.lastOrNull()
        val latestSample = latestRecord?.samples?.lastOrNull()
        return latestSample?.beatsPerMinute?.toFloat() ?: 72f
    }
}