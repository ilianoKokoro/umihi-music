package ca.ilianokokoro.umihi.music.core.network

import ca.ilianokokoro.umihi.music.core.constants.Clients
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject

fun buildInnertubeContextBody(
    client: JsonObject = Clients.WEB_REMIX,
    builder: JsonObjectBuilder.() -> Unit = {},
): JsonObject = buildJsonObject {
    put("context", buildJsonObject {
        put("client", client)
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
