package com.docnet.healthmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EnvironmentScreen(state: VitalsUiState) {
    // Air Quality Index (AQI) Categorization
    val (aqiCategory, aqiColor, aqiAdvisory) = when {
        state.aqi <= 50 -> Triple("Good", Color(0xFF22C55E), "Air quality is satisfactory. No health risks.")
        state.aqi <= 100 -> Triple("Moderate", Color(0xFFEAB308), "Acceptable quality. Sensitive individuals should observe symptoms.")
        state.aqi <= 200 -> Triple("Unhealthy", Color(0xFFF97316), "General public may experience health effects; limit prolonged exertion.")
        state.aqi <= 300 -> Triple("Very Unhealthy", Color(0xFFEF4444), "Health alert: increased likelihood of serious respiratory symptoms.")
        else -> Triple("Hazardous", Color(0xFFA855F7), "Emergency conditions: toxic or dense gas detected. Deploy respirators immediately.")
    }

    // Simplified Heat Index Approximation (Rothfusz / NOAA standard)
    val heatIndex = calculateHeatIndex(state.ambientTemp, state.humidity)
    val (heatRisk, heatColor, heatAdvisory) = when {
        heatIndex < 27f -> Triple("Normal", Color(0xFF22C55E), "Safe thermal exposure conditions.")
        heatIndex < 33f -> Triple("Caution", Color(0xFFEAB308), "Fatigue possible with prolonged exposure/activity.")
        heatIndex < 41f -> Triple("Extreme Caution", Color(0xFFF97316), "Heat cramps and heat exhaustion possible.")
        heatIndex < 54f -> Triple("Danger", Color(0xFFEF4444), "Heat exhaustion likely; heat stroke imminent with prolonged activity.")
        else -> Triple("Extreme Danger", Color(0xFFDC2626), "Heat stroke highly likely. Immediate evacuation to cooling shelter.")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Environmental Telemetry",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Ambient disaster monitoring & exposure hazard analysis",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        }

        // AQI Primary Gauge Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "AIR QUALITY INDEX",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${state.aqi.roundToInt()}",
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Black,
                                    color = aqiColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "AQI",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }

                        // Category Pill
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = aqiColor.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, aqiColor)
                        ) {
                            Text(
                                text = aqiCategory.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = aqiColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Segmented Progress Bar (0 to 500 AQI)
                    val aqiRatio = (state.aqi / 500f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF334155))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(aqiRatio)
                                .background(aqiColor)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = aqiAdvisory,
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Thermal Load & Heat Index Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CALCULATED HEAT INDEX",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = String.format(Locale.US, "%.1f°C", heatIndex),                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Black,
                                    color = heatColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "apparent",
                                    fontSize = 13.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = heatColor.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, heatColor)
                        ) {
                            Text(
                                text = heatRisk.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heatColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = heatAdvisory,
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Ambient Sensor Readings Grid (Temp & Humidity)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Ambient Temperature Card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "AMBIENT TEMP",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f°C", state.ambientTemp),                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.ambientTemp >= 38f) Color(0xFFEF4444) else Color.White
                        )
                        Text(
                            text = if (state.ambientTemp >= 38f) "High Heat Exposure" else "Nominal Range",
                            fontSize = 11.sp,
                            color = if (state.ambientTemp >= 38f) Color(0xFFFCA5A5) else Color(0xFF64748B)
                        )
                    }
                }

                // Humidity Card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "HUMIDITY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "%.0f%%", state.humidity),                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                        Text(
                            text = "Moisture Saturation",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }
    }
}

// NOAA Heat Index simplified formula for Celsius
private fun calculateHeatIndex(tempC: Float, humidity: Float): Float {
    if (tempC < 27f) return tempC
    val hi = -8.784695 + 1.61139411 * tempC + 2.338549 * humidity - 0.14611605 * tempC * humidity -
            0.012308094 * (tempC * tempC) - 0.016424828 * (humidity * humidity) +
            0.002211732 * (tempC * tempC) * humidity + 0.00072546 * tempC * (humidity * humidity) -
            0.0003582 * (tempC * tempC) * (humidity * humidity)
    return hi.toFloat().coerceAtLeast(tempC)
}

@Composable
fun IncidentsScreen(
    state: VitalsUiState,
    onDismissSos: () -> Unit = {},
    onTransmitSos: (String) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Incident Audit Trail",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Autonomous triage triggers and logged events",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        }

        // Post-Disaster Emergency SOS Card (Latched)
        if (state.activeSosPayload != null && state.isSosTransmitted) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "POST-DISASTER SOS BEACON ACTIVE",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFCA5A5)
                            )
                            Button(
                                onClick = onDismissSos,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Acknowledge", fontSize = 10.sp, color = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Payload queued for Offline / Mesh / SMS Relay:",
                            fontSize = 11.sp,
                            color = Color(0xFFE2E8F0)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.activeSosPayload,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFDE047)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dispatch / Transmit Button
                        Button(
                            onClick = { onTransmitSos(state.activeSosPayload) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "TRANSMIT SOS / DISPATCH RELAY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Incident Logs list
        if (state.incidentLogs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
                ) {
                    Text(
                        text = "No emergency triggers recorded. All telemetry nominal.",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.incidentLogs.size) { index ->
                val incident = state.incidentLogs[index]
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (incident.severity == TriageLevel.CRITICAL_EMERGENCY)
                            Color(0xFF450A0A) else Color(0xFF78350F)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = incident.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (incident.severity == TriageLevel.CRITICAL_EMERGENCY)
                                    Color(0xFFF87171) else Color(0xFFFBBF24)
                            )
                            Text(
                                text = incident.timestamp,
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = incident.description,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}