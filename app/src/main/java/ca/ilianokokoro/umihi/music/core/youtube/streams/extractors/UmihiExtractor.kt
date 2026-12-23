package ca.ilianokokoro.umihi.music.core.youtube.streams.extractors

import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper
import ca.ilianokokoro.umihi.music.core.helpers.UmihiHelper.safeArray
import ca.ilianokokoro.umihi.music.core.helpers.UmihiHelper.safeObject
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeApiClient
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import ca.ilianokokoro.umihi.music.extensions.getClientName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import kotlin.time.Duration

class UmihiExtractor : StreamExtractor {
    override val name = "Umihi"

    private var visitorData: String? = null

    private val fallBackOrder = listOf(Constants.YoutubeApi.Client.VISION_OS)

    override suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration,
        settings: UmihiSettings?,
    ): String = withContext(Dispatchers.IO) {
        for (client in fallBackOrder) {
            val clientName = client.getClientName()

            repeat(attempts) { attempt ->
                val previousVisitorData = visitorData

                try {
                    val response = YoutubeApiClient.getPlayerInfo(
                        videoId = id,
                        client = client,
                        visitorData = visitorData,
                    )

                    return@withContext extractStreamFromRawResponse(response)
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    LogHelper.printe("[$clientName] ${ex.message}")

                    if (previousVisitorData != visitorData) {
                        LogHelper.printd("[$clientName] Updating visitor data")
                    } else if (attempt < attempts - 1) {
                        delay(attemptsDelay)
                    }
                }
            }
        }

        throw IOException("Unable to resolve stream for video $id")
    }

    private suspend fun extractStreamFromRawResponse(
        text: String,
    ): String {
        val root = Json.parseToJsonElement(text).jsonObject

        val newVisitorData = root["responseContext"]
            ?.safeObject()
            ?.get("visitorData")
            ?.jsonPrimitive
            ?.contentOrNull

        if (newVisitorData != null && newVisitorData != visitorData) {
            visitorData = newVisitorData
        }

        val status = root["playabilityStatus"]
            ?.safeObject()
            ?.get("status")
            ?.jsonPrimitive
            ?.contentOrNull

        val reason = root["playabilityStatus"]
            ?.safeObject()
            ?.get("reason")
            ?.jsonPrimitive
            ?.contentOrNull

        val directUrl = root["streamingData"]
            ?.safeObject()
            ?.get("adaptiveFormats")
            ?.safeArray()
            ?.asSequence()
            ?.mapNotNull { it.safeObject() }
            ?.filter {
                it["url"]?.jsonPrimitive?.contentOrNull?.isNotBlank() == true
            }
            ?.filter {
                it["mimeType"]
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.startsWith("audio/", ignoreCase = true) == true
            }
            ?.maxByOrNull {
                it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
            }
            ?.get("url")
            ?.jsonPrimitive
            ?.contentOrNull

        if (directUrl == null) {
            throw Exception("($status) $reason")
        }

        if (!YoutubeDataExtractor.isYoutubeUrlValid(directUrl)) {
            throw Exception("($status) Url was invalid")
        }

        return directUrl
    }


}