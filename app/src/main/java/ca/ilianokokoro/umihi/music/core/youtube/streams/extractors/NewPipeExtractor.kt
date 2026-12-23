package ca.ilianokokoro.umihi.music.core.youtube.streams.extractors

import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.models.Song
import org.schabi.newpipe.extractor.ServiceList
import kotlin.time.Duration

class NewPipeExtractor : StreamExtractor {
    override val name = "NewPipe"

    override suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration
    ): String {
        val extractor = ServiceList.YouTube.getStreamExtractor(Song(youtubeId = id).youtubeUrl)

        extractor.fetchPage()

        val bestAudioStream = extractor.audioStreams
            .filter { it.content.isNotBlank() }
            .maxByOrNull { it.averageBitrate }
            ?: error("No valid audio streams found")

        return bestAudioStream.content
    }

}