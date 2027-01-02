package ca.ilianokokoro.umihi.music.youtube

import ca.ilianokokoro.umihi.music.youtube.models.SearchFilter
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAddToPlaylistOption
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeMixPage
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePlaylist
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePrivacy
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.buildYoutubeDefaultHeaders
import ca.ilianokokoro.umihi.music.youtube.network.postPlayer
import ca.ilianokokoro.umihi.music.youtube.repository.PlaylistRepository
import ca.ilianokokoro.umihi.music.youtube.repository.SearchRepository
import ca.ilianokokoro.umihi.music.youtube.repository.SongRepository
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

class YoutubeEngine internal constructor(
    private val searchRepository: SearchRepository,
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
) {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<YoutubeTrack> {
        return searchRepository.search(query, filter)
    }

    suspend fun searchAutocomplete(query: String): List<String> {
        return searchRepository.searchAutocomplete(query)
    }

    suspend fun getSongInfo(songId: String): YoutubeTrack {
        return songRepository.getSongInfo(songId)
    }

    fun defaultRequestHeaders(url: String): Map<String, String> {
        return buildYoutubeDefaultHeaders(url)
    }

    suspend fun getPlayerResponse(
        videoId: String,
        auth: YoutubeAuth? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        includePlaybackContext: Boolean = false,
    ): String {
        return UmihiHttpClient.ktorClient.postPlayer(
            videoId = videoId,
            auth = auth,
            client = client,
            visitorData = visitorData,
            includePlaybackContext = includePlaybackContext,
        )
    }

    suspend fun getMix(
        auth: YoutubeAuth,
        videoId: String? = null,
        playlistId: String? = null,
    ): YoutubeMixPage {
        return songRepository.getMix(auth, videoId, playlistId)
    }

    suspend fun getMixContinuation(
        continuation: String,
        auth: YoutubeAuth,
    ): YoutubeMixPage {
        return songRepository.getMixContinuation(continuation, auth)
    }

    suspend fun setLike(
        videoId: String,
        liked: Boolean,
        auth: YoutubeAuth,
    ) {
        songRepository.setLike(videoId, liked, auth)
    }

    suspend fun retrievePlaylists(auth: YoutubeAuth): List<YoutubePlaylist> {
        return playlistRepository.retrieveAll(auth)
    }

    suspend fun retrievePlaylistSongs(
        playlistId: String,
        auth: YoutubeAuth,
        onProgress: (Int) -> Unit = {},
    ): List<YoutubeTrack> {
        return playlistRepository.retrieveSongs(playlistId, auth, onProgress)
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: YoutubePrivacy,
        auth: YoutubeAuth,
        videoIds: List<String> = emptyList(),
    ): YoutubePlaylist? {
        return playlistRepository.create(title, description, privacy, auth, videoIds)
    }

    suspend fun deletePlaylist(
        playlistId: String,
        auth: YoutubeAuth,
    ) {
        playlistRepository.delete(playlistId, auth)
    }

    suspend fun removePlaylistFromLibrary(
        playlistId: String,
        auth: YoutubeAuth,
    ) {
        playlistRepository.removeFromLibrary(playlistId, auth)
    }

    suspend fun getAddToPlaylistOptions(
        videoId: String,
        auth: YoutubeAuth,
    ): List<YoutubeAddToPlaylistOption> {
        return playlistRepository.getAddToPlaylistOptions(videoId, auth)
    }

    suspend fun findSetVideoId(
        playlistId: String,
        videoId: String,
        auth: YoutubeAuth,
    ): String {
        return playlistRepository.findSetVideoId(playlistId, videoId, auth)
    }

    suspend fun editPlaylist(
        playlistId: String,
        auth: YoutubeAuth,
        title: String? = null,
        description: String? = null,
        privacy: YoutubePrivacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ) {
        playlistRepository.edit(
            playlistId = playlistId,
            auth = auth,
            title = title,
            description = description,
            privacy = privacy,
            videoIdsToAdd = videoIdsToAdd,
            videosToRemove = videosToRemove,
        )
    }

    fun extractVideoId(url: String): String? {
        val parsedUrl = try {
            Url(url)
        } catch (_: Exception) {
            return null
        }
        val host = parsedUrl.host.lowercase()

        return when {
            host.contains("youtu.be") -> parsedUrl.segments.lastOrNull()

            host.contains("youtube.com") || host.contains("music.youtube.com") ->
                parsedUrl.parameters["v"]?.takeIf { it.isNotEmpty() }

            else -> null
        }
    }

    suspend fun isYoutubeUrlValid(url: String): Boolean {
        return try {
            val response = UmihiHttpClient.ktorClient.head(url) {
                expectSuccess = false
                // TODO : Kind of a hack probably change this idk if it will cause issues
                header("Range", "bytes=0-1048575")
            }
            response.status.value in 200..399
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        val default: YoutubeEngine by lazy {
            YoutubeEngine(
                searchRepository = SearchRepository(),
                songRepository = SongRepository(),
                playlistRepository = PlaylistRepository(),
            )
        }
    }
}
