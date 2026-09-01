package com.docnet.healthmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var edgeEngine: EdgeAIEngine
    private lateinit var alertEngine: DisasterAlertEngine
    private lateinit var healthConnectManager: HealthConnectManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        edgeEngine = EdgeAIEngine(this)
        alertEngine = DisasterAlertEngine()
        healthConnectManager = HealthConnectManager(this)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0F172A)
                ) {
                    DocNetDashboard(
                        edgeEngine = edgeEngine,
                        alertEngine = alertEngine,
                        healthConnectManager = healthConnectManager
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        edgeEngine.close()
    }
}

@Composable
fun DocNetDashboard(
    edgeEngine: EdgeAIEngine,
    alertEngine: DisasterAlertEngine,
    healthConnectManager: HealthConnectManager
) {
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var heartRate by remember { mutableFloatStateOf(78f) }
    var spO2 by remember { mutableFloatStateOf(97f) }
    var skinTemp by remember { mutableFloatStateOf(36.6f) }

    var ambientTemp by remember { mutableFloatStateOf(32f) }
    var humidity by remember { mutableFloatStateOf(55f) }
    var aqi by remember { mutableFloatStateOf(85f) }
    var activityLevel by remember { mutableFloatStateOf(0.2f) }

    var inferenceLatencyMs by remember { mutableLongStateOf(0L) }
    var predictedRisk by remember { mutableStateOf("Ready (Idle)") }
    var riskColor by remember { mutableStateOf(Color(0xFF38BDF8)) }
    var activeAlerts by remember { mutableStateOf<List<DisasterAlert>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DocNet Edge AI",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "100% Offline • Qualcomm Hexagon / NPU",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            Button(
                onClick = {
                    coroutineScope.launch {
                        heartRate = healthConnectManager.getLatestHeartRate()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Sync Fit 3", fontSize = 12.sp, color = Color(0xFF38BDF8))
            }
        }

        Text("Live Wearable Vitals", fontWeight = FontWeight.SemiBold, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard("Heart Rate", "${heartRate.toInt()} bpm", Color(0xFFF43F5E), Modifier.weight(1f))
            MetricCard("SpO2", "${spO2.toInt()} %", Color(0xFF38BDF8), Modifier.weight(1f))
            MetricCard("Skin Temp", "${"%.1f".format(skinTemp)} °C", Color(0xFFF59E0B), Modifier.weight(1f))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Disaster & Environment Simulation", fontWeight = FontWeight.Bold, color = Color.White)

                Text("Ambient Temp: ${ambientTemp.toInt()} °C", fontSize = 13.sp, color = Color(0xFFCBD5E1))
                Slider(
                    value = ambientTemp,
                    onValueChange = { ambientTemp = it },
                    valueRange = 15f..50f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFFF59E0B), activeTrackColor = Color(0xFFF59E0B))
                )

                Text("Air Quality Index (AQI): ${aqi.toInt()}", fontSize = 13.sp, color = Color(0xFFCBD5E1))
                Slider(
                    value = aqi,
                    onValueChange = { aqi = it },
                    valueRange = 20f..500f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFFA855F7), activeTrackColor = Color(0xFFA855F7))
                )

                Text("Simulated Blood SpO2: ${spO2.toInt()} %", fontSize = 13.sp, color = Color(0xFFCBD5E1))
                Slider(
                    value = spO2,
                    onValueChange = { spO2 = it },
                    valueRange = 75f..100f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF38BDF8), activeTrackColor = Color(0xFF38BDF8))
                )
            }
        }

        Button(
            onClick = {
                val inputVector = floatArrayOf(heartRate, spO2, skinTemp, ambientTemp, aqi, activityLevel)

                val (outputProbabilities, latency) = edgeEngine.runInference(inputVector)
                inferenceLatencyMs = latency

                activeAlerts = alertEngine.evaluate(heartRate, spO2, skinTemp, ambientTemp, humidity, aqi)

                val maxIdx = outputProbabilities.indices.maxByOrNull { outputProbabilities[it] } ?: 0
                when (maxIdx) {
                    0 -> {
                        predictedRisk = "Normal (Low Strain)"
                        riskColor = Color(0xFF22C55E)
                    }
                    1 -> {
                        predictedRisk = "Heat Exhaustion / Thermal Stress"
                        riskColor = Color(0xFFF97316)
                    }
                    else -> {
                        predictedRisk = "Severe Respiratory / Cardiac Alert"
                        riskColor = Color(0xFFEF4444)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Run On-Device NPU Inference", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Predicted Risk State:", color = Color(0xFF94A3B8), fontSize = 13.sp)
                    Text("NPU Latency: ${inferenceLatencyMs} ms", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(text = predictedRisk, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = riskColor)
            }
        }

        if (activeAlerts.isNotEmpty()) {
            Text("Active Physiological Advisories", fontWeight = FontWeight.SemiBold, color = Color.White)
            activeAlerts.forEach { alert ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (alert.isCritical) Color(0xFF450A0A) else Color(0xFF451A03)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "⚠ ${alert.hazardType}",
                            fontWeight = FontWeight.Bold,
                            color = if (alert.isCritical) Color(0xFFFCA5A5) else Color(0xFFFDBA74),
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = alert.advisory, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, accentColor: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 11.sp, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accentColor)
        }
    }
}