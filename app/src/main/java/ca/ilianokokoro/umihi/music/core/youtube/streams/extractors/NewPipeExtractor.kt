package ca.ilianokokoro.umihi.music.core.youtube.streams.extractors

import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor.isYoutubeUrlValid
import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import java.io.IOException
import kotlin.time.Duration

class NewPipeExtractor : StreamExtractor {
    override val name = "NewPipe"

    override suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration,
        settings: UmihiSettings?,
    ): String = withContext(Dispatchers.IO) {
        repeat(attempts) { attempt ->
            try {
                val extractor = ServiceList.YouTube.getStreamExtractor(
                    Song(youtubeId = id).youtubeUrl
                )

                extractor.fetchPage()

                val bestAudioStream = extractor.audioStreams
                    .filter { it.content.isNotBlank() }
                    .maxByOrNull { it.averageBitrate }
                    ?: error("No valid audio streams found")

                val url = bestAudioStream.content
                if (!isYoutubeUrlValid(url)) {
                    throw IOException("Invalid audio stream URL")
                }

                return@withContext url
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                printe("[NewPipe] Attempt ${attempt + 1}/$attempts failed for $id: ${ex.message}")

                if (attempt < attempts - 1) {
                    delay(attemptsDelay)
                }
            }
        }

        throw IOException("[NewPipe] Failed to extract stream for $id after $attempts attempts")
    }
}
