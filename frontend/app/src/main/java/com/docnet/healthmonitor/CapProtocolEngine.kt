package com.docnet.healthmonitor

import android.content.Context
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

data class CapAlert(
    val identifier: String,
    val sender: String,
    val event: String,
    val urgency: String,
    val severity: String,
    val certainty: String,
    val headline: String,
    val description: String,
    val instruction: String,
    val areaDesc: String
)

data class DisasterProtocol(
    val disasterType: String,
    val duringInstructions: List<String>,
    val afterInstructions: List<String>,
    val source: String
)

class CapProtocolEngine(private val context: Context) {

    private val protocolsJson: JSONObject by lazy {
        val jsonStr = context.assets.open("protocols.json").bufferedReader().use { it.readText() }
        JSONObject(jsonStr)
    }

    /**
     * Parses official OASIS CAP v1.2 XML strings (SACHET / NDMA feeds)
     */
    fun parseCapXml(xmlContent: String): CapAlert {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = true
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xmlContent))

        var eventType = parser.eventType
        var currentTag = ""

        var identifier = ""
        var sender = ""
        var event = ""
        var urgency = ""
        var severity = ""
        var certainty = ""
        var headline = ""
        var description = ""
        var instruction = ""
        var areaDesc = ""

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> currentTag = parser.name
                XmlPullParser.TEXT -> {
                    val text = parser.text.trim()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "identifier" -> identifier = text
                            "sender" -> sender = text
                            "event" -> event = text
                            "urgency" -> urgency = text
                            "severity" -> severity = text
                            "certainty" -> certainty = text
                            "headline" -> headline = text
                            "description" -> description = text
                            "instruction" -> instruction = text
                            "areaDesc" -> areaDesc = text
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return CapAlert(identifier, sender, event, urgency, severity, certainty, headline, description, instruction, areaDesc)
    }

    /**
     * Maps the parsed CAP disaster event to official NIDM survival protocols
     */
    fun getProtocol(disasterType: String): DisasterProtocol? {
        val key = disasterType.lowercase().trim()
        if (!protocolsJson.has(key)) return null

        val obj = protocolsJson.getJSONObject(key)
        val duringList = mutableListOf<String>()
        val duringArr = obj.optJSONArray("during")
        if (duringArr != null) {
            for (i in 0 until duringArr.length()) duringList.add(duringArr.getString(i))
        }

        val afterList = mutableListOf<String>()
        val afterArr = obj.optJSONArray("after")
        if (afterArr != null) {
            for (i in 0 until afterArr.length()) afterList.add(afterArr.getString(i))
        }

        return DisasterProtocol(
            disasterType = key,
            duringInstructions = duringList,
            afterInstructions = afterList,
            source = obj.optString("source", "NIDM")
        )
    }
}