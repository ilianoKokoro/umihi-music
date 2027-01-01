package ca.ilianokokoro.umihi.music.youtube.constants

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

object Clients {

    val WEB_REMIX = buildJsonObject {
        put("clientName", JsonPrimitive("WEB_REMIX"))
        put("clientVersion", JsonPrimitive("1.20261018.16.00"))
        put("xClientName", JsonPrimitive("67"))
        put("userAgent", JsonPrimitive(UserAgents.DEFAULT_WEB))
        put("platform", JsonPrimitive("DESKTOP"))
        put("hl", JsonPrimitive("en"))
        put("gl", JsonPrimitive("US"))
    }

    val VISION_OS = buildJsonObject {
        put("clientName", JsonPrimitive("VISIONOS"))
        put("clientVersion", JsonPrimitive("0.1"))
        put("xClientName", JsonPrimitive("101"))
        put("userAgent", JsonPrimitive(UserAgents.VISION_OS))
        put("osName", JsonPrimitive("visionOS"))
        put("osVersion", JsonPrimitive("1.3.21O771"))
        put("deviceMake", JsonPrimitive("Apple"))
        put("deviceModel", JsonPrimitive("RealityDevice14,1"))
        put("platform", JsonPrimitive("DESKTOP"))
    }

    val ANDROID = buildJsonObject {
        put("clientName", JsonPrimitive("ANDROID"))
        put("clientVersion", JsonPrimitive("20.10.38"))
        put("androidSdkVersion", JsonPrimitive(34))
        put("xClientName", JsonPrimitive("3"))
        put("userAgent", JsonPrimitive(UserAgents.ANDROID_YOUTUBE))
    }

    val TRACKING_FALLBACK_ORDER = listOf(
        WEB_REMIX,
        ANDROID
    )
}
