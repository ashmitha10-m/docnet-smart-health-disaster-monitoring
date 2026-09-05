package com.docnet.healthmonitor

import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docnet.healthmonitor.ui.DataSourceMode
import com.docnet.healthmonitor.ui.DocNetTab
import com.docnet.healthmonitor.ui.EnvironmentScreen
import com.docnet.healthmonitor.ui.IncidentRecord
import com.docnet.healthmonitor.ui.IncidentsScreen
import com.docnet.healthmonitor.ui.TriageLevel
import com.docnet.healthmonitor.ui.VitalsScreen
import com.docnet.healthmonitor.ui.VitalsUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


class MainActivity : ComponentActivity() {

    private lateinit var edgeEngine: EdgeAIEngine
    private lateinit var alertEngine: DisasterAlertEngine
    private lateinit var healthConnectManager: HealthConnectManager
    private var telemetryServer: TelemetryServer? = null
    private lateinit var beaconManager: EmergencyBeaconManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        beaconManager = EmergencyBeaconManager(this)
        edgeEngine = EdgeAIEngine(this)
        alertEngine = DisasterAlertEngine()
        healthConnectManager = HealthConnectManager(this)

        setContent {
            MaterialTheme {
                val coroutineScope = rememberCoroutineScope()
                var uiState by remember { mutableStateOf(VitalsUiState()) }

                // Start server once
                DisposableEffect(Unit) {
                    var lastRecordedTriage: TriageLevel = TriageLevel.STABLE

                    telemetryServer = TelemetryServer(port = 8999) { packet ->
                        if (uiState.sourceMode == DataSourceMode.LAPTOP_SIMULATOR) {
                            // 1. Run On-Device ML Inference
                            val inputVector = floatArrayOf(
                                packet.heartRate,
                                packet.spo2,
                                packet.bodyTemp,
                                packet.ambientTemp,
                                packet.aqi,
                                0.2f
                            )

                            // 1. Run On-Device ML Inference
                            val (outputProbabilities, latency) = edgeEngine.runInference(inputVector)

                            val maxIdx = outputProbabilities.indices.maxByOrNull { outputProbabilities[it] } ?: 0
                            val maxConfidence = outputProbabilities.getOrNull(maxIdx) ?: 0f

                            // Require at least 55% confidence to classify as an emergency strain state
                            val confidentRiskIdx = if (maxConfidence >= 0.55f) maxIdx else 0

                            val predictedRisk = when (confidentRiskIdx) {
                                1 -> "Heat Exhaustion / Thermal Stress"
                                2 -> "Severe Respiratory / Hypoxia Alert"
                                else -> "Normal (Low Strain)"
                            }

                            // 2. Evaluate Rule-Based Safety Engine
                            val alerts = alertEngine.evaluate(
                                packet.heartRate,
                                packet.spo2,
                                packet.bodyTemp,
                                packet.ambientTemp,
                                60f,
                                packet.aqi
                            )
                            android.util.Log.d("DocNetDebug", "Active Alerts: ${alerts.map { it.advisory }} | confidentRiskIdx: $confidentRiskIdx")

                            // 3. Robust Triage Assignment:
                            // If the physical vitals have returned to safe thresholds, enforce STABLE.
                            val triage = when {
                                alerts.any { it.isCritical } || confidentRiskIdx == 2 -> TriageLevel.CRITICAL_EMERGENCY
                                alerts.isNotEmpty() || confidentRiskIdx == 1 -> TriageLevel.MODERATE_STRAIN
                                else -> TriageLevel.STABLE
                            }

                            val triageMsg = if (triage == TriageLevel.STABLE) {
                                "All baseline vitals within normal parameters."
                            } else {
                                alerts.firstOrNull()?.advisory ?: "Elevated physiological strain detected by on-device model."
                            }

                            // Haptic trigger: Buzz when entering CRITICAL_EMERGENCY from any other state
                            if (triage == TriageLevel.CRITICAL_EMERGENCY && lastRecordedTriage != TriageLevel.CRITICAL_EMERGENCY) {
                                triggerEmergencyHaptic()
                            }

                            // Check if we need to log a new incident entry
                            val isNewIncident = (triage != TriageLevel.STABLE && triage != lastRecordedTriage)
                            val incidentToLog = if (isNewIncident) {
                                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                                IncidentRecord(
                                    timestamp = time,
                                    title = predictedRisk,
                                    description = "HR: ${packet.heartRate.toInt()} BPM | SpO2: ${packet.spo2.toInt()}% | AQI: ${packet.aqi.toInt()} | Temp: ${packet.ambientTemp.toInt()}°C",
                                    severity = triage
                                )
                            } else null

                            lastRecordedTriage = triage

                            // 3) Check for critical transition & Post-Disaster SOS Trigger
                            var sosString: String? = uiState.activeSosPayload
                            var sosActive: Boolean = uiState.isSosTransmitted

                            if (triage == TriageLevel.CRITICAL_EMERGENCY && uiState.triageLevel != TriageLevel.CRITICAL_EMERGENCY) {
                                triggerEmergencyHaptic()

                                // Autonomous Post-Disaster SOS generation
                                val beacon = beaconManager.generateBeacon(
                                    triageStatus = triage.name,
                                    heartRate = packet.heartRate,
                                    spo2 = packet.spo2,
                                    hazardReason = predictedRisk
                                )
                                sosString = beacon.toCompactString()
                                sosActive = true
                                android.util.Log.w("DocNetSOS", "CRITICAL INCIDENT DETECTED! Beacon broadcast: $sosString")
                            }

                            // Inside runOnUiThread:
                            uiState = uiState.copy(
                                // ... all other fields ...
                                activeSosPayload = sosString,
                                isSosTransmitted = (triage == TriageLevel.CRITICAL_EMERGENCY)
                            )

                            // 4. Push to UI State on Main Thread
                            runOnUiThread {
                                val hrTrend = uiState.heartRate.trend.toMutableList().apply {
                                    add(packet.heartRate)
                                    if (size > 15) removeAt(0)
                                }
                                val spo2Trend = uiState.bloodOxygen.trend.toMutableList().apply {
                                    add(packet.spo2)
                                    if (size > 15) removeAt(0)
                                }

                                val currentLogs = uiState.incidentLogs.toMutableList()
                                if (incidentToLog != null) {
                                    currentLogs.add(0, incidentToLog)
                                }
                                // Map Ashmitha's predicted physiological baseline according to motion state
                                val baselineHr = when (packet.activity) {
                                    "Resting" -> 72f
                                    "Standing" -> 78f
                                    "Walking" -> 98f
                                    "Distress / Running" -> 110f
                                    else -> 75f
                                }

                                val baselineSpo2 = 98.5f
                                val baselineTemp = 36.6f

                                uiState = uiState.copy(
                                    triageLevel = triage,
                                    triageMessage = triageMsg,
                                    npuLatencyMs = latency,
                                    predictedRiskState = predictedRisk,
                                    ambientTemp = packet.ambientTemp,
                                    aqi = packet.aqi,
                                    humidity = 60f,
                                    heartRate = uiState.heartRate.copy(
                                        current = packet.heartRate,
                                        expected = baselineHr,
                                        trend = hrTrend
                                    ),
                                    bloodOxygen = uiState.bloodOxygen.copy(
                                        current = packet.spo2,
                                        expected = baselineSpo2,
                                        trend = spo2Trend
                                    ),
                                    bodyTemp = uiState.bodyTemp.copy(
                                        current = packet.bodyTemp,
                                        expected = baselineTemp
                                    ),
                                    stepsWalked = if (packet.steps > 0) packet.steps else uiState.stepsWalked,
                                    caloriesBurned = if (packet.calories > 0) packet.calories else uiState.caloriesBurned,
                                    activityLevel = packet.activity,
                                    incidentLogs = currentLogs,
                                    activeSosPayload = sosString,   // Retains generated payload
                                    isSosTransmitted = sosActive    // Remains true even after scenario changes
                                )

                            }
                        }
                    }.also { it.start() }

                    onDispose {
                        telemetryServer?.stop()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar(
                            containerColor = Color(0xFF0F172A),
                            tonalElevation = 8.dp
                        ) {
                            DocNetTab.entries.forEach { tab ->
                                val isSelected = uiState.currentTab == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { uiState = uiState.copy(currentTab = tab) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF64748B)
                                        )
                                    },
                                    icon = { }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (uiState.currentTab) {
                            DocNetTab.VITALS -> VitalsScreen(
                                state = uiState,
                                onToggleSource = {
                                    val newMode = if (uiState.sourceMode == DataSourceMode.LAPTOP_SIMULATOR) {
                                        DataSourceMode.GALAXY_FIT
                                    } else {
                                        DataSourceMode.LAPTOP_SIMULATOR
                                    }

                                    uiState = uiState.copy(sourceMode = newMode)

                                    if (newMode == DataSourceMode.GALAXY_FIT) {
                                        coroutineScope.launch {
                                            try {
                                                val hr = healthConnectManager.getLatestHeartRate()
                                                if (hr > 0f) {
                                                    val currentTrend = uiState.heartRate.trend.toMutableList().apply {
                                                        add(hr)
                                                        if (size > 15) removeAt(0)
                                                    }
                                                    uiState = uiState.copy(
                                                        heartRate = uiState.heartRate.copy(
                                                            current = hr,
                                                            trend = currentTrend
                                                        )
                                                    )
                                                }
                                            } catch (e: Exception) {
                                                android.util.Log.e("DocNet", "Health Connect read failed: ${e.message}")
                                            }
                                        }
                                    }
                                }
                            )
                            DocNetTab.ENVIRONMENT -> EnvironmentScreen(state = uiState)
                            DocNetTab.INCIDENTS -> IncidentsScreen(
                                state = uiState,
                                onDismissSos = {
                                    uiState = uiState.copy(isSosTransmitted = false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Helper function inside MainActivity
    private fun triggerEmergencyHaptic() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(VibratorManager::class.java)
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }

        val timings = longArrayOf(0, 200, 100, 300)
        val amplitudes = intArrayOf(0, 255, 0, 255)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    override fun onDestroy() {
        super.onDestroy()
        telemetryServer?.stop()
        edgeEngine.close()
    }
}