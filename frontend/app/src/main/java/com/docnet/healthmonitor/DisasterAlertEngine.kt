package com.docnet.healthmonitor

data class DisasterAlert(
    val hazardType: String,
    val isCritical: Boolean,
    val advisory: String
)

class DisasterAlertEngine {

    fun calculatePSI(skinTemp: Float, hr: Float): Float {
        val tCore0 = 37.0f
        val hr0 = 70.0f

        // Prevent negative components when vitals are cool/resting
        val tComponent = ((skinTemp - tCore0) / (39.5f - tCore0)).coerceAtLeast(0.0f)
        val hrComponent = ((hr - hr0) / (180.0f - hr0)).coerceAtLeast(0.0f)

        return (5.0f * tComponent + 5.0f * hrComponent).coerceIn(0.0f, 10.0f)
    }

    fun calculateHeatIndex(tempC: Float, rh: Float): Float {
        // Below 27°C (80°F), heat index is essentially equal to dry bulb temperature
        if (tempC < 27.0f) return tempC

        val tF = tempC * 9f / 5f + 32f
        val hiF = -42.379 + 2.04901523 * tF + 10.14333127 * rh - 0.22475541 * tF * rh -
                0.00683783 * tF * tF - 0.05481717 * rh * rh + 0.00122874 * tF * tF * rh +
                0.00085282 * tF * rh * rh - 0.00000199 * tF * tF * rh * rh
        return ((hiF - 32.0) * 5.0 / 9.0).toFloat()
    }

    fun evaluate(
        hr: Float,
        spO2: Float,
        skinTemp: Float,
        ambientTemp: Float,
        humidity: Float,
        aqi: Float
    ): List<DisasterAlert> {
        val alerts = mutableListOf<DisasterAlert>()

        val psi = calculatePSI(skinTemp, hr)
        val heatIndex = calculateHeatIndex(ambientTemp, humidity)

        // Raised to 42.0°C (~108°F extreme caution band) to avoid triggering on typical warm ambient air
        if (heatIndex >= 42.0f || psi >= 7.0f) {
            alerts.add(
                DisasterAlert(
                    hazardType = "Heat Stress / Dehydration",
                    isCritical = heatIndex >= 48.0f || psi >= 8.5f,
                    advisory = "Elevated thermal load. Seek shade and hydrate immediately."
                )
            )
        }

        if (aqi >= 200f || (aqi >= 150f && spO2 < 93f)) {
            alerts.add(
                DisasterAlert(
                    hazardType = "Respiratory Distress Hazard",
                    isCritical = spO2 <= 90f || aqi >= 300f,
                    advisory = "Hazardous air quality detected. Wear N95/respirator gear."
                )
            )
        }

        return alerts
    }
}