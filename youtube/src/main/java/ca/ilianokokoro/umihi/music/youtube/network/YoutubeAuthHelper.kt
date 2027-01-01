package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Clients
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import io.ktor.http.Url
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Clock

object YoutubeAuthHelper {

    fun buildContextBody(
        idName: String? = null,
        id: String? = null,
        auth: YoutubeAuth? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        builder: JsonObjectBuilder.() -> Unit = {},
    ): JsonObject {
        val clientToUse = client ?: Clients.WEB_REMIX

        return buildJsonObject {
            val user = buildJsonObject {
                put("lockedSafetyMode", JsonPrimitive(false))

                auth?.dataSyncId?.let {
                    put("onBehalfOfUser", JsonPrimitive(it))
                }
            }

            val context = buildJsonObject {
                put("client", clientToUse)
                put("user", user)

                visitorData?.let {
                    put("visitorData", JsonPrimitive(it))
                }
            }

            put("context", context)

            if (idName != null) {
                put(idName, JsonPrimitive(id))
            }

            builder()
        }
    }

    fun buildHeaders(
        url: String,
        auth: YoutubeAuth? = null,
        visitorData: String? = null,
        client: JsonObject? = null,
    ): Map<String, String> {
        val parsedUrl = Url(url)
        val origin = "${parsedUrl.protocol.name}://${parsedUrl.host}"

        val clientToUse = client ?: Clients.WEB_REMIX

        val now = Clock.System.now()
        val nowMs = now.toEpochMilliseconds()
        val timeZone = TimeZoneContext.System.currentTimeZone()
        val utcOffsetMinutes = timeZone.offsetAt(now).totalSeconds / 60

        val headers = mutableMapOf(
            "Content-Type" to "application/json; charset=utf-8",
            "Origin" to origin,
            "Referer" to "$origin/",
            "X-Goog-Api-Format-Version" to "1",
            "X-Origin" to origin,
            "X-Goog-Event-Time" to nowMs.toString(),
            "X-Goog-Request-Time" to nowMs.toString(),
            "X-YouTube-Utc-Offset" to utcOffsetMinutes.toString(),
            "X-YouTube-Time-Zone" to timeZone.id
        )

        clientToUse["clientVersion"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let {
                headers["X-YouTube-Client-Version"] = it
            }

        clientToUse["xClientName"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let {
                headers["X-YouTube-Client-Name"] = it
            }

        clientToUse["userAgent"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let {
                headers["User-Agent"] = it
            }

        visitorData?.let {
            headers["X-Goog-Visitor-Id"] = it
        }

        auth?.let {
            headers["Cookie"] = it.cookies

            val cookieMap = it.cookieMap
            val sapisidCookie = cookieMap["SAPISID"] ?: cookieMap["__Secure-3PAPISID"]

            if (sapisidCookie != null) {
                headers["Authorization"] = generateSapisidHash(sapisidCookie, origin)
            }
        }

        return headers
    }

    private fun generateSapisidHash(sapisidCookie: String, origin: String): String {
        val currentTime = Clock.System.now().epochSeconds
        val sapisidHash = sha1("$currentTime $sapisidCookie $origin")
        val fullAuthToken = "${currentTime}_$sapisidHash"
        return "SAPISIDHASH $fullAuthToken SAPISID1PHASH $fullAuthToken SAPISID3PHASH $fullAuthToken"
    }

    private fun sha1(input: String): String {
        return input.encodeUtf8().sha1().hex()
    }
}
