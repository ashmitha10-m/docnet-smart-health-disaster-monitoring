package com.docnet.healthmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EnvironmentScreen(state: VitalsUiState) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Environmental Sensor Grid",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Real-time atmospheric hazards & heat index",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Air Quality Index (AQI)", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Text(
                        "${state.aqi.toInt()} AQI",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = if (state.aqi > 250f) Color(0xFFEF4444) else Color(0xFFA855F7)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.aqi > 250f) "Hazardous: Respiratory gear required immediately" else "Air quality nominal",
                        fontSize = 12.sp,
                        color = if (state.aqi > 250f) Color(0xFFF87171) else Color(0xFF64748B)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Ambient Temp", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text("${state.ambientTemp}°C", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
                        Text("Zone: Outdoor Base", fontSize = 11.sp, color = Color(0xFF64748B))
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Relative Humidity", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        Text("${state.humidity.toInt()}%", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                        Text("Wet bulb tracking", fontSize = 11.sp, color = Color(0xFF64748B))
                    }
                }
            }
        }
    }
}

@Composable
fun IncidentsScreen(state: VitalsUiState) {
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

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE STATUS: ${state.triageLevel.name}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (state.triageLevel) {
                                TriageLevel.CRITICAL_EMERGENCY -> Color(0xFFEF4444)
                                TriageLevel.MODERATE_STRAIN -> Color(0xFFF59E0B)
                                else -> Color(0xFF10B981)
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(state.triageMessage, fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }
    }
}