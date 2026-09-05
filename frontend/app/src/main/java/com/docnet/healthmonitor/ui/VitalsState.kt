package com.docnet.healthmonitor.ui

enum class DataSourceMode {
    GALAXY_FIT,
    LAPTOP_SIMULATOR
}

enum class TriageLevel {
    STABLE,
    MODERATE_STRAIN,
    CRITICAL_EMERGENCY
}

data class VitalMetric(
    val current: Float,
    val expected: Float,
    val unit: String,
    val trend: List<Float>
)
data class IncidentRecord(
    val timestamp: String,
    val title: String,
    val description: String,
    val severity: TriageLevel
)

data class VitalsUiState(
    val currentTab: DocNetTab = DocNetTab.VITALS,
    val sourceMode: DataSourceMode = DataSourceMode.LAPTOP_SIMULATOR,
    val triageLevel: TriageLevel = TriageLevel.STABLE,
    val triageMessage: String = "All baseline vitals within normal parameters.",
    val npuLatencyMs: Long = 0L,
    val predictedRiskState: String = "Normal (Low Strain)",
    val ambientTemp: Float = 32.0f,
    val aqi: Float = 75.0f,
    val humidity: Float = 60.0f,
    val heartRate: VitalMetric = VitalMetric(
        current = 78f,
        expected = 75f,
        unit = "BPM",
        trend = listOf(72f, 74f, 75f, 78f, 80f, 79f, 78f)
    ),
    val bloodOxygen: VitalMetric = VitalMetric(
        current = 98f,
        expected = 99f,
        unit = "%",
        trend = listOf(98f, 98f, 99f, 97f, 98f, 98f, 98f)
    ),
    val bodyTemp: VitalMetric = VitalMetric(
        current = 36.8f,
        expected = 36.7f,
        unit = "°C",
        trend = listOf(36.6f, 36.7f, 36.7f, 36.8f, 36.8f)
    ),
    val stepsWalked: Int = 4230,
    val caloriesBurned: Int = 345,
    val activityLevel: String = "Resting",
    val incidentLogs: List<IncidentRecord> = emptyList(),
    // Post-Disaster Beacon Tracking
    val activeSosPayload: String? = null,
    val isSosTransmitted: Boolean = false
)
enum class DocNetTab(val label: String) {
    VITALS("Vitals"),
    ENVIRONMENT("Environment"),
    INCIDENTS("Incidents")
}