package ca.ilianokokoro.umihi.music.data.repositories

import android.content.Context
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printd
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor.isYoutubeUrlValid
import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.extractors.InnertubeXExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.extractors.NewPipeExtractor
import ca.ilianokokoro.umihi.music.core.youtube.streams.extractors.UmihiExtractor
import ca.ilianokokoro.umihi.music.data.database.AppDatabase
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class ExtractorRepository {
    private val extractionMutexes = ConcurrentHashMap<String, Mutex>()

    suspend fun getSongPlayerUrl(
        context: Context,
        song: Song,
        allowLocal: Boolean = false
    ): String {
        val mutex = extractionMutexes.getOrPut(song.youtubeId) { Mutex() }

        return mutex.withLock {
            val localSongRepository = AppDatabase.getInstance(context).songRepository()

            val savedSong = try {
                localSongRepository.getSong(song.youtubeId)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                printe(ex.toString())
                null
            }

            if (savedSong != null) {
                if (allowLocal && savedSong.audioFilePath != null) {
                    printd("[${song.youtubeId}] Was downloaded")
                    return@withLock savedSong.audioFilePath
                }

                if (savedSong.streamUrl != null && isYoutubeUrlValid(savedSong.streamUrl)) {
                    printd("[${song.youtubeId}] Got url from saved")
                    return@withLock savedSong.streamUrl
                }
            }

            val settings = DatastoreRepository(context).getSettings()
            val newUri = getRemotePlayableUrl(song.youtubeId, settings)
            localSongRepository.setStreamUrl(songId = song.youtubeId, streamUrl = newUri)

            printd("[${song.youtubeId}] Got url from YouTube and saved song")
            newUri
        }
    }

    suspend fun getRemotePlayableUrl(
        id: String,
        settings: UmihiSettings? = null,
    ): String {
        for ((extractor, attempts, attemptsDelay) in ORDER) {
            try {
                printd("[StreamExtractor] Trying ${extractor.name} for $id")

                return extractor.getStreamFromId(
                    id = id,
                    attempts = attempts,
                    attemptsDelay = attemptsDelay,
                    settings = settings,
                )
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                printe("[StreamExtractor] ${extractor.name} failed for $id: ${ex.message}")
            }
        }

        throw Exception("[StreamExtractor] All extractors failed for $id")
    }

    companion object {
        private val ORDER = listOf(
            ExtractorConfig(
                extractor = UmihiExtractor(),
                attempts = 3,
                attemptsDelay = 500.milliseconds
            ),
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
