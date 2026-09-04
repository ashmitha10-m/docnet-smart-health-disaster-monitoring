package com.docnet.healthmonitor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween



@Composable
fun VitalsScreen(
    state: VitalsUiState,
    onToggleSource: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0F172A) // Dark slate background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Telemetry Mode & Latency Header
            item {
                TelemetrySourceHeader(
                    sourceMode = state.sourceMode,
                    latencyMs = state.npuLatencyMs,
                    onToggleSource = onToggleSource
                )
            }

            // 2. Disaster Triage Status Banner
            item {
                TriageStatusCard(
                    level = state.triageLevel,
                    message = state.triageMessage,
                    latencyMs = state.npuLatencyMs
                )
            }

            // 3. Expandable Primary Vital Cards
            item {
                ExpandableVitalCard(
                    title = "Heart Rate",
                    metric = state.heartRate,
                    accentColor = Color(0xFFEF4444)
                )
            }

            item {
                ExpandableVitalCard(
                    title = "Blood Oxygen (SpO2)",
                    metric = state.bloodOxygen,
                    accentColor = Color(0xFF06B6D4)
                )
            }

            item {
                ExpandableVitalCard(
                    title = "Core Body Temperature",
                    metric = state.bodyTemp,
                    accentColor = Color(0xFFF59E0B)
                )
            }
            item {
                EnvironmentMetricRow(
                    ambientTemp = state.ambientTemp,
                    aqi = state.aqi,
                    humidity = state.humidity
                )
            }
            // 4. Quick Activity & Ergonomics Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiniSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Steps",
                        value = "${state.stepsWalked}",
                        subtitle = "Target: 8000"
                    )
                    MiniSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Calories",
                        value = "${state.caloriesBurned} kcal",
                        subtitle = "Active Burn"
                    )
                    MiniSummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Activity",
                        value = state.activityLevel,
                        subtitle = "Motion Classifier"
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetrySourceHeader(
    sourceMode: DataSourceMode,
    latencyMs: Long,
    onToggleSource: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "DocNet Edge Engine",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "NPU Latency: ${latencyMs}ms | Local Execution",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8)
            )
        }

        // Toggle Chip
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (sourceMode == DataSourceMode.LAPTOP_SIMULATOR) Color(0xFF1E293B) else Color(
                0xFF064E3B
            ),
            modifier = Modifier
                .clickable { onToggleSource() }
                .border(
                    1.dp,
                    if (sourceMode == DataSourceMode.LAPTOP_SIMULATOR) Color(0xFF38BDF8) else Color(
                        0xFF10B981
                    ),
                    androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (sourceMode == DataSourceMode.LAPTOP_SIMULATOR) Color(0xFF38BDF8) else Color(
                                0xFF10B981
                            ),
                            CircleShape
                        )
                )
                Text(
                    text = if (sourceMode == DataSourceMode.LAPTOP_SIMULATOR) "Source: Laptop Sim" else "Source: Fit 3 BLE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun TriageStatusCard(level: TriageLevel, message: String, latencyMs: Long = 0L) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")

    val pulseColor by infiniteTransition.animateColor(
        initialValue = Color(0xFFEF4444),
        targetValue = Color(0xFF450A0A),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "criticalPulse"
    )

    val (bgColor, borderColor, title) = when (level) {
        TriageLevel.STABLE -> Triple(
            Color(0xFF064E3B).copy(alpha = 0.4f),
            Color(0xFF10B981),
            "TRIAGE: STABLE"
        )
        TriageLevel.MODERATE_STRAIN -> Triple(
            Color(0xFF78350F).copy(alpha = 0.5f),
            Color(0xFFF59E0B),
            "TRIAGE: ELEVATED STRAIN"
        )
        TriageLevel.CRITICAL_EMERGENCY -> Triple(
            pulseColor,
            Color(0xFFEF4444),
            "TRIAGE: CRITICAL EMERGENCY"
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor, shape = RoundedCornerShape(12.dp))
            .border(2.dp, borderColor, shape = RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = borderColor
                )
                Text(
                    text = "NPU: ${latencyMs}ms",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8)
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = message,
                fontSize = 12.sp,
                color = Color.White
            )
        }
    }
}

@Composable
fun ExpandableVitalCard(
    title: String,
    metric: VitalMetric,
    accentColor: Color
) {
    var expanded by remember { mutableStateOf(false) }
    val deviation = metric.current - metric.expected

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Title and Live Value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF94A3B8)
                )
                Text(
                    text = "${metric.current} ${metric.unit}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Sub-metrics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Expected (ML): ${metric.expected} ${metric.unit}",
                    fontSize = 12.sp,
                    color = Color(0xFFCBD5E1)
                )
                Text(
                    text = "Deviation: ${if (deviation >= 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", deviation)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (abs(deviation) > 15f) Color(0xFFEF4444) else Color(0xFF10B981)
                )
            }

            // Expanded Section: Real-time Sparkline Graph
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "Real-Time Trend (Last 60s)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF64748B)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SparklineGraph(
                        points = metric.trend,
                        lineColor = accentColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SparklineGraph(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier // Add '= Modifier'
) {
    if (points.size < 2) return

    Canvas(modifier = modifier) {
        val minVal = points.minOrNull() ?: 0f
        val maxVal = points.maxOrNull() ?: 1f
        val range = (maxVal - minVal).coerceAtLeast(1f)

        val widthStep = size.width / (points.size - 1)
        val path = Path()

        points.forEachIndexed { index, value ->
            val x = index * widthStep
            val normalizedY = 1f - ((value - minVal) / range)
            val y = normalizedY * size.height

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
            // Draw discrete point nodes
            drawCircle(
                color = lineColor,
                radius = 3.dp.toPx(),
                center = Offset(x, y)
            )
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
fun MiniSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier // Add '= Modifier' and keep it at the end
) {
    Card(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, fontSize = 11.sp, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 10.sp, color = Color(0xFF64748B))
        }
    }
}
@Composable
fun EnvironmentMetricRow(ambientTemp: Float, aqi: Float, humidity: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Environmental Telemetry",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF94A3B8)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Ambient Temp", fontSize = 11.sp, color = Color(0xFF64748B))
                    Text("${ambientTemp}°C", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
                }
                Column {
                    Text("Air Quality (AQI)", fontSize = 11.sp, color = Color(0xFF64748B))
                    Text(
                        "${aqi.toInt()}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (aqi > 200f) Color(0xFFEF4444) else Color(0xFFA855F7)
                    )
                }
                Column {
                    Text("Humidity", fontSize = 11.sp, color = Color(0xFF64748B))
                    Text("${humidity.toInt()}%", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                }
            }
        }
    }
}