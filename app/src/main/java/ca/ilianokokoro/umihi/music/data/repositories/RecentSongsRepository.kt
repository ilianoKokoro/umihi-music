package ca.ilianokokoro.umihi.music.data.repositories

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.data.database.AppDatabase
import ca.ilianokokoro.umihi.music.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * Keeps the last [Constants.RecentSongs.MAX_SIZE] played songs in the app's DataStore
 * (on-device storage). Newest first; adding a song past the limit drops the oldest one.
 */
class RecentSongsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val localSongDataSource = AppDatabase.getInstance(appContext).songRepository()

    private val recentSongs: Flow<List<Song>> = appContext.dataStore.data
        .map { prefs -> decode(prefs[RECENT_SONGS_KEY]) }
        .distinctUntilChanged()

    /** Recent songs, with their local download info filled in from the database. */
    fun observe(): Flow<List<Song>> =
        combine(
            recentSongs,
            localSongDataSource.countDownloadedSongsFlow()
        ) { songs, _ ->
            if (songs.isEmpty()) {
                return@combine songs
            }
            val localSongs = localSongDataSource
                .getSongsByYoutubeIds(songs.map { it.youtubeId })
                .associateBy { it.youtubeId }

            songs.map { song ->
                val local = localSongs[song.youtubeId] ?: return@map song
                song.copy(
                    audioFilePath = local.audioFilePath,
                    thumbnailPath = local.thumbnailPath,
                )
            }
        }.flowOn(Dispatchers.IO)

    suspend fun add(song: Song) {
        if (song.youtubeId.isBlank() || !song.isAvailable) {
            return
        }

        try {
            val entry = song.copy(
                thumbnailHref = resolveRemoteThumbnail(song),
                streamUrl = null,
                audioFilePath = null,
                thumbnailPath = null,
            )

            appContext.dataStore.edit { prefs ->
                val current = decode(prefs[RECENT_SONGS_KEY])
                if (current.firstOrNull()?.youtubeId == entry.youtubeId) {
                    return@edit
                }

                val updated = (listOf(entry) + current.filterNot { it.youtubeId == entry.youtubeId })
                    .take(Constants.RecentSongs.MAX_SIZE)

                prefs[RECENT_SONGS_KEY] = json.encodeToString(updated)
            }
        } catch (ex: Exception) {
            printe(message = "Failed to save recent song", exception = ex)
        }
    }

    // A downloaded song's artwork points to a local file, which disappears if the
    // download is deleted. Prefer the remote thumbnail so the history keeps its image.
    private suspend fun resolveRemoteThumbnail(song: Song): String {
        if (song.thumbnailHref.startsWith("http")) {
            return song.thumbnailHref
        }
        return localSongDataSource.getSong(song.youtubeId)?.thumbnailHref
            ?.takeIf { it.isNotBlank() }
            ?: song.thumbnailHref
    }

    private fun decode(raw: String?): List<Song> {
        if (raw.isNullOrBlank()) {
            return emptyList()
        }
        return try {
            json.decodeFromString<List<Song>>(raw)
        } catch (ex: Exception) {
            printe(message = "Failed to read recent songs", exception = ex)
            emptyList()
        }
    }

    companion object {
        private val RECENT_SONGS_KEY = stringPreferencesKey(Constants.Datastore.RECENT_SONGS)
        private val json = Json { ignoreUnknownKeys = true }
    }
}
