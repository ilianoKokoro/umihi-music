package ca.ilianokokoro.umihi.music.core.helpers

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printd
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.data.database.AppDatabase
import ca.ilianokokoro.umihi.music.data.datasources.SongDataSource
import ca.ilianokokoro.umihi.music.data.repositories.DatastoreRepository
import ca.ilianokokoro.umihi.music.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object DownloadRecoveryHelper {

    private val FULL_FILENAME_REGEX = Regex("""^(.*) - (.*) \[([a-zA-Z0-9_-]+)]\.webm$""")
    private val YOUTUBE_ID_REGEX = Regex("""\[([a-zA-Z0-9_-]+)]\.webm$""")

    data class DiscoveredAudio(
        val youtubeId: String,
        val title: String,
        val artists: String,
        val audioFilePath: String,
    )

    suspend fun scanAndRestoreDownloads(context: Context): Int = withContext(Dispatchers.IO) {
        var restoredCount = 0
        try {
            val songRepository = AppDatabase.getInstance(context).songRepository()
            val thumbnailDir = UmihiHelper.getDownloadDirectory(
                context,
                Constants.Downloads.THUMBNAILS_FOLDER
            )

            val discoveredAudios = mutableListOf<DiscoveredAudio>()

            val internalAudioDir = UmihiHelper.getDownloadDirectory(
                context,
                Constants.Downloads.AUDIO_FILES_FOLDER
            )
            if (internalAudioDir.exists() && internalAudioDir.isDirectory) {
                internalAudioDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".webm", ignoreCase = true)) {
                        parseAudioFile(
                            file.name,
                            file.absolutePath
                        )?.let { discoveredAudios.add(it) }
                    }
                }
            }

            val settings = DatastoreRepository(context).getSettings()
            val safUri = settings.downloadLocation
            if (safUri != null) {
                val safDir = runCatching {
                    DocumentFile.fromTreeUri(context, safUri)
                }.getOrNull()

                if (safDir != null && safDir.exists() && safDir.canRead()) {
                    safDir.listFiles().forEach { doc ->
                        val name = doc.name ?: ""
                        if (doc.isFile && name.endsWith(".webm", ignoreCase = true)) {
                            parseAudioFile(
                                name,
                                doc.uri.toString()
                            )?.let { discoveredAudios.add(it) }
                        }
                    }
                }
            }

            if (discoveredAudios.isEmpty()) {
                printd("DownloadRecoveryHelper: No downloaded audio files found on disk.")
                return@withContext 0
            }

            val songDataSource = SongDataSource()

            for ((youtubeId, title, artists, audioFilePath) in discoveredAudios) {
                val existingSong = songRepository.getSong(youtubeId)
                val thumbnailFile = File(thumbnailDir, "$youtubeId.jpg")
                val localThumbnailPath =
                    if (thumbnailFile.exists()) thumbnailFile.absolutePath else null

                val baseSong = existingSong ?: Song(
                    youtubeId = youtubeId,
                    title = title,
                    artists = artists,
                    audioFilePath = audioFilePath,
                    thumbnailPath = localThumbnailPath,
                    thumbnailHref = "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg"
                )

                var finalSong = baseSong.copy(
                    audioFilePath = audioFilePath,
                    thumbnailPath = localThumbnailPath ?: baseSong.thumbnailPath
                )

                // Fetch full online metadata to populate all model fields if missing or updating
                val needsMetadataFetch =
                    existingSong == null || existingSong.title.isBlank() || existingSong.duration.isBlank()
                if (needsMetadataFetch) {
                    val remoteSong =
                        runCatching { songDataSource.getSongInfo(youtubeId) }.getOrNull()
                    if (remoteSong != null) {
                        val fetchedThumbnail = DownloadHelper.downloadImage(
                            context,
                            remoteSong.thumbnailHref,
                            youtubeId
                        )
                        finalSong = remoteSong.copy(
                            audioFilePath = audioFilePath,
                            thumbnailPath = fetchedThumbnail?.path ?: localThumbnailPath
                            ?: remoteSong.thumbnailPath
                        )
                    }
                }

                if (existingSong != finalSong) {
                    songRepository.create(finalSong)
                    restoredCount++
                    printd("DownloadRecoveryHelper: Restored/Refreshed song [$youtubeId] - ${finalSong.title}")
                }
            }
        } catch (e: Exception) {
            printe("DownloadRecoveryHelper: Error during download scan/recovery", exception = e)
        }

        return@withContext restoredCount
    }

    private fun parseAudioFile(fileName: String, filePath: String): DiscoveredAudio? {
        val fullMatch = FULL_FILENAME_REGEX.find(fileName)
        if (fullMatch != null) {
            val (title, artists, youtubeId) = fullMatch.destructured
            return DiscoveredAudio(
                youtubeId = youtubeId,
                title = title,
                artists = artists,
                audioFilePath = filePath
            )
        }

        val idMatch = YOUTUBE_ID_REGEX.find(fileName)
        if (idMatch != null) {
            val youtubeId = idMatch.groupValues[1]
            val fallbackTitle =
                fileName.substringBefore(" [$youtubeId]").ifBlank { "Unknown Title" }
            return DiscoveredAudio(
                youtubeId = youtubeId,
                title = fallbackTitle,
                artists = "",
                audioFilePath = filePath
            )
        }

        return null
    }
}
