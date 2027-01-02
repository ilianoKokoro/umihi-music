package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import io.ktor.client.HttpClient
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

private suspend fun HttpClient.postYoutube(
    urlString: String,
    body: String,
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
): HttpResponse {
    return post(urlString) {
        applyYoutubeRequestHeaders(
            url = urlString,
            auth = auth,
            visitorData = visitorData,
            client = client,
        )
        contentType(ContentType.Application.Json)
        setBody(body)
    }
}

internal suspend fun HttpClient.postYoutubeJson(
    urlString: String,
    body: JsonObject,
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
): HttpResponse {
    return postYoutube(
        urlString = urlString,
        body = body.toString(),
        auth = auth,
        client = client,
        visitorData = visitorData,
    )
}

internal suspend fun HttpClient.postYoutubeEmpty(
    urlString: String,
    auth: YoutubeAuth,
): HttpResponse {
    return postYoutube(
        urlString = urlString,
        body = "",
        auth = auth,
    )
}

internal suspend fun HttpClient.postInnertube(
    urlString: String,
    client: JsonObject? = null,
    auth: YoutubeAuth? = null,
    visitorData: String? = null,
    bodyBuilder: JsonObjectBuilder.() -> Unit = {}
): HttpResponse {
    val requestPayload = buildYoutubeContextBody(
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

internal suspend fun HttpClient.postInnertubeBody(
    urlString: String,
    client: JsonObject? = null,
    auth: YoutubeAuth? = null,
    visitorData: String? = null,
    bodyBuilder: JsonObjectBuilder.() -> Unit = {}
): String {
    return postInnertube(
        urlString = urlString,
        client = client,
        auth = auth,
        visitorData = visitorData,
        bodyBuilder = bodyBuilder,
    ).bodyAsText()
}

internal suspend fun HttpClient.postPlayer(
    videoId: String,
    auth: YoutubeAuth? = null,
    client: JsonObject? = null,
    visitorData: String? = null,
    includePlaybackContext: Boolean = false,
): String {
    return postInnertubeBody(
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
    }
}
