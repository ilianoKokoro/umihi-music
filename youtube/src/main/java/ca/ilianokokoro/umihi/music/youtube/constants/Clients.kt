package ca.ilianokokoro.umihi.music.youtube.constants

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object Clients {

    val WEB_REMIX = buildJsonObject {
        put("clientName", "WEB_REMIX")
        put("clientVersion", "1.20261018.16.00")
        put("xClientName", "67")
        put("userAgent", UserAgents.DEFAULT_WEB)
        put("platform", "DESKTOP")
        put("hl", "en")
        put("gl", "US")
    }

    val VISION_OS = buildJsonObject {
        put("clientName", "VISIONOS")
        put("clientVersion", "0.1")
        put("xClientName", "101")
        put("userAgent", UserAgents.VISION_OS)
        put("osName", "visionOS")
        put("osVersion", "1.3.21O771")
        put("deviceMake", "Apple")
        put("deviceModel", "RealityDevice14,1")
        put("platform", "DESKTOP")
    }

    val ANDROID = buildJsonObject {
        put("clientName", "ANDROID")
        put("clientVersion", "20.10.38")
        put("androidSdkVersion", 34)
        put("xClientName", "3")
        put("userAgent", UserAgents.ANDROID_YOUTUBE)
    }

    val TRACKING_FALLBACK_ORDER = listOf(
        WEB_REMIX,
        ANDROID
    )
}
