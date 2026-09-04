package com.docnet.healthmonitor

import android.os.Bundle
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
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docnet.healthmonitor.ui.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var edgeEngine: EdgeAIEngine
    private lateinit var alertEngine: DisasterAlertEngine
    private lateinit var healthConnectManager: HealthConnectManager
    private var telemetryServer: TelemetryServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        edgeEngine = EdgeAIEngine(this)
        alertEngine = DisasterAlertEngine()
        healthConnectManager = HealthConnectManager(this)

        setContent {
            MaterialTheme {
                val coroutineScope = rememberCoroutineScope()
                var uiState by remember { mutableStateOf(VitalsUiState()) }

                // Start server once
                DisposableEffect(Unit) {
                    telemetryServer = TelemetryServer(port = 8999) { packet ->
                        if (uiState.sourceMode == DataSourceMode.LAPTOP_SIMULATOR) {
                            // 1. Run On-Device ML Inference on incoming vector
                            val inputVector = floatArrayOf(
                                packet.heartRate,
                                packet.spo2,
                                packet.bodyTemp,
                                packet.ambientTemp,
                                packet.aqi,
                                0.2f // baseline activity coefficient
                            )

                            val (outputProbabilities, latency) = edgeEngine.runInference(inputVector)

                            val maxIdx = outputProbabilities.indices.maxByOrNull { outputProbabilities[it] } ?: 0
                            val predictedRisk = when (maxIdx) {
                                0 -> "Normal (Low Strain)"
                                1 -> "Heat Exhaustion / Thermal Stress"
                                else -> "Severe Respiratory / Hypoxia Alert"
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

                            val triage = when {
                                alerts.any { it.isCritical } || maxIdx == 2 -> TriageLevel.CRITICAL_EMERGENCY
                                alerts.isNotEmpty() || maxIdx == 1 -> TriageLevel.MODERATE_STRAIN
                                else -> TriageLevel.STABLE
                            }

                            val triageMsg = alerts.firstOrNull()?.advisory
                                ?: "All baseline vitals within normal parameters."

                            // 3. Push to UI State
                            runOnUiThread {
                                val hrTrend = uiState.heartRate.trend.toMutableList().apply {
                                    add(packet.heartRate)
                                    if (size > 15) removeAt(0)
                                }
                                val spo2Trend = uiState.bloodOxygen.trend.toMutableList().apply {
                                    add(packet.spo2)
                                    if (size > 15) removeAt(0)
                                }

                                uiState = uiState.copy(
                                    triageLevel = triage,
                                    triageMessage = triageMsg,
                                    npuLatencyMs = latency,
                                    predictedRiskState = predictedRisk,
                                    ambientTemp = packet.ambientTemp,
                                    aqi = packet.aqi,
                                    humidity = 60f,
                                    heartRate = uiState.heartRate.copy(current = packet.heartRate, trend = hrTrend),
                                    bloodOxygen = uiState.bloodOxygen.copy(current = packet.spo2, trend = spo2Trend),
                                    bodyTemp = uiState.bodyTemp.copy(current = packet.bodyTemp),
                                    stepsWalked = if (packet.steps > 0) packet.steps else uiState.stepsWalked,
                                    caloriesBurned = if (packet.calories > 0) packet.calories else uiState.caloriesBurned,
                                    activityLevel = packet.activity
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
                            DocNetTab.INCIDENTS -> IncidentsScreen(state = uiState)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        telemetryServer?.stop()
        edgeEngine.close()
    }
}