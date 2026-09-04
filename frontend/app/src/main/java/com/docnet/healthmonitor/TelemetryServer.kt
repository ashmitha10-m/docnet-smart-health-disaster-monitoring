package com.docnet.healthmonitor

import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONObject
import java.net.InetSocketAddress

class TelemetryServer(
    port: Int = 8999,
    private val onDataReceived: (TelemetryPacket) -> Unit
) : WebSocketServer(InetSocketAddress(port)) {

    override fun onOpen(conn: WebSocket?, handshake: ClientHandshake?) {
        android.util.Log.d("DocNetServer", "Laptop connected: ${conn?.remoteSocketAddress}")
    }

    override fun onClose(conn: WebSocket?, code: Int, reason: String?, remote: Boolean) {
        android.util.Log.d("DocNetServer", "Laptop disconnected: $reason")
    }

    override fun onMessage(conn: WebSocket?, message: String?) {
        message?.let {
            try {
                val json = JSONObject(it)
                val packet = TelemetryPacket(
                    heartRate = json.optDouble("heart_rate", 78.0).toFloat(),
                    spo2 = json.optDouble("spo2", 98.0).toFloat(),
                    bodyTemp = json.optDouble("body_temp", 36.8).toFloat(),
                    ambientTemp = json.optDouble("ambient_temp", 32.0).toFloat(),
                    aqi = json.optDouble("aqi", 50.0).toFloat(),
                    activity = json.optString("activity", "Resting"),
                    steps = json.optInt("steps", 0),
                    calories = json.optInt("calories", 0)
                )
                onDataReceived(packet)
            } catch (e: Exception) {
                android.util.Log.e("DocNetServer", "Failed to parse telemetry: ${e.message}")
            }
        }
    }

    override fun onError(conn: WebSocket?, ex: Exception?) {
        android.util.Log.e("DocNetServer", "Server error: ${ex?.message}")
    }

    override fun onStart() {
        android.util.Log.d("DocNetServer", "Telemetry server listening on port 8080")
    }
}

data class TelemetryPacket(
    val heartRate: Float,
    val spo2: Float,
    val bodyTemp: Float,
    val ambientTemp: Float,
    val aqi: Float,
    val activity: String,
    val steps: Int,
    val calories: Int
)