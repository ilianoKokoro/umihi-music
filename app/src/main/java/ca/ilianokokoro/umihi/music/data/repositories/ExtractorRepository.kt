package ca.ilianokokoro.umihi.music.data.repositories

import android.content.Context
import android.widget.Toast
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printd
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor.isYoutubeUrlValid
import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.extractors.InnertubeXExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.extractors.NewPipeExtractor
import ca.ilianokokoro.umihi.music.data.database.AppDatabase
import ca.ilianokokoro.umihi.music.models.Song
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class ExtractorRepository {
    suspend fun getSongPlayerUrl(
        context: Context,
        song: Song,
        allowLocal: Boolean = false
    ): String {
        val localSongRepository = AppDatabase.getInstance(context).songRepository()
        var savedSong: Song? = null
        try {
            savedSong = localSongRepository.getSong(song.youtubeId)
        } catch (ex: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.failed_get_local_song),
                Toast.LENGTH_LONG
            )
                .show()
            printe(ex.toString())
        }

        if (savedSong != null) {
            if (allowLocal && savedSong.audioFilePath != null) {
                printd("[${song.youtubeId}] Was downloaded")
                return savedSong.audioFilePath
            }

            if (savedSong.streamUrl != null) {
                if (isYoutubeUrlValid(savedSong.streamUrl)) {
                    printd("[${song.youtubeId}] Got url from saved")
                    return savedSong.streamUrl
                }
                printd("[${song.youtubeId}] Saved url was invalid")
            }
        }

        val newUri = getRemotePlayableUrl(song.youtubeId)
        localSongRepository.setStreamUrl(songId = song.youtubeId, streamUrl = newUri)
        printd("[${song.youtubeId}] Got url from YouTube and saved song")
        return newUri
    }


    suspend fun getRemotePlayableUrl(id: String): String {
        for ((extractor, attempts, attemptsDelay) in ORDER) {
            try {
                printd("[StreamExtractor] Trying ${extractor.name} for $id")

                return extractor.getStreamFromId(
                    id = id,
                    attempts = attempts,
                    attemptsDelay = attemptsDelay
                )
            } catch (ex: Exception) {
                printe("[StreamExtractor] ${extractor.name} failed for $id: ${ex.message}")
            }
        }

        throw Exception("[StreamExtractor] All extractors failed for $id")
    }

    companion object {
        private val ORDER = listOf(
            ExtractorConfig(
                extractor = InnertubeXExtractor(),
                attempts = 2,
                attemptsDelay = 500.milliseconds
            ),
            ExtractorConfig(
                extractor = NewPipeExtractor(),
                attempts = 2,
                attemptsDelay = 1000.milliseconds
            ),
        )
    }
}

private data class ExtractorConfig(
    val extractor: StreamExtractor,
    val attempts: Int,
    val attemptsDelay: Duration
)
