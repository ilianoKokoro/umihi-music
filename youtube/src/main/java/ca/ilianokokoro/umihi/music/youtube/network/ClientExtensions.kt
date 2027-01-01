package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Clients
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
import java.io.IOException

fun buildInnertubeContextBody(
    client: JsonObject = Clients.WEB_REMIX,
    builder: JsonObjectBuilder.() -> Unit = {},
): JsonObject = buildJsonObject {
    put("context", buildJsonObject {
        put("client", client)
        put("user", buildJsonObject {
            put("lockedSafetyMode", false)
        })
    })
    builder()
}

suspend inline fun HttpClient.postInnertube(
    urlString: String,
    client: JsonObject = Clients.WEB_REMIX,
    crossinline bodyBuilder: JsonObjectBuilder.() -> Unit = {}
): HttpResponse {
    val requestPayload = buildInnertubeContextBody(client) {
        bodyBuilder()
    }
    return post(urlString) {
        contentType(ContentType.Application.Json)
        setBody(requestPayload.toString())
    }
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
