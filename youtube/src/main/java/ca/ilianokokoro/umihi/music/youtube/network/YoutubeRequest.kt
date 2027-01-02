package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Clients
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.http.Url
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Clock
import kotlin.time.Instant

internal fun buildYoutubeContextBody(
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
    builder: JsonObjectBuilder.() -> Unit = {},
): JsonObject {
    val clientToUse = client ?: Clients.WEB_REMIX

    return buildJsonObject {
        val user = buildJsonObject {
            put("lockedSafetyMode", false)

            auth?.dataSyncId?.let {
                put("onBehalfOfUser", it)
            }
        }

        val context = buildJsonObject {
            put("client", clientToUse)
            put("user", user)

            visitorData?.let {
                put("visitorData", it)
            }
        }

        put("context", context)
        builder()
    }
}

internal fun buildYoutubeRequestHeaders(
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
        "Origin" to origin,
        "Referer" to "$origin/",
        "X-Goog-Api-Format-Version" to "1",
        "X-Origin" to origin,
        "X-Goog-Event-Time" to nowMs.toString(),
        "X-Goog-Request-Time" to nowMs.toString(),
        "X-YouTube-Utc-Offset" to utcOffsetMinutes.toString(),
        "X-YouTube-Time-Zone" to timeZone.id,
    )

    fun putClientHeader(clientKey: String, headerName: String) {
        clientToUse[clientKey]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let { headers[headerName] = it }
    }

    putClientHeader("clientVersion", "X-YouTube-Client-Version")
    putClientHeader("xClientName", "X-YouTube-Client-Name")
    putClientHeader("userAgent", "User-Agent")

    visitorData?.let {
        headers["X-Goog-Visitor-Id"] = it
    }

    auth?.let {
        headers["Cookie"] = it.cookies
        it.sapisidAuthorizationHeader(origin, now)?.let { value ->
            headers["Authorization"] = value
        }
    }

    return headers
}

internal fun buildYoutubeDefaultHeaders(url: String): Map<String, String> {
    return linkedMapOf("Content-Type" to "application/json; charset=utf-8") +
        buildYoutubeRequestHeaders(url = url)
}

internal fun HttpRequestBuilder.applyYoutubeRequestHeaders(
    url: String,
    auth: YoutubeAuth? = null,
    visitorData: String? = null,
    client: JsonObject? = null,
) {
    buildYoutubeRequestHeaders(
        url = url,
        auth = auth,
        visitorData = visitorData,
        client = client,
    ).forEach { (name, value) ->
        header(name, value)
    }
}

internal fun YoutubeAuth.sapisidAuthorizationHeader(
    origin: String,
    now: Instant,
): String? {
    val sapisidCookie = cookieMap["SAPISID"] ?: cookieMap["__Secure-3PAPISID"] ?: return null
    val currentTime = now.epochSeconds
    val sapisidHash = sha1("$currentTime $sapisidCookie $origin")
    val fullAuthToken = "${currentTime}_$sapisidHash"

    return "SAPISIDHASH $fullAuthToken SAPISID1PHASH $fullAuthToken SAPISID3PHASH $fullAuthToken"
}

private fun sha1(input: String): String {
    return input.encodeUtf8().sha1().hex()
}
