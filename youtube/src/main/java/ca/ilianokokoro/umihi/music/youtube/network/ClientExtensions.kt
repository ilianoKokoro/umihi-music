package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Clients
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
import java.io.IOException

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

suspend fun HttpClient.postInnertube(
    urlString: String,
    client: JsonObject = Clients.WEB_REMIX,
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

suspend fun HttpResponse.bodyOrThrow(): String {
    val body = bodyAsText()
    if (status.value !in 200..299) {
        throw IOException(
            "HTTP ${status.value}: ${status.description} - body=${body.take(500)}"
        )
    }
    return body
}
