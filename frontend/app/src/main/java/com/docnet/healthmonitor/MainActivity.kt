package com.docnet.healthmonitor

import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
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

    private val capEngine by lazy { CapProtocolEngine(this) }
    private val weatherManager by lazy { WeatherBroadcastManager(this) }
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

                // System permission launcher contract for Health Connect
                val permissionLauncher = rememberLauncherForActivityResult(
                    PermissionController.createRequestPermissionResultContract()
                ) { grantedPermissions ->
                    if (grantedPermissions.containsAll(healthConnectManager.permissions)) {
                        android.util.Log.i("DocNetHC", "All Health Connect permissions granted.")
                    } else {
                        android.util.Log.w("DocNetHC", "Some Health Connect permissions were denied.")
                    }
                }

                // Fetch regional weather broadcast & parse sample CAP alert once on app launch
                LaunchedEffect(Unit) {
                    // 1. Weather bulletin
                    val alert = weatherManager.fetchLatestAdvisories()
                    if (alert != null) {
                        android.util.Log.i("DocNetWeather", "Advisory: ${alert.headline} (${alert.severity})")
                    }

                    // 2. Test Santhosh's CAP XML parser + NIDM protocol mapper
                    try {
                        val testXml = assets.open("test_alert.xml").bufferedReader().use { it.readText() }
                        val parsedCap = capEngine.parseCapXml(testXml)
                        android.util.Log.i("DocNetCAP", "CAP Alert Parsed: ${parsedCap.event} (${parsedCap.severity}) - ${parsedCap.headline}")

                        val nidmProtocol = capEngine.getProtocol(parsedCap.event)
                        if (nidmProtocol != null) {
                            android.util.Log.i("DocNetCAP", "NIDM Protocol Loaded for ${nidmProtocol.disasterType}. During Steps: ${nidmProtocol.duringInstructions.size}")
                            nidmProtocol.duringInstructions.forEach { step ->
                                android.util.Log.d("DocNetCAP", " -> Protocol: $step")
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("DocNetCAP", "CAP Test failed: ${e.message}")
                    }
                }

                // Start telemetry server lifecycle
                DisposableEffect(Unit) {
                    var lastRecordedTriage: TriageLevel = TriageLevel.STABLE

                    telemetryServer = TelemetryServer(port = 8999) { packet ->
                        if (uiState.sourceMode == DataSourceMode.LAPTOP_SIMULATOR) {

                            // 1. Run On-Device ML Inference using Ashmitha's 14-feature specifications
                            val prediction = edgeEngine.predictBaseline(
                                currentHr = packet.heartRate,
                                currentSpo2 = packet.spo2,
                                currentTemp = packet.bodyTemp,
                                activity = packet.activity
                            )

                            // 2. Classify Risk State using Ashmitha's Physiological Scoring
                            val predictedRisk = when (prediction.riskLevel) {
                                "High" -> if (prediction.heatStressScore >= 4) "Heat Exhaustion / Thermal Stress" else "Severe Respiratory / Hypoxia Alert"
                                "Moderate" -> "Physiological Strain Detected"
                                else -> "Normal (Low Strain)"
                            }

                            // 3. Rule-Based Alert Evaluation
                            val alerts = alertEngine.evaluate(
                                hr = packet.heartRate,
                                spO2 = packet.spo2,
                                skinTemp = packet.bodyTemp,
                                ambientTemp = packet.ambientTemp,
                                humidity = 60f,
                                aqi = packet.aqi
                            )

                            // 4. Robust Dual-Rule Triage Assignment
                            val isMlCritical = (predictedRisk != "Normal (Low Strain)" && (prediction.hrDeviation > 35f || prediction.spo2Deviation > 8f))
                            val isMlStrain = (predictedRisk != "Normal (Low Strain)")

                            val triage = when {
                                alerts.any { it.isCritical } || isMlCritical -> TriageLevel.CRITICAL_EMERGENCY
                                alerts.isNotEmpty() || isMlStrain -> TriageLevel.MODERATE_STRAIN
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
                                val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                                IncidentRecord(
                                    timestamp = time,
                                    title = predictedRisk,
                                    description = "HR: ${packet.heartRate.toInt()} BPM | SpO2: ${packet.spo2.toInt()}% | AQI: ${packet.aqi.toInt()} | Temp: ${packet.ambientTemp.toInt()}°C",
                                    severity = triage
                                )
                            } else null

                            lastRecordedTriage = triage

                            // Autonomous Post-Disaster SOS Generation
                            var sosString: String? = uiState.activeSosPayload
                            var sosActive: Boolean = uiState.isSosTransmitted

                            if (triage == TriageLevel.CRITICAL_EMERGENCY && uiState.triageLevel != TriageLevel.CRITICAL_EMERGENCY) {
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

                            // 5. Push to UI State on Main Thread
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

                                uiState = uiState.copy(
                                    triageLevel = triage,
                                    triageMessage = triageMsg,
                                    npuLatencyMs = prediction.inferenceLatencyMs,
                                    predictedRiskState = predictedRisk,
                                    ambientTemp = packet.ambientTemp,
                                    aqi = packet.aqi,
                                    humidity = 60f,
                                    heartRate = uiState.heartRate.copy(
                                        current = packet.heartRate,
                                        expected = prediction.expectedHr,
                                        trend = hrTrend
                                    ),
                                    bloodOxygen = uiState.bloodOxygen.copy(
                                        current = packet.spo2,
                                        expected = prediction.expectedSpo2,
                                        trend = spo2Trend
                                    ),
                                    bodyTemp = uiState.bodyTemp.copy(
                                        current = packet.bodyTemp,
                                        expected = prediction.expectedTemp
                                    ),
                                    stepsWalked = if (packet.steps > 0) packet.steps else uiState.stepsWalked,
                                    caloriesBurned = if (packet.calories > 0) packet.calories else uiState.caloriesBurned,
                                    activityLevel = packet.activity,
                                    incidentLogs = currentLogs,
                                    activeSosPayload = sosString,
                                    isSosTransmitted = sosActive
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
                                                // Check and request Health Connect permissions if needed
                                                if (!healthConnectManager.hasAllPermissions()) {
                                                    permissionLauncher.launch(healthConnectManager.permissions)
                                                }

                                                // Pull latest vitals and activity from Samsung Health via Health Connect
                                                val hr = healthConnectManager.getLatestHeartRate()
                                                val spo2 = healthConnectManager.getLatestSpo2()
                                                val steps = healthConnectManager.getLatestSteps()

                                                val currentTrend = uiState.heartRate.trend.toMutableList().apply {
                                                    if (hr > 0f) add(hr)
                                                    if (size > 15) removeAt(0)
                                                }
                                                val spo2Trend = uiState.bloodOxygen.trend.toMutableList().apply {
                                                    if (spo2 > 0f) add(spo2)
                                                    if (size > 15) removeAt(0)
                                                }

                                                uiState = uiState.copy(
                                                    heartRate = uiState.heartRate.copy(
                                                        current = if (hr > 0f) hr else uiState.heartRate.current,
                                                        trend = currentTrend
                                                    ),
                                                    bloodOxygen = uiState.bloodOxygen.copy(
                                                        current = if (spo2 > 0f) spo2 else uiState.bloodOxygen.current,
                                                        trend = spo2Trend
                                                    ),
                                                    stepsWalked = if (steps > 0L) steps.toInt() else uiState.stepsWalked
                                                )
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
                                },
                                onTransmitSos = { payload ->
                                    dispatchEmergencySos(payload)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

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

    private fun dispatchEmergencySos(payload: String) {
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "EMERGENCY SOS BEACON")
            putExtra(android.content.Intent.EXTRA_TEXT, payload)
        }
        val chooser = android.content.Intent.createChooser(sendIntent, "Relay SOS Payload via:")
        startActivity(chooser)
    }

    override fun onDestroy() {
        super.onDestroy()
        telemetryServer?.stop()
        edgeEngine.close()
    }
}