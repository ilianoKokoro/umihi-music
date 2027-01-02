package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun HttpRequestBuilder.applyYoutubeHeaders(headers: Map<String, String>) {
    headers.forEach { (name, value) ->
        if (!name.equals("Content-Type", ignoreCase = true)) {
            header(name, value)
        }
    }
}

internal suspend fun HttpClient.postYoutubeJson(
    urlString: String,
    body: JsonObject,
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
): HttpResponse {
    val headers = YoutubeAuthHelper.buildHeaders(urlString, auth, visitorData, client)
    return post(urlString) {
        applyYoutubeHeaders(headers)
        contentType(ContentType.Application.Json)
        setBody(body.toString())
    }
}

internal suspend fun HttpClient.postYoutubeEmpty(
    urlString: String,
    auth: YoutubeAuth,
): HttpResponse {
    val headers = YoutubeAuthHelper.buildHeaders(urlString, auth)
    return post(urlString) {
        applyYoutubeHeaders(headers)
        contentType(ContentType.Application.Json)
        setBody("")
    }
}

internal suspend fun HttpClient.postInnertube(
    urlString: String,
    client: JsonObject? = null,
    auth: YoutubeAuth? = null,
    visitorData: String? = null,
    bodyBuilder: JsonObjectBuilder.() -> Unit = {}
): HttpResponse {
    val requestPayload = YoutubeAuthHelper.buildContextBody(
        auth = auth,
        client = client,
        visitorData = visitorData,
        builder = bodyBuilder,
    )
    return postYoutubeJson(
        urlString = urlString,
        body = requestPayload,
        auth = auth,
        client = client,
        visitorData = visitorData,
    )
}

internal suspend fun HttpClient.postPlayer(
    videoId: String,
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
    includePlaybackContext: Boolean = false,
): String {
    return postInnertube(
        urlString = Urls.Innertube.PLAYER,
        client = client,
        auth = auth,
        visitorData = visitorData,
    ) {
        put("videoId", videoId)
        if (includePlaybackContext) {
            put(
                "playbackContext",
                buildJsonObject {
                    put(
                        "adPlaybackContext",
                        buildJsonObject {
                            put("pyv", true)
                        }
                    )
                }
            )
        }
    }.bodyAsText()
}
